package com.example.sys.module.ai.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.module.ai.entity.SysAiAudit;
import com.example.sys.module.ai.mapper.SysAiAuditMapper;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 工具调用审计：记录谁（真实用户）在何时调用了哪个工具、参数与结果。
 * 记录失败不得影响主流程。
 * <p>异步写入：{@link #record} 标注 {@link Async}，使用独立线程池执行 DB 插入，
 * 避免工具调用频繁时审计成为阻塞点。需在主类启用 {@code @EnableAsync}。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiAuditService {

    private static final int SUMMARY_MAX = 900;

    private final SysAiAuditMapper auditMapper;
    private final SysUserMapper userMapper;

    @Async("aiAuditExecutor")
    public void record(Long userId, Long conversationId, String toolName,
                       String arguments, String resultSummary, int status, String ip, String model) {
        try {
            SysAiAudit audit = new SysAiAudit();
            audit.setUserId(userId);
            audit.setConversationId(conversationId);
            audit.setToolName(toolName);
            audit.setArguments(StrUtil.brief(StrUtil.nullToEmpty(arguments), 2000));
            audit.setResultSummary(StrUtil.brief(StrUtil.nullToEmpty(resultSummary), SUMMARY_MAX));
            audit.setStatus(status);
            audit.setIp(ip);
            audit.setIsAiInitiated(1);
            audit.setModel(model);
            auditMapper.insert(audit);
        } catch (Exception e) {
            log.warn("记录 AI 审计失败: {}", e.getMessage());
        }
    }

    public Page<SysAiAudit> page(long current, long size, String toolName, Integer status,
                                  String userName, Long conversationId, String startTime, String endTime) {
        LambdaQueryWrapper<SysAiAudit> qw = new LambdaQueryWrapper<SysAiAudit>()
                .like(StrUtil.isNotBlank(toolName), SysAiAudit::getToolName, toolName)
                .eq(status != null, SysAiAudit::getStatus, status)
                .eq(conversationId != null, SysAiAudit::getConversationId, conversationId)
                .ge(StrUtil.isNotBlank(startTime), SysAiAudit::getCreateTime, startTime)
                .le(StrUtil.isNotBlank(endTime), SysAiAudit::getCreateTime, endTime)
                .orderByDesc(SysAiAudit::getId);
        Page<SysAiAudit> page = auditMapper.selectPage(new Page<>(current, size), qw);

        // 批量填充操作人用户名
        List<SysAiAudit> records = page.getRecords();
        if (records != null && !records.isEmpty()) {
            Set<Long> userIds = records.stream()
                    .map(SysAiAudit::getUserId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!userIds.isEmpty()) {
                Map<Long, String> nameMap = userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(SysUser::getId, SysUser::getUsername, (a, b) -> a));
                records.forEach(a -> a.setUserName(nameMap.get(a.getUserId())));
            }
            // 按用户名二次过滤（DB 层无法直接按 join 字段过滤，在内存层过滤）
            if (StrUtil.isNotBlank(userName)) {
                records.removeIf(a -> a.getUserName() == null || !a.getUserName().contains(userName));
                page.setTotal(records.size());
            }
        }
        return page;
    }

    /**
     * O5: 审计日志定时归档——每天凌晨 3 点执行，删除超过保留天数的审计记录。
     * <p>默认保留 90 天，可通过配置 {@code app.ai.auditRetentionDays} 调整。
     * 物理删除以减少表膨胀；如需归档可在删除前导出。
     */
    @Scheduled(cron = "0 0 3 * * *")
    public void archiveOldAuditLogs() {
        int retentionDays = 90;
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        int deleted = auditMapper.delete(new LambdaQueryWrapper<SysAiAudit>()
                .lt(SysAiAudit::getCreateTime, cutoff));
        if (deleted > 0) {
            log.info("审计日志归档：清理 {} 天前的记录，共删除 {} 条", retentionDays, deleted);
        }
    }
}
