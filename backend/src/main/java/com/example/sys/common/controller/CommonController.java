package com.example.sys.common.controller;

import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.exception.BizException;
import com.example.sys.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 统一文件上传 / 下载接口。所有业务模块复用此接口上传文件，
 * 拿到 filePath 后再各自保存业务附件记录。
 */
@Tag(name = "通用-文件")
@RestController
@RequestMapping("/common")
@RequiredArgsConstructor
public class CommonController {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    /** 最大 10MB */
    private static final long MAX_SIZE = 10 * 1024 * 1024;

    @Operation(summary = "上传文件")
    @PostMapping("/upload")
    public R<Map<String, Object>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "dir", required = false, defaultValue = "common") String dir
    ) throws IOException {
        if (file.isEmpty()) {
            throw BizException.raw("文件不能为空");
        }
        if (file.getSize() > MAX_SIZE) {
            throw BizException.raw("文件大小不能超过 10MB");
        }
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown";
        String ext = originalName.contains(".") ? originalName.substring(originalName.lastIndexOf('.')) : "";
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;
        // 对 dir 做安全校验，防止路径穿越
        String safeDir = dir.replaceAll("[^a-zA-Z0-9_-]", "");
        if (safeDir.isBlank()) {
            safeDir = "common";
        }
        Path dirPath = Paths.get(uploadDir, safeDir);
        Files.createDirectories(dirPath);
        Path dest = dirPath.resolve(storedName);
        Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fileName", originalName);
        result.put("filePath", safeDir + "/" + storedName);
        result.put("fileSize", file.getSize());
        result.put("mimeType", file.getContentType() != null ? file.getContentType() : "application/octet-stream");
        return R.ok(result);
    }

    @Operation(summary = "下载文件")
    @GetMapping("/download")
    public void download(@RequestParam("path") String filePath, HttpServletResponse response) throws IOException {
        Path file = resolveSafe(filePath);
        if (!Files.exists(file) || Files.isDirectory(file)) {
            throw BizException.raw("文件不存在");
        }
        String fileName = file.getFileName().toString();
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + URLEncoder.encode(fileName, StandardCharsets.UTF_8) + "\"");
        response.setContentLengthLong(Files.size(file));
        Files.copy(file, response.getOutputStream());
        response.getOutputStream().flush();
    }

    @Operation(summary = "删除文件")
    @RequiresPermission("common:file:delete")
    @DeleteMapping("/file")
    public R<Void> deleteFile(@RequestParam("path") String filePath) throws IOException {
        Path file = resolveSafe(filePath);
        Files.deleteIfExists(file);
        return R.ok();
    }

    /**
     * 解析并校验业务文件相对路径：规范化后必须仍位于 uploadDir 之内。
     * <p>采用「规范化 + 前缀包含」白名单式校验，取代原先的 {@code contains("..")} 黑名单：
     * <ul>
     *   <li>相对穿越（{@code ../}）经 {@link Path#normalize()} 归一后被前缀校验拒绝；</li>
     *   <li>绝对路径（如 {@code /etc/passwd}、{@code C:\\...}）经 {@link Path#resolve(String)}
     *       覆盖语义得到自身，前缀校验同样拒绝；</li>
     *   <li>非法字符（如 Windows 下位置非法的冒号）抛 InvalidPathException，统一转为友好错误。</li>
     * </ul>
     */
    private Path resolveSafe(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw BizException.raw("文件路径不能为空");
        }
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target;
        try {
            target = base.resolve(filePath).normalize();
        } catch (java.nio.file.InvalidPathException e) {
            throw BizException.raw("非法文件路径");
        }
        if (!target.startsWith(base)) {
            throw BizException.raw("非法文件路径");
        }
        return target;
    }
}
