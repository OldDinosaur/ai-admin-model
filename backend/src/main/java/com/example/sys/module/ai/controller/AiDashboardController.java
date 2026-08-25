package com.example.sys.module.ai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.sys.module.ai.entity.SysAiAudit;
import com.example.sys.module.ai.entity.SysAiConversation;
import com.example.sys.module.ai.entity.SysAiMessage;
import com.example.sys.module.ai.mapper.SysAiAuditMapper;
import com.example.sys.module.ai.mapper.SysAiConversationMapper;
import com.example.sys.module.ai.mapper.SysAiMessageMapper;
import com.example.sys.module.ai.entity.SysAiModel;
import com.example.sys.module.ai.mapper.SysAiModelMapper;
import com.example.sys.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 首页仪表盘统计：AI 对话相关数据可视化。
 * 仅需登录，所有数据为当前用户可见范围的聚合统计。
 */
@Tag(name = "AI 助手-仪表盘统计")
@RestController
@RequestMapping("/ai/dashboard")
@RequiredArgsConstructor
public class AiDashboardController {

    private final SysAiMessageMapper messageMapper;
    private final SysAiConversationMapper conversationMapper;
    private final SysAiAuditMapper auditMapper;
    private final SysAiModelMapper modelMapper;

    @Operation(summary = "仪表盘统计数据")
    @PostMapping("/stats")
    public R<Map<String, Object>> stats() {
        Map<String, Object> result = new LinkedHashMap<>();

        // 1. 总览数字
        Long totalConversations = conversationMapper.selectCount(null);
        Long totalMessages = messageMapper.selectCount(null);
        Long totalAudits = auditMapper.selectCount(null);
        Long totalModels = modelMapper.selectCount(null);

        // 总 token 用量（assistant 消息的 tokens 之和）
        List<SysAiMessage> assistantMessages = messageMapper.selectList(
                new LambdaQueryWrapper<SysAiMessage>().eq(SysAiMessage::getRole, "assistant"));
        long totalTokens = assistantMessages.stream()
                .filter(m -> m.getTokens() != null)
                .mapToLong(SysAiMessage::getTokens)
                .sum();

        result.put("totalConversations", totalConversations);
        result.put("totalMessages", totalMessages);
        result.put("totalAudits", totalAudits);
        result.put("totalModels", totalModels);
        result.put("totalTokens", totalTokens);

        // 2. 近 7 天对话趋势（每天新会话数 + 每天消息数）
        LocalDateTime sevenDaysAgo = LocalDate.now().minusDays(6).atStartOfDay();
        List<SysAiConversation> recentConvs = conversationMapper.selectList(
                new LambdaQueryWrapper<SysAiConversation>()
                        .ge(SysAiConversation::getCreateTime, sevenDaysAgo)
                        .orderByAsc(SysAiConversation::getCreateTime));
        List<SysAiMessage> recentMsgs = messageMapper.selectList(
                new LambdaQueryWrapper<SysAiMessage>()
                        .ge(SysAiMessage::getCreateTime, sevenDaysAgo)
                        .orderByAsc(SysAiMessage::getCreateTime));

        List<String> trendDates = new ArrayList<>();
        List<Long> trendConvs = new ArrayList<>();
        List<Long> trendMsgs = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            String dateStr = day.toString();
            trendDates.add(dateStr);
            LocalDateTime dayStart = day.atStartOfDay();
            LocalDateTime dayEnd = day.plusDays(1).atStartOfDay();
            long convCount = recentConvs.stream()
                    .filter(c -> c.getCreateTime() != null
                            && !c.getCreateTime().isBefore(dayStart)
                            && c.getCreateTime().isBefore(dayEnd))
                    .count();
            long msgCount = recentMsgs.stream()
                    .filter(m -> m.getCreateTime() != null
                            && !m.getCreateTime().isBefore(dayStart)
                            && m.getCreateTime().isBefore(dayEnd))
                    .count();
            trendConvs.add(convCount);
            trendMsgs.add(msgCount);
        }
        result.put("trendDates", trendDates);
        result.put("trendConvs", trendConvs);
        result.put("trendMsgs", trendMsgs);

        // 3. 模型使用分布（按审计记录中 model 字段统计）
        List<SysAiAudit> audits = auditMapper.selectList(null);
        Map<String, Long> modelUsage = new LinkedHashMap<>();
        for (SysAiAudit a : audits) {
            if (a.getModel() != null && !a.getModel().isBlank()) {
                modelUsage.merge(a.getModel(), 1L, Long::sum);
            }
        }
        // 转为饼图数据
        List<Map<String, Object>> modelPie = new ArrayList<>();
        for (Map.Entry<String, Long> e : modelUsage.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", e.getKey());
            item.put("value", e.getValue());
            modelPie.add(item);
        }
        result.put("modelPie", modelPie);

        // 4. Token 用量近 7 天趋势
        List<SysAiMessage> recentAssistant = assistantMessages.stream()
                .filter(m -> m.getCreateTime() != null && !m.getCreateTime().isBefore(sevenDaysAgo))
                .toList();
        List<Long> tokenTrend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            LocalDateTime dayStart = day.atStartOfDay();
            LocalDateTime dayEnd = day.plusDays(1).atStartOfDay();
            long dayTokens = recentAssistant.stream()
                    .filter(m -> m.getCreateTime() != null
                            && !m.getCreateTime().isBefore(dayStart)
                            && m.getCreateTime().isBefore(dayEnd))
                    .filter(m -> m.getTokens() != null)
                    .mapToLong(SysAiMessage::getTokens)
                    .sum();
            tokenTrend.add(dayTokens);
        }
        result.put("tokenTrend", tokenTrend);

        // 5. 工具调用 Top 5
        Map<String, Long> toolCount = new LinkedHashMap<>();
        for (SysAiAudit a : audits) {
            if (a.getToolName() != null && !a.getToolName().isBlank()) {
                toolCount.merge(a.getToolName(), 1L, Long::sum);
            }
        }
        List<Map<String, Object>> toolBar = toolCount.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5)
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", e.getKey());
                    item.put("value", e.getValue());
                    return item;
                })
                .toList();
        result.put("toolBar", toolBar);

        return R.ok(result);
    }
}
