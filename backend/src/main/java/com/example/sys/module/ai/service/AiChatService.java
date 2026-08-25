package com.example.sys.module.ai.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.sys.common.config.AppProperties;
import com.example.sys.common.exception.BizException;
import com.example.sys.common.result.ResultCode;
import com.example.sys.common.util.MessageUtils;
import com.example.sys.module.ai.client.ChatCompletionResult;
import com.example.sys.module.ai.client.OpenAiChatClient;
import com.example.sys.module.ai.client.ToolCall;
import com.example.sys.module.ai.entity.SysAiConversation;
import com.example.sys.module.ai.entity.SysAiMessage;
import com.example.sys.module.ai.entity.SysAiModel;
import com.example.sys.module.ai.mapper.SysAiConversationMapper;
import com.example.sys.module.ai.mapper.SysAiMessageMapper;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolAttachment;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolExecutor;
import com.example.sys.module.ai.tool.ToolRegistry;
import com.example.sys.module.system.user.service.SysUserService;
import com.example.sys.security.LoginUser;
import com.example.sys.security.TokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * AI 助手 BFF 编排：模型解析 → 会话持久化 → 流式补全 → 工具回合（只读自动/写操作确认）→ 审计。
 * 安全要点：鉴权与工具执行都以【当前登录用户】为准（见 {@link ToolExecutor}），模型输出一律视为不可信数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {

    /**
     * 历史消息裁剪：不再固定取 20 条，改为按估算 Token 上限裁剪。
     * <p>粗略估算：1 个中文字 ≈ 2 token，1 个英文单词 ≈ 1.3 token；此处用字符数 ÷ 1.5 近似。
     * 从最新消息向前回溯，累加到上限即停，保证最近的上下文优先保留。
     */
    private static final double CHARS_PER_TOKEN = 1.5;
    /** 未知模型的默认上下文窗口大小。 */
    private static final int DEFAULT_CONTEXT_WINDOW = 8192;
    /** 历史消息占上下文窗口的比例（预留输出和工具消息空间）。 */
    private static final double HISTORY_BUDGET_RATIO = 0.5;
    /** 单条工具结果的最大字符数，超过则截断。 */
    private static final int MAX_TOOL_RESULT_CHARS = 8000;

    private final SysAiModelService modelService;
    private final SysAiConversationMapper conversationMapper;
    private final SysAiMessageMapper messageMapper;
    private final OpenAiChatClient client;
    private final ToolRegistry toolRegistry;
    private final ToolExecutor toolExecutor;
    private final SysAiToolService aiToolService;
    private final SysUserService userService;
    private final TokenService tokenService;
    private final AppProperties appProperties;
    private final StringRedisTemplate stringRedisTemplate;
    private final FileExtractService fileExtractService;

    @Qualifier("aiTaskExecutor")
    private final ThreadPoolTaskExecutor aiTaskExecutor;

    /** 心跳调度器（单线程守护线程，SSE keepalive）。 */
    private final ScheduledExecutorService scheduledExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ai-sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    /** 发起流式对话。请求线程创建 emitter 后交由独立线程池执行，避免占用容器线程。 */
    public SseEmitter chat(com.example.sys.module.ai.dto.ChatReq req, LoginUser user, String ip) {
        long timeoutMs = (long) appProperties.getAi().getRequestTimeoutSeconds()
                * (appProperties.getAi().getMaxToolRounds() + 2) * 1000L;
        SseEmitter emitter = new SseEmitter(timeoutMs);
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> log.debug("SSE 连接异常: {}", e.getMessage()));
        // SSE 心跳：每 15 秒发送一个注释事件，防止代理/防火墙因空闲断连
        ScheduledFuture<?> heartbeat = scheduledExecutor.scheduleAtFixedRate(() -> {
            try {
                emitter.send(SseEmitter.event().comment("keepalive"));
            } catch (Exception e) {
                // 客户端已断开，忽略
            }
        }, 15, 15, java.util.concurrent.TimeUnit.SECONDS);
        emitter.onCompletion(() -> heartbeat.cancel(false));
        emitter.onTimeout(() -> heartbeat.cancel(false));
        aiTaskExecutor.execute(() -> doStream(req, user, ip, emitter));
        return emitter;
    }

    private void doStream(com.example.sys.module.ai.dto.ChatReq req, LoginUser user, String ip, SseEmitter emitter) {
        try {
            if (!allowRate(user.getUserId())) {
                send(emitter, "error", Map.of("message", MessageUtils.message("ai.rateLimit")));
                emitter.complete();
                return;
            }
            // 从数据库读取最新的 Token 用量，避免 LoginUser 缓存过时
            long[] usage = userService.getTokenUsage(user.getUserId());
            user.setTokenQuota(usage[0]);
            user.setTokenUsed(usage[1]);
            // Token 配额检查：quota=0 表示不限制
            if (!checkTokenQuota(user)) {
                send(emitter, "error", Map.of("message", MessageUtils.message("ai.tokenExhausted")));
                emitter.complete();
                return;
            }
            // 下发当前 Token 用量信息（从数据库实时读取）
            sendQuietly(emitter, "usage", Map.of(
                    "quota", user.getTokenQuota(),
                    "used", user.getTokenUsed()));

            SysAiModel model = modelService.resolveForChat(req.modelId());
            SysAiConversation conv = resolveConversation(req, user, model);
            saveMessage(conv.getId(), "user", req.message());

            // B2: 尽早下发 conversationId，前端可在首个事件即绑定会话
            sendQuietly(emitter, "conversation", Map.of("conversationId", conv.getId()));

            // P1: 消息列表在循环外构建，循环内只追加新消息，不再每轮重新查库
            List<Map<String, Object>> messages = buildMessages(model, conv.getId(), req.fileTokens(), req.message());
            List<Map<String, Object>> tools = toolRegistry.toOpenAiTools(aiToolService.enabledToolNames());
            ToolContext ctx = new ToolContext(user, conv.getId(), ip, model.getModel());
            int maxRounds = appProperties.getAi().getMaxToolRounds();
            StringBuilder answer = new StringBuilder();
            ChatCompletionResult res = null;

            for (int round = 0; round <= maxRounds; round++) {
                boolean lastRound = round == maxRounds;
                // 最后一轮禁用工具，强制模型给出文本答复，保证终止
                List<Map<String, Object>> roundTools = lastRound ? null : tools;
                try {
                    res = client.stream(model, messages, roundTools,
                            delta -> sendQuietly(emitter, "message", Map.of("delta", delta)),
                            reasoning -> sendQuietly(emitter, "reasoning", Map.of("delta", reasoning)));
                } catch (Exception streamEx) {
                    String exMsg = streamEx.getMessage() == null ? "未知错误" : streamEx.getMessage();
                    boolean isRateLimit = exMsg.contains("429");
                    if (isRateLimit) {
                        // 429 限流：已在 client 层重试耗尽，不自动切换模型，提示用户手动操作
                        log.warn("模型[{}]限流(429)重试耗尽: {}", model.getModel(), exMsg);
                        send(emitter, "error", Map.of(
                                "message", "当前模型[" + model.getName() + "]请求频率受限，请稍后重试或在右上角切换其他模型"));
                    } else {
                        // 其他错误：直接报错，不自动 fallback
                        log.warn("模型[{}]调用失败: {}", model.getModel(), exMsg);
                        send(emitter, "error", Map.of(
                                "message", "模型[" + model.getName() + "]调用失败：" + exMsg + "，请检查模型配置或切换其他模型"));
                    }
                    emitter.complete();
                    return;
                }

                if (StrUtil.isNotEmpty(res.content())) {
                    answer.append(res.content());
                }
                // 优先用 API 返回的真实 token 用量，回退到字符估算
                int roundTokens;
                if (res.hasUsage()) {
                    roundTokens = res.totalTokens();
                    log.debug("[TOKEN] userId={} round={} 使用API真实用量: prompt={} completion={} total={}",
                            user.getUserId(), round, res.promptTokens(), res.completionTokens(), res.totalTokens());
                } else {
                    roundTokens = estimateTokens(res.content(), messages);
                    log.debug("[TOKEN] userId={} round={} 使用字符估算: {} tokens", user.getUserId(), round, roundTokens);
                }
                if (roundTokens > 0) {
                    long newUsed = userService.deductTokens(user.getUserId(), roundTokens);
                    log.debug("[TOKEN] userId={} 扣减{} -> newUsed={}, quota={}", user.getUserId(), roundTokens, newUsed, user.getTokenQuota());
                    if (newUsed >= 0) {
                        user.setTokenUsed(newUsed);
                        // 同步更新 Redis 中的 LoginUser，避免下次对话读到旧值
                        tokenService.refresh(user);
                        sendQuietly(emitter, "usage", Map.of(
                                "quota", user.getTokenQuota(),
                                "used", newUsed));
                    }
                } else {
                    log.debug("[TOKEN] userId={} round={} roundTokens=0, 跳过扣减", user.getUserId(), round);
                }
                if (!res.wantsTools()) {
                    break;
                }

                messages.add(assistantToolCallMessage(res));

                // C3: 先执行所有只读工具，收集写工具 confirm，最后统一推送
                List<ToolCall> writeCalls = new ArrayList<>();
                for (ToolCall tc : res.toolCalls()) {
                    Map<String, Object> args = parseArgs(tc.arguments());
                    AiTool tool = toolRegistry.get(tc.name());
                    if (tool != null && tool.write()) {
                        writeCalls.add(tc);
                        continue; // 写工具暂不执行，先跳过
                    }
                    // C4: tool 事件附带 callId，前端按 callId 区分同名工具
                    send(emitter, "tool", Map.of(
                            "name", tc.name(),
                            "callId", tc.id(),
                            "status", "running"));
                    var tr = toolExecutor.execute(tc.name(), args, ctx);
                    send(emitter, "tool", Map.of(
                            "name", tc.name(),
                            "callId", tc.id(),
                            "status", tr.ok() ? "done" : "error",
                            "summary", tr.ok() ? "完成" : tr.error()));
                    messages.add(toolResultMessage(tc, tr));
                    // 工具若产出可下载附件（如导出 CSV），执行成功后下发 download 事件，前端渲染下载按钮。
                    // 仅在鉴权+执行成功后触发；附件生成失败不影响主流程。
                    if (tr.ok() && tool != null) {
                        try {
                            ToolAttachment att = tool.attachment(args, ctx, tr.data());
                            if (att != null) {
                                send(emitter, "download", Map.of(
                                        "toolName", tc.name(),
                                        "filename", att.filename(),
                                        "mimeType", att.mimeType(),
                                        "content", att.content()));
                            }
                        } catch (Exception ex) {
                            log.warn("生成下载附件失败 tool={}: {}", tc.name(), ex.getMessage());
                        }
                    }
                }

                // C3: 只读工具全部执行完毕后，统一推送写工具的 confirm 事件
                // A4: 服务端暂存待确认参数到 Redis，confirm 时凭 token 取回（所见即所批）
                if (!writeCalls.isEmpty()) {
                    for (ToolCall tc : writeCalls) {
                        Map<String, Object> args = parseArgs(tc.arguments());
                        String confirmToken = java.util.UUID.randomUUID().toString().replace("-", "");
                        String redisKey = "ai:confirm:" + confirmToken;
                        Map<String, Object> pendingData = new LinkedHashMap<>();
                        pendingData.put("toolName", tc.name());
                        pendingData.put("arguments", args);
                        pendingData.put("userId", user.getUserId());
                        pendingData.put("conversationId", conv.getId());
                        pendingData.put("model", model.getModel());
                        stringRedisTemplate.opsForValue().set(redisKey,
                                JSONUtil.toJsonStr(pendingData), 5, TimeUnit.MINUTES);
                        send(emitter, "confirm", Map.of(
                                "name", tc.name(),
                                "confirmToken", confirmToken,
                                "preview", writePreview(tc.name(), args),
                                "conversationId", conv.getId()));
                    }
                    if (!answer.isEmpty()) {
                        saveMessage(conv.getId(), "assistant", answer.toString());
                    }
                    send(emitter, "done", Map.of("conversationId", conv.getId(), "awaitingConfirm", true,
                            "tokenQuota", user.getTokenQuota(), "tokenUsed", user.getTokenUsed()));
                    emitter.complete();
                    return;
                }
            }

            String finalAnswer = answer.isEmpty() ? "（未生成回复）" : answer.toString();
            int totalRoundTokens = res.hasUsage() ? res.totalTokens() : estimateTokens(finalAnswer, messages);
            saveMessage(conv.getId(), "assistant", finalAnswer, totalRoundTokens);
            // 最终下发用量快照
            send(emitter, "done", Map.of(
                    "conversationId", conv.getId(),
                    "tokenQuota", user.getTokenQuota(),
                    "tokenUsed", user.getTokenUsed()));
            emitter.complete();
        } catch (Exception e) {
            String msg = e instanceof BizException ? e.getMessage() : "对话出错: " + e.getMessage();
            log.warn("AI 流式对话失败: {}", e.getMessage());
            sendQuietly(emitter, "error", Map.of("message", msg == null ? "对话出错" : msg));
            emitter.complete();
        }
    }

    /** 确认执行写操作工具（人在回路）。A4: 凭 Redis 中的 confirmToken 取回暂存参数，确保所见即所批。 */
    public Object confirm(com.example.sys.module.ai.dto.ConfirmReq req, LoginUser user, String ip) {
        // A4: 从 Redis 取回暂存的待确认参数
        String redisKey = "ai:confirm:" + req.confirmToken();
        String storedJson = stringRedisTemplate.opsForValue().get(redisKey);
        if (storedJson == null) {
            throw BizException.raw("确认令牌已过期或不存在，请重新发起对话");
        }
        // 一次性使用，立即删除
        stringRedisTemplate.delete(redisKey);

        cn.hutool.json.JSONObject stored = JSONUtil.parseObj(storedJson);
        // 校验归属用户，防止越权使用他人的 confirm token
        Long storedUserId = stored.getLong("userId");
        if (storedUserId == null || !user.getUserId().equals(storedUserId)) {
            throw BizException.of(ResultCode.FORBIDDEN);
        }

        String toolName = stored.getStr("toolName");
        Long conversationId = stored.getLong("conversationId");
        Map<String, Object> args = stored.getJSONObject("arguments");
        if (args == null) {
            args = new LinkedHashMap<>();
        }

        AiTool tool = toolRegistry.get(toolName);
        if (tool == null) {
            throw BizException.raw("未知工具: " + toolName);
        }
        if (!tool.write()) {
            throw BizException.raw("该工具无需确认");
        }
        ToolContext ctx = new ToolContext(user, conversationId, ip, stored.getStr("model"));
        var tr = toolExecutor.execute(toolName, args, ctx);
        if (!tr.ok()) {
            throw BizException.raw(tr.error());
        }
        if (conversationId != null) {
            saveMessage(conversationId, "assistant",
                    "已执行【" + toolName + "】：" + JSONUtil.toJsonStr(tr.data()));
        }
        return tr.data();
    }

    /** 当前用户的会话列表（倒序）。 */
    public List<SysAiConversation> conversations(Long userId) {
        return conversationMapper.selectList(new LambdaQueryWrapper<SysAiConversation>()
                .eq(SysAiConversation::getUserId, userId)
                .orderByDesc(SysAiConversation::getId));
    }

    /** 会话消息（校验归属）。 */
    public List<SysAiMessage> messages(Long conversationId, Long userId) {
        SysAiConversation conv = conversationMapper.selectById(conversationId);
        if (conv == null || !conv.getUserId().equals(userId)) {
            throw BizException.of(ResultCode.FORBIDDEN);
        }
        return messageMapper.selectList(new LambdaQueryWrapper<SysAiMessage>()
                .eq(SysAiMessage::getConversationId, conversationId)
                .orderByAsc(SysAiMessage::getId));
    }

    /** 删除会话及其所有消息（校验归属）。 */
    public void deleteConversation(Long conversationId, Long userId) {
        SysAiConversation conv = conversationMapper.selectById(conversationId);
        if (conv == null || !conv.getUserId().equals(userId)) {
            throw BizException.of(ResultCode.FORBIDDEN);
        }
        messageMapper.delete(new LambdaQueryWrapper<SysAiMessage>()
                .eq(SysAiMessage::getConversationId, conversationId));
        conversationMapper.deleteById(conversationId);
    }

    /** 重命名会话标题（校验归属）。 */
    public void renameConversation(Long conversationId, Long userId, String title) {
        if (StrUtil.isBlank(title)) {
            throw BizException.raw("标题不能为空");
        }
        SysAiConversation conv = conversationMapper.selectById(conversationId);
        if (conv == null || !conv.getUserId().equals(userId)) {
            throw BizException.of(ResultCode.FORBIDDEN);
        }
        conv.setTitle(StrUtil.brief(title, 50));
        conversationMapper.updateById(conv);
    }

    private boolean checkTokenQuota(LoginUser user) {
        long quota = user.getTokenQuota();
        // quota = 0 表示不限制
        if (quota <= 0) {
            return true;
        }
        return user.getTokenUsed() < quota;
    }

    /** 估算本轮对话消耗的 Token 数（粗略估算：请求 + 响应）。 */
    private int estimateTokens(String responseContent, List<Map<String, Object>> messages) {
        int total = 0;
        // 估算请求消息 token
        for (Map<String, Object> msg : messages) {
            Object content = msg.get("content");
            if (content instanceof String s) {
                total += (int) Math.ceil(s.length() / CHARS_PER_TOKEN);
            }
        }
        // 估算响应 token
        if (StrUtil.isNotEmpty(responseContent)) {
            total += (int) Math.ceil(responseContent.length() / CHARS_PER_TOKEN);
        }
        return total;
    }

    private boolean allowRate(Long userId) {
        int limit = appProperties.getAi().getRateLimitPerMinute();
        if (limit <= 0) {
            return true;
        }
        long minute = System.currentTimeMillis() / 60_000L;
        String key = "ai:rate:" + userId + ":" + minute;
        Long count = stringRedisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            stringRedisTemplate.expire(key, 61, TimeUnit.SECONDS);
        }
        return count == null || count <= limit;
    }

    private SysAiConversation resolveConversation(com.example.sys.module.ai.dto.ChatReq req, LoginUser user, SysAiModel model) {
        if (req.conversationId() != null) {
            SysAiConversation conv = conversationMapper.selectById(req.conversationId());
            if (conv != null && conv.getUserId().equals(user.getUserId())) {
                return conv;
            }
        }
        SysAiConversation conv = new SysAiConversation();
        conv.setUserId(user.getUserId());
        conv.setModelId(model.getId());
        conv.setTitle(StrUtil.brief(req.message(), 20));
        conversationMapper.insert(conv);
        return conv;
    }

    private void saveMessage(Long conversationId, String role, String content) {
        saveMessage(conversationId, role, content, 0);
    }

    private void saveMessage(Long conversationId, String role, String content, int tokens) {
        SysAiMessage msg = new SysAiMessage();
        msg.setConversationId(conversationId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setTokens(tokens);
        messageMapper.insert(msg);
    }

    private List<Map<String, Object>> buildMessages(SysAiModel model, Long conversationId,
                                                     List<String> fileTokens,
                                                     String currentMessage) {
        // A2: 按模型真实上下文窗口动态计算历史消息预算
        int contextWindow = OpenAiChatClient.resolveContextWindow(model.getModel());
        if (contextWindow <= 0) {
            contextWindow = DEFAULT_CONTEXT_WINDOW;
        }
        int maxHistoryTokens = (int) (contextWindow * HISTORY_BUDGET_RATIO);
        log.debug("[A2] 模型[{}]上下文窗口={}, 历史预算={}", model.getModel(), contextWindow, maxHistoryTokens);

        List<Map<String, Object>> list = new ArrayList<>();
        if (StrUtil.isNotBlank(model.getSystemPrompt())) {
            list.add(textMessage("system", model.getSystemPrompt()));
        }
        List<SysAiMessage> history = messageMapper.selectList(new LambdaQueryWrapper<SysAiMessage>()
                .eq(SysAiMessage::getConversationId, conversationId)
                .in(SysAiMessage::getRole, "user", "assistant")
                .orderByAsc(SysAiMessage::getId));
        // P5: 按 Token 估算裁剪——从最新消息向前回溯，累加到上限即停
        if (!history.isEmpty()) {
            int estimatedTokens = 0;
            int cutoff = history.size(); // 从此处开始向前保留
            for (int i = history.size() - 1; i >= 0; i--) {
                String content = history.get(i).getContent();
                int chars = content == null ? 0 : content.length();
                estimatedTokens += (int) Math.ceil(chars / CHARS_PER_TOKEN);
                if (estimatedTokens > maxHistoryTokens) {
                    cutoff = i + 1;
                    break;
                }
                cutoff = i;
            }
            history = history.subList(cutoff, history.size());
        }
        for (SysAiMessage msg : history) {
            list.add(textMessage(msg.getRole(), msg.getContent()));
        }

        // 构建当前用户消息：如果有文件 token，从 Redis 取回解析结果，文本拼入消息体
        String userMessage = buildUserMessageWithFiles(currentMessage, fileTokens);
        list.add(textMessage("user", userMessage));

        return list;
    }

    /**
     * 将文件解析结果拼入用户消息文本。
     */
    private String buildUserMessageWithFiles(String text, List<String> fileTokens) {
        if (fileTokens == null || fileTokens.isEmpty()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text);
        for (String token : fileTokens) {
            FileExtractService.ExtractedResult result = fileExtractService.retrieve(token);
            if (result != null && StrUtil.isNotBlank(result.content())) {
                sb.append("\n\n📎 [文件: ").append(result.filename()).append("]\n```\n").append(result.content()).append("\n```");
            } else {
                log.warn("fileToken[{}]已过期或不存在", token);
            }
        }
        return sb.toString();
    }

    private Map<String, Object> textMessage(String role, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", role);
        m.put("content", content == null ? "" : content);
        return m;
    }

    private Map<String, Object> assistantToolCallMessage(ChatCompletionResult res) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", "assistant");
        m.put("content", StrUtil.isEmpty(res.content()) ? null : res.content());
        // DeepSeek 思考模式要求在携带 tool_calls 的 assistant 消息中回传 reasoning_content
        if (StrUtil.isNotEmpty(res.reasoning())) {
            m.put("reasoning_content", res.reasoning());
        }
        List<Map<String, Object>> calls = new ArrayList<>();
        for (ToolCall tc : res.toolCalls()) {
            Map<String, Object> fn = new LinkedHashMap<>();
            fn.put("name", tc.name());
            fn.put("arguments", StrUtil.isBlank(tc.arguments()) ? "{}" : tc.arguments());
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("id", tc.id());
            one.put("type", "function");
            one.put("function", fn);
            calls.add(one);
        }
        m.put("tool_calls", calls);
        return m;
    }

    private Map<String, Object> toolResultMessage(ToolCall tc, com.example.sys.module.ai.tool.ToolResult tr) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", "tool");
        m.put("tool_call_id", tc.id());
        m.put("name", tc.name());
        String content = tr.ok() ? JSONUtil.toJsonStr(tr.data()) : ("ERROR: " + tr.error());
        // A2: 截断超大工具结果，防止撑爆上下文窗口
        if (content.length() > MAX_TOOL_RESULT_CHARS) {
            int originalLen = content.length();
            content = content.substring(0, MAX_TOOL_RESULT_CHARS)
                    + "\n...[结果已截断，原始长度:" + originalLen + "字符]";
            log.debug("[A2] 工具[{}]结果截断: {} -> {} 字符", tc.name(), originalLen, MAX_TOOL_RESULT_CHARS);
        }
        m.put("content", content);
        return m;
    }

    private Map<String, Object> parseArgs(String json) {
        if (StrUtil.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            return new LinkedHashMap<>(JSONUtil.parseObj(json));
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String writePreview(String toolName, Map<String, Object> args) {
        switch (toolName) {
            case "customer_create" -> {
                return "将新建客户【" + args.getOrDefault("name", "") + "】，"
                        + "联系人：" + args.getOrDefault("contactPerson", "无")
                        + "，电话：" + args.getOrDefault("phone", "无")
                        + "，是否确认？";
            }
            case "customer_update" -> {
                return "将修改客户 ID=" + args.getOrDefault("id", "") + " 的信息，是否确认？";
            }
            case "customer_delete" -> {
                return "将删除客户 ID=" + args.getOrDefault("id", "") + "（删除后不可恢复），是否确认？";
            }
            case "customer_import" -> {
                Object csv = args.get("csvText");
                int lines = 0;
                if (csv instanceof String s && !s.isBlank()) {
                    lines = (int) s.lines().filter(l -> !l.isBlank()).count();
                }
                return "将批量导入 " + lines + " 条客户数据，是否确认？";
            }
            case "notice_create" -> {
                return "将新建公告【" + args.getOrDefault("title", "") + "】（保存为草稿，不自动发布），是否确认？";
            }
            case "notice_update" -> {
                String action = "1".equals(String.valueOf(args.get("status"))) ? "并发布" : "";
                return "将修改公告 ID=" + args.getOrDefault("id", "") + action + "，是否确认？";
            }
            case "notice_delete" -> {
                return "将删除公告 ID=" + args.getOrDefault("id", "") + "（删除后不可恢复），是否确认？";
            }
            case "create_user" -> {
                Object uname = args.get("username");
                String nick = StrUtil.toStringOrNull(args.get("nickname"));
                boolean customPwd = args.get("password") != null
                        && StrUtil.isNotBlank(StrUtil.toStringOrNull(args.get("password")));
                return "将新建用户【" + uname + "】（昵称："
                        + (StrUtil.isBlank(nick) ? uname : nick) + "），初始密码"
                        + (customPwd ? "为指定密码" : "为默认 123456")
                        + "，不分配任何角色。是否确认？";
            }
            case "reset_user_password" -> {
                Object uid = args.get("userId");
                boolean custom = args.get("newPassword") != null
                        && StrUtil.isNotBlank(StrUtil.toStringOrNull(args.get("newPassword")));
                return "将重置用户 ID=" + uid + " 的登录密码为"
                        + (custom ? "指定的新密码" : "默认密码 123456") + "，是否确认？";
            }
            default -> {
                return "将执行操作【" + toolName + "】，是否确认？";
            }
        }
    }

    private void send(SseEmitter emitter, String event, Object data) throws IOException {
        emitter.send(SseEmitter.event().name(event).data(JSONUtil.toJsonStr(data)));
    }

    private void sendQuietly(SseEmitter emitter, String event, Object data) {
        try {
            send(emitter, event, data);
        } catch (IOException e) {
            throw new RuntimeException("SSE 发送失败(客户端可能已断开)", e);
        }
    }
}
