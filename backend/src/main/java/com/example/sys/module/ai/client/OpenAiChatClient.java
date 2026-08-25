package com.example.sys.module.ai.client;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.sys.common.config.AppProperties;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.entity.SysAiModel;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;


/**
 * OpenAI 兼容的对话补全客户端（流式）。base_url / api_key / model 等均来自 {@link SysAiModel}。
 * 解析 text/event-stream：逐行读取 data: 块，实时把 content 增量回调给上层（SSE 转发），
 * 并按 index 增量拼装 tool_calls。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiChatClient {

    private final AppProperties appProperties;
    private HttpClient httpClient;

    /**
     * 初始化 HTTP 客户端（单例，线程安全）。
     * <p>Java 11+ HttpClient 内部自带连接池，同一实例的请求会自动复用 TCP 连接
     * （HTTP/2 更支持单连接多路复用），无需额外配置 ConnectionPool。
     * 此处设为 HTTP/2 优先（自动降级 HTTP/1.1），配合 connectTimeout 控制建连阶段超时。
     */
    @PostConstruct
    public void init() {
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    /**
     * 发起一次流式补全。
     *
     * @param model    模型配置（含真实 api_key）
     * @param messages 对话消息（OpenAI 格式的 Map 列表）
     * @param tools    工具定义；为空则不带 tools
     * @param onDelta  文本增量回调（用于 SSE 实时转发）
     */
    public ChatCompletionResult stream(SysAiModel model,
                       List<Map<String, Object>> messages,
                       List<Map<String, Object>> tools,
                       Consumer<String> onDelta,
                       Consumer<String> onReasoning) {
        return streamWithRetry(model, messages, tools, onDelta, onReasoning, 0);
    }

    /** 429 限流最大重试次数。 */
    private static final int MAX_429_RETRIES = 2;

    /**
     * 带重试的流式调用。遇到 429 限流时，解析 Retry-After 或默认等待 2 秒后重试，
     * 最多重试 {@value #MAX_429_RETRIES} 次；重试耗尽后抛出异常交给上层 fallback。
     */
    private ChatCompletionResult streamWithRetry(SysAiModel model,
                       List<Map<String, Object>> messages,
                       List<Map<String, Object>> tools,
                       Consumer<String> onDelta,
                       Consumer<String> onReasoning,
                       int retryCount) {
        Map<String, Object> body = buildRequestBody(model, messages, tools, true);

        String url = normalizeBaseUrl(model.getBaseUrl()) + "/chat/completions";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(appProperties.getAi().getRequestTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("Authorization", "Bearer " + model.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(JSONUtil.toJsonStr(body), StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<InputStream> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (resp.statusCode() == 429 && retryCount < MAX_429_RETRIES) {
                // 读取错误响应体后关闭流，避免连接泄漏
                String errBody = new String(resp.body().readAllBytes(), StandardCharsets.UTF_8);
                long waitMs = parseRetryAfterMs(resp, errBody);
                log.warn("模型[{}]触发限流(429)，{}ms 后重试({}/{})", model.getModel(), waitMs, retryCount + 1, MAX_429_RETRIES);
                try {
                    Thread.sleep(waitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                return streamWithRetry(model, messages, tools, onDelta, onReasoning, retryCount + 1);
            }
            if (resp.statusCode() >= 400) {
                String err = new String(resp.body().readAllBytes(), StandardCharsets.UTF_8);
                throw BizException.raw("AI 服务返回错误 " + resp.statusCode() + ": " + StrUtil.brief(err, 300));
            }
            return parseStream(resp.body(), onDelta, onReasoning);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // 网络超时等异常：少量重试（仅第一次）
            if (retryCount < MAX_429_RETRIES && isTransientNetworkError(e)) {
                log.warn("模型[{}]网络异常({})，1s 后重试({}/{})", model.getModel(), e.getMessage(), retryCount + 1, MAX_429_RETRIES);
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                return streamWithRetry(model, messages, tools, onDelta, onReasoning, retryCount + 1);
            }
            log.warn("调用 AI 服务失败: {}", e.getMessage());
            throw BizException.raw("调用 AI 服务失败: " + e.getMessage());
        }
    }

    /** 解析 429 响应中的等待时间（毫秒）。优先 Retry-After 头，其次解析错误消息中的数字，默认 2000ms。 */
    private long parseRetryAfterMs(HttpResponse<?> resp, String errBody) {
        // 1. 优先 HTTP 头 Retry-After（秒）
        String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
        if (StrUtil.isNotBlank(retryAfter)) {
            try {
                return Long.parseLong(retryAfter.trim()) * 1000L;
            } catch (NumberFormatException ignored) {
            }
        }
        // 2. 解析错误消息中的 "after N seconds"
        if (StrUtil.isNotBlank(errBody)) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("after\\s+(\\d+)\\s+second").matcher(errBody);
            if (m.find()) {
                return Long.parseLong(m.group(1)) * 1000L;
            }
        }
        return 2000L;
    }

    /** 判断是否为可重试的瞬态网络错误。 */
    private boolean isTransientNetworkError(Exception e) {
        String msg = e.getMessage();
        if (msg == null) return false;
        return msg.contains("timed out") || msg.contains("connection reset")
                || msg.contains("Connection refused") || msg.contains(" Broken pipe");
    }

    /**
     * 统一构建各平台 Chat Completions 请求体。
     * 适配 DeepSeek / Kimi / 智谱 GLM / 阿里 Qwen / OpenAI 等平台的参数差异。
     */
    private Map<String, Object> buildRequestBody(SysAiModel model,
                                                    List<Map<String, Object>> messages,
                                                    List<Map<String, Object>> tools,
                                                    boolean stream) {
        Map<String, Object> body = new LinkedHashMap<>();
        String mn = model.getModel() == null ? "" : model.getModel().toLowerCase().trim();
        String provider = model.getProvider() == null ? "" : model.getProvider().toLowerCase().trim();

        body.put("model", model.getModel());
        body.put("messages", messages);
        if (stream) {
            body.put("stream", true);
            body.put("stream_options", Map.of("include_usage", true));
        }

        // ── max_tokens vs max_completion_tokens ──
        // DeepSeek-V4、Kimi 新模型、OpenAI o-series 已废弃 max_tokens，改用 max_completion_tokens
        boolean useMaxCompletion = mn.startsWith("kimi-k") || mn.startsWith("kimi-2")
                || mn.startsWith("deepseek-v4") || mn.startsWith("o1") || mn.startsWith("o3") || mn.startsWith("o4");
        if (model.getMaxTokens() != null) {
            if (useMaxCompletion) {
                body.put("max_completion_tokens", model.getMaxTokens());
            } else {
                body.put("max_tokens", model.getMaxTokens());
            }
        }

        // ── temperature ──
        // 思考模式不支持 temperature 的模型：Kimi k2.6/k2.7-code/k3、DeepSeek-V4 思考模式
        boolean skipTemp = mn.startsWith("kimi-k3") || mn.startsWith("kimi-k2.7") || mn.startsWith("kimi-k2.6");
        if (model.getTemperature() != null && !skipTemp) {
            body.put("temperature", model.getTemperature());
        }

        // ── 思考模式 (thinking / reasoning_effort) ──
        // Kimi k2.6: thinking {type:enabled, keep:all}
        if (mn.startsWith("kimi-k2.6")) {
            body.put("thinking", Map.of("type", "enabled", "keep", "all"));
        }
        // kimi-k2.7-code: 服务端默认 enabled+all，无需传
        // kimi-k3: 用 reasoning_effort，默认 max，无需传
        // DeepSeek-V4: thinking 默认开启，reasoning_effort 默认 high
        // 智谱 GLM-4.x+: thinking 默认开启，无需传

        if (tools != null && !tools.isEmpty()) {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }
        return body;
    }

    private ChatCompletionResult parseStream(InputStream in, Consumer<String> onDelta, Consumer<String> onReasoning) throws Exception {
        StringBuilder content = new StringBuilder();
        StringBuilder reasoning = new StringBuilder();
        Map<Integer, ToolCallBuilder> builders = new LinkedHashMap<>();
        String finishReason = null;
        int promptTokens = 0, completionTokens = 0, totalTokens = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || !line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if ("[DONE]".equals(data)) {
                    break;
                }
                JSONObject chunk;
                try {
                    chunk = JSONUtil.parseObj(data);
                } catch (Exception ex) {
                    continue; // 跳过无法解析的块
                }
                // 解析 usage（stream_options.include_usage=true 时，最后一个 chunk 会携带）
                JSONObject usage = chunk.getJSONObject("usage");
                if (usage != null) {
                    promptTokens = usage.getInt("prompt_tokens", 0);
                    completionTokens = usage.getInt("completion_tokens", 0);
                    totalTokens = usage.getInt("total_tokens", 0);
                    log.debug("[STREAM] 收到 usage: prompt={} completion={} total={}", promptTokens, completionTokens, totalTokens);
                }
                JSONArray choices = chunk.getJSONArray("choices");
                if (choices == null || choices.isEmpty()) {
                    continue;
                }
                JSONObject choice = choices.getJSONObject(0);
                if (choice.getStr("finish_reason") != null) {
                    finishReason = choice.getStr("finish_reason");
                }
                JSONObject delta = choice.getJSONObject("delta");
                if (delta == null) {
                    continue;
                }
                // 正文内容
                String c = delta.getStr("content");
                if (StrUtil.isNotEmpty(c)) {
                    content.append(c);
                    onDelta.accept(c);
                }
                // Kimi 思考内容（reasoning_content）：kimi-k3 始终输出，kimi-k2.6 在思考模式下输出
                String rc = delta.getStr("reasoning_content");
                if (StrUtil.isNotEmpty(rc)) {
                    reasoning.append(rc);
                    if (onReasoning != null) {
                        onReasoning.accept(rc);
                    }
                }
                JSONArray toolCalls = delta.getJSONArray("tool_calls");
                if (toolCalls != null) {
                    accumulateToolCalls(toolCalls, builders);
                }
            }
        }

        List<ToolCall> result = new ArrayList<>();
        for (Map.Entry<Integer, ToolCallBuilder> e : builders.entrySet()) {
            ToolCallBuilder b = e.getValue();
            if (StrUtil.isNotBlank(b.name)) {
                // 部分服务商流式不回传 id，用 index 兜底，保证 tool 结果可回引
                String id = StrUtil.isBlank(b.id) ? "call_" + e.getKey() : b.id;
                result.add(new ToolCall(id, b.name, b.args.toString()));
            }
        }
        return new ChatCompletionResult(content.toString(), reasoning.toString(), result, finishReason, promptTokens, completionTokens, totalTokens);
    }

    private void accumulateToolCalls(JSONArray toolCalls, Map<Integer, ToolCallBuilder> builders) {
        for (Object o : toolCalls) {
            JSONObject tc = (JSONObject) o;
            int idx = tc.getInt("index", 0);
            ToolCallBuilder b = builders.computeIfAbsent(idx, k -> new ToolCallBuilder());
            if (tc.getStr("id") != null) {
                b.id = tc.getStr("id");
            }
            JSONObject fn = tc.getJSONObject("function");
            if (fn != null) {
                // 流式后续 chunk 的 name 可能为空字符串 ""，不能覆盖首次设置的函数名
                if (StrUtil.isNotBlank(fn.getStr("name"))) {
                    b.name = fn.getStr("name");
                }
                if (fn.getStr("arguments") != null) {
                    b.args.append(fn.getStr("arguments"));
                }
            }
        }
    }

    private String normalizeBaseUrl(String baseUrl) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    /**
     * 非流式测试调用：发送一条简短消息，返回真实 token 用量。
     * 用于模型管理页"测试连接"功能，验证 baseUrl/apiKey/model 是否可用。
     */
    public ChatCompletionResult.TestResult test(SysAiModel model) {
        // 构建一条简短测试消息，复用 buildRequestBody 统一适配各平台差异
        List<Map<String, Object>> testMessages = List.of(textMessage("user", "Hi"));
        // 临时覆盖 maxTokens 为 16 以降低测试成本
        SysAiModel testModel = copyForTest(model);
        Map<String, Object> body = buildRequestBody(testModel, testMessages, null, false);

        String url = normalizeBaseUrl(model.getBaseUrl()) + "/chat/completions";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + model.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(JSONUtil.toJsonStr(body), StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 400) {
                throw BizException.raw("AI 服务返回错误 " + resp.statusCode() + ": " + StrUtil.brief(resp.body(), 300));
            }
            JSONObject json = JSONUtil.parseObj(resp.body());
            JSONArray choices = json.getJSONArray("choices");
            String content = "";
            if (choices != null && !choices.isEmpty()) {
                content = choices.getJSONObject(0).getJSONObject("message").getStr("content", "");
            }
            JSONObject usage = json.getJSONObject("usage");
            int promptTokens = usage != null ? usage.getInt("prompt_tokens", 0) : 0;
            int completionTokens = usage != null ? usage.getInt("completion_tokens", 0) : 0;
            int totalTokens = usage != null ? usage.getInt("total_tokens", 0) : 0;
            // 从 API 响应中取实际模型名（有些 API 会回显），回退到配置中的 model
            String actualModel = json.getStr("model", model.getModel());
            int contextWindow = resolveContextWindow(actualModel);
            // 解析思考内容（如有）
            String reasoning = "";
            if (choices != null && !choices.isEmpty()) {
                String rc = choices.getJSONObject(0).getJSONObject("message").getStr("reasoning_content", "");
                if (StrUtil.isNotEmpty(rc)) {
                    reasoning = rc;
                }
            }
            return new ChatCompletionResult.TestResult(content, reasoning, promptTokens, completionTokens, totalTokens, contextWindow);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("测试 AI 模型连接失败: {}", e.getMessage());
            throw BizException.raw("测试连接失败: " + e.getMessage());
        }
    }

    /** 构建测试用模型副本（maxTokens=16 降低测试成本）。 */
    private SysAiModel copyForTest(SysAiModel model) {
        SysAiModel copy = new SysAiModel();
        copy.setModel(model.getModel());
        copy.setProvider(model.getProvider());
        copy.setBaseUrl(model.getBaseUrl());
        copy.setApiKey(model.getApiKey());
        copy.setMaxTokens(16);
        copy.setTemperature(model.getTemperature());
        copy.setSystemPrompt(model.getSystemPrompt());
        return copy;
    }

    /** 构建单条文本消息 Map。 */
    private static Map<String, Object> textMessage(String role, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    /** 增量拼装工具调用。 */
    private static class ToolCallBuilder {
        String id;
        String name;
        final StringBuilder args = new StringBuilder();
    }

    // ── Kimi/Moonshot 平台辅助 API ──

    /**
     * 查询模型供应商的可用模型列表（GET /v1/models）。
     * 适用于 Kimi/Moonshot 等兼容 OpenAI 协议的平台。
     * 返回原始 JSON 字符串，由上层解析。
     */
    public String listModels(String baseUrl, String apiKey) {
        String url = normalizeBaseUrl(baseUrl) + "/models";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + apiKey)
                .GET()
                .build();
        try {
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 400) {
                throw BizException.raw("查询模型列表失败 " + resp.statusCode() + ": " + StrUtil.brief(resp.body(), 300));
            }
            return resp.body();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("查询模型列表失败: {}", e.getMessage());
            throw BizException.raw("查询模型列表失败: " + e.getMessage());
        }
    }

    /**
     * 查询 Kimi/Moonshot 账户余额（GET /v1/users/me/balance）。
     * 返回原始 JSON 字符串，由上层解析。
     */
    public String queryBalance(String baseUrl, String apiKey) {
        String url = normalizeBaseUrl(baseUrl) + "/users/me/balance";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + apiKey)
                .GET()
                .build();
        try {
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 400) {
                throw BizException.raw("查询余额失败 " + resp.statusCode() + ": " + StrUtil.brief(resp.body(), 300));
            }
            return resp.body();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("查询余额失败: {}", e.getMessage());
            throw BizException.raw("查询余额失败: " + e.getMessage());
        }
    }

    // ── 模型最大上下文窗口映射表（token 数，含输入+输出）──
    // 精确匹配优先，然后按前缀模糊匹配；未命中返回 0。
    private static final java.util.Map<String, Integer> EXACT_CONTEXT = java.util.Map.ofEntries(
            // ── DeepSeek ──
            java.util.Map.entry("deepseek-chat", 65536),
            java.util.Map.entry("deepseek-reasoner", 65536),
            java.util.Map.entry("deepseek-coder", 65536),
            java.util.Map.entry("deepseek-v4-flash", 1048576),
            java.util.Map.entry("deepseek-v4-pro", 1048576),
            java.util.Map.entry("deepseek-v4-flash-vision-exp", 1048576),
            // ── OpenAI ──
            java.util.Map.entry("gpt-4o", 128000),
            java.util.Map.entry("gpt-4o-mini", 128000),
            java.util.Map.entry("gpt-4-turbo", 128000),
            java.util.Map.entry("gpt-4.1", 1048576),
            java.util.Map.entry("gpt-4", 8192),
            java.util.Map.entry("gpt-3.5-turbo", 16385),
            java.util.Map.entry("o1", 200000),
            java.util.Map.entry("o1-mini", 128000),
            java.util.Map.entry("o3", 200000),
            java.util.Map.entry("o3-mini", 200000),
            java.util.Map.entry("o4-mini", 200000),
            // ── Kimi/Moonshot ──
            java.util.Map.entry("moonshot-v1-8k", 8192),
            java.util.Map.entry("moonshot-v1-32k", 32768),
            java.util.Map.entry("moonshot-v1-128k", 131072),
            java.util.Map.entry("moonshot-v1-auto", 131072),
            java.util.Map.entry("kimi-k3", 262144),
            java.util.Map.entry("kimi-k2.6", 131072),
            java.util.Map.entry("kimi-k2.5", 131072),
            java.util.Map.entry("kimi-k2.7-code", 131072),
            java.util.Map.entry("kimi-k2.7-code-highspeed", 131072),
            java.util.Map.entry("kimi-2.6", 131072),
            // ── 智谱 GLM ──
            java.util.Map.entry("glm-5.3", 1048576),
            java.util.Map.entry("glm-5.2", 1048576),
            java.util.Map.entry("glm-5.1", 204800),
            java.util.Map.entry("glm-5", 204800),
            java.util.Map.entry("glm-4.7", 204800),
            java.util.Map.entry("glm-4.7-flash", 204800),
            java.util.Map.entry("glm-4.6", 204800),
            java.util.Map.entry("glm-4", 131072),
            java.util.Map.entry("glm-4-flash", 131072),
            java.util.Map.entry("glm-4-air", 131072),
            java.util.Map.entry("glm-4-plus", 131072),
            java.util.Map.entry("glm-4-long", 1048576),
            // ── 阿里 Qwen ──
            java.util.Map.entry("qwen3.8-max", 32768),
            java.util.Map.entry("qwen3.7-plus", 131072),
            java.util.Map.entry("qwen3.7-flash", 131072),
            java.util.Map.entry("qwen-turbo", 1048576),
            java.util.Map.entry("qwen-plus", 131072),
            java.util.Map.entry("qwen-max", 32768),
            java.util.Map.entry("qwen2.5-7b-instruct", 32768),
            java.util.Map.entry("qwen2.5-14b-instruct", 32768),
            java.util.Map.entry("qwen2.5-72b-instruct", 131072),
            // ── Meta Llama ──
            java.util.Map.entry("llama3.2", 131072),
            java.util.Map.entry("llama3.2-1b", 131072),
            java.util.Map.entry("llama3.2-3b", 131072),
            // ── Anthropic Claude ──
            java.util.Map.entry("claude-3-5-sonnet", 200000),
            java.util.Map.entry("claude-3-5-haiku", 200000),
            java.util.Map.entry("claude-3-opus", 200000)
    );

    /**
     * 根据模型名解析最大上下文窗口（token 数）。
     * 先精确匹配（忽略大小写），再按前缀模糊匹配。
     */
    public static int resolveContextWindow(String modelName) {
        if (StrUtil.isBlank(modelName)) {
            return 0;
        }
        String name = modelName.toLowerCase().trim();
        // 精确匹配
        Integer exact = EXACT_CONTEXT.get(name);
        if (exact != null) {
            return exact;
        }
        // 前缀模糊匹配
        // DeepSeek
        if (name.startsWith("deepseek-v4")) return 1048576;
        if (name.startsWith("deepseek")) return 65536;
        // OpenAI GPT
        if (name.startsWith("gpt-4.1")) return 1048576;
        if (name.startsWith("gpt-4o")) return 128000;
        if (name.startsWith("gpt-4")) return 128000;
        if (name.startsWith("gpt-3.5")) return 16385;
        if (name.startsWith("o1") || name.startsWith("o3") || name.startsWith("o4")) return 200000;
        // Kimi/Moonshot
        if (name.startsWith("moonshot-v1-8k")) return 8192;
        if (name.startsWith("moonshot-v1-32k")) return 32768;
        if (name.startsWith("moonshot-v1-128k")) return 131072;
        if (name.startsWith("moonshot")) return 8192;
        if (name.startsWith("kimi-k3")) return 262144;
        if (name.startsWith("kimi-k2") || name.startsWith("kimi-2")) return 131072;
        // 智谱 GLM
        if (name.startsWith("glm-5.3") || name.startsWith("glm-5.2")) return 1048576;
        if (name.startsWith("glm-5.1") || name.startsWith("glm-5")) return 204800;
        if (name.startsWith("glm-4.7") || name.startsWith("glm-4.6")) return 204800;
        if (name.startsWith("glm-4")) return 131072;
        if (name.startsWith("glm-3")) return 32768;
        // 阿里 Qwen
        if (name.startsWith("qwen3.8")) return 32768;
        if (name.startsWith("qwen3.7")) return 131072;
        if (name.startsWith("qwen3")) return 131072;
        if (name.startsWith("qwen-turbo")) return 1048576;
        if (name.startsWith("qwen-plus")) return 131072;
        if (name.startsWith("qwen-max")) return 32768;
        if (name.startsWith("qwen2.5") || name.startsWith("qwen2-")) return 32768;
        if (name.startsWith("qwen")) return 32768;
        // Meta Llama
        if (name.startsWith("llama3.2") || name.startsWith("llama-3.2")) return 131072;
        if (name.startsWith("llama3") || name.startsWith("llama-3")) return 8192;
        // Anthropic Claude
        if (name.startsWith("claude-3-5")) return 200000;
        if (name.startsWith("claude-3")) return 200000;
        return 0;
    }
}
