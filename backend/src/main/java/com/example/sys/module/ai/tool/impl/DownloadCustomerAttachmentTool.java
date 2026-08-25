package com.example.sys.module.ai.tool.impl;

import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolAttachment;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.demo.customer.entity.DemoCustomerAttachment;
import com.example.sys.module.demo.customer.service.DemoCustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 下载客户附件文件（只读，无需人工确认）。需要 demo:customer:list 权限。
 * <p>支持两种用法：
 * <ul>
 *   <li>指定 attachmentId —— 直接下载该附件；</li>
 *   <li>指定 customerId —— 若该客户仅 1 个附件则自动下载，多个则返回清单供模型追问。</li>
 * </ul>
 * <p>文件以 Base64 编码嵌入 SSE download 事件下发前端，前端自动解码还原为二进制文件。
 * 为避免 SSE 传输过大，单文件上限 {@value #MAX_DOWNLOAD_SIZE} 字节（约 3MB），
 * 超限则提示用户到客户详情页下载。
 * <p>注意：{@link #attachment} 在 {@link ToolExecutor} 的异步执行之后由编排线程调用，
 * 与 {@link #execute} 不在同一线程，因此<b>不使用 ThreadLocal</b>，
 * 而是直接从 result（execute 返回值）中取 attachmentId 后重新查库。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DownloadCustomerAttachmentTool implements AiTool {

    /** 单文件下载大小上限（3MB），超限不内嵌，提示用户到详情页下载。 */
    private static final long MAX_DOWNLOAD_SIZE = 3 * 1024 * 1024;

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_download_attachment";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "下载客户的附件文件（如 Excel、PDF、图片等）。可指定 attachmentId 下载特定文件，"
                + "或指定 customerId 列出该客户的所有附件供选择。"
                + "attachmentId 可从 customer_search 工具的返回结果中获取。"
                + "执行后系统会在聊天中提供「下载」按钮，请提示用户点击下载。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .integer("attachmentId", "附件ID（优先使用；可从 customer_search 结果的 attachments[].id 获取）")
                .integer("customerId", "客户ID（当未指定 attachmentId 时，列出该客户的附件清单；若仅 1 个附件则自动下载）")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:customer:list";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        Long attachmentId = ToolArgs.longOrNull(args, "attachmentId");
        Long customerId = ToolArgs.longOrNull(args, "customerId");

        // 优先按 attachmentId 下载
        if (attachmentId != null) {
            DemoCustomerAttachment att = customerService.getAttachment(attachmentId);
            if (att == null) {
                throw BizException.raw("附件不存在（ID=" + attachmentId + "）");
            }
            return prepareDownload(att);
        }

        // 按 customerId 列出附件
        if (customerId != null) {
            List<DemoCustomerAttachment> list = customerService.listAttachments(customerId);
            if (list.isEmpty()) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("count", 0);
                result.put("note", "该客户没有附件。");
                return result;
            }
            if (list.size() == 1) {
                return prepareDownload(list.get(0));
            }
            // 多个附件：返回清单，让模型追问用户选哪个
            List<Map<String, Object>> attachments = new ArrayList<>();
            for (DemoCustomerAttachment att : list) {
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("attachmentId", att.getId());
                a.put("fileName", att.getFileName());
                a.put("fileSize", att.getFileSize());
                a.put("mimeType", att.getMimeType());
                a.put("createTime", att.getCreateTime() == null ? "" : att.getCreateTime().format(DTF));
                attachments.add(a);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("count", list.size());
            result.put("attachments", attachments);
            result.put("note", "该客户有 " + list.size() + " 个附件，请告知用户选择要下载的附件，并提供对应的 attachmentId。");
            return result;
        }

        throw BizException.raw("请提供 attachmentId 或 customerId 参数");
    }

    @SuppressWarnings("unchecked")
    @Override
    public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
        // 从 execute() 返回值中取 attachmentId（跨线程安全，不依赖 ThreadLocal）
        if (!(result instanceof Map<?, ?> map)) {
            return null;
        }
        Object attachmentIdVal = map.get("attachmentId");
        if (attachmentIdVal == null) {
            return null;
        }
        Long attachmentId;
        try {
            attachmentId = Long.valueOf(attachmentIdVal.toString());
        } catch (NumberFormatException e) {
            return null;
        }

        DemoCustomerAttachment att = customerService.getAttachment(attachmentId);
        if (att == null) {
            return null;
        }

        // 再次校验大小（防止 execute 后文件被替换）
        if (att.getFileSize() != null && att.getFileSize() > MAX_DOWNLOAD_SIZE) {
            return null;
        }

        try {
            Path file = Paths.get(uploadDir, att.getFilePath());
            if (!Files.exists(file)) {
                log.warn("附件文件不存在: {}", file);
                return null;
            }
            byte[] bytes = Files.readAllBytes(file);
            String base64 = Base64.getEncoder().encodeToString(bytes);
            String mimeType = att.getMimeType() != null ? att.getMimeType() : "application/octet-stream";
            // "base64:" 前缀约定，前端 saveFile() 据此自动解码为二进制
            return new ToolAttachment(att.getFileName(), mimeType, "base64:" + base64);
        } catch (Exception e) {
            log.error("读取附件文件失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 准备下载：校验文件大小，返回给模型的精简信息（不含文件内容）。
     * attachmentId 写入返回值，供 attachment() 跨线程复用查库。
     */
    private Map<String, Object> prepareDownload(DemoCustomerAttachment att) {
        // 超限：不内嵌，提示用户到详情页下载
        if (att.getFileSize() != null && att.getFileSize() > MAX_DOWNLOAD_SIZE) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tooLarge", true);
            result.put("fileName", att.getFileName());
            result.put("fileSize", att.getFileSize());
            result.put("note", "文件过大（" + formatSize(att.getFileSize()) + "），无法在对话中直接下载，请到客户详情页下载该附件。");
            return result;
        }

        // 文件存在性预检
        Path file = Paths.get(uploadDir, att.getFilePath());
        if (!Files.exists(file)) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("error", true);
            result.put("fileName", att.getFileName());
            result.put("note", "附件文件在服务器上不存在，可能已被移除。");
            return result;
        }

        // attachmentId 写入返回值，attachment() 据此重新查库
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("attachmentId", att.getId());
        result.put("fileName", att.getFileName());
        result.put("fileSize", att.getFileSize());
        result.put("mimeType", att.getMimeType());
        result.put("customerId", att.getCustomerId());
        result.put("note", "文件已准备好，请提示用户点击下载按钮保存。");
        return result;
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024));
    }
}
