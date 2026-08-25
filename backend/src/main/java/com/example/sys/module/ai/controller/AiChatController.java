package com.example.sys.module.ai.controller;

import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.result.R;
import com.example.sys.common.util.IpUtils;
import com.example.sys.module.ai.dto.ChatReq;
import com.example.sys.module.ai.dto.ConfirmReq;
import com.example.sys.module.ai.entity.SysAiConversation;
import com.example.sys.module.ai.entity.SysAiMessage;
import com.example.sys.module.ai.service.AiChatService;
import com.example.sys.module.ai.service.FileExtractService;
import com.example.sys.module.system.user.service.SysUserService;
import com.example.sys.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Tag(name = "AI 助手-对话")
@RestController
@RequestMapping("/ai/chat")
@RequiredArgsConstructor
public class AiChatController {

    private final AiChatService chatService;
    private final SysUserService userService;
    private final FileExtractService fileExtractService;

    @Operation(summary = "流式对话(SSE)")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatReq req, HttpServletRequest request) {
        // 在请求线程捕获登录用户与 IP，交给异步流处理（不依赖 ThreadLocal 传递）
        LoginUser user = SecurityContextHolder.getRequired();
        String ip = IpUtils.getIpAddr(request);
        return chatService.chat(req, user, ip);
    }

    @Operation(summary = "确认执行写操作(人在回路)")
    @PostMapping("/confirm")
    public R<Object> confirm(@Valid @RequestBody ConfirmReq req, HttpServletRequest request) {
        LoginUser user = SecurityContextHolder.getRequired();
        String ip = IpUtils.getIpAddr(request);
        return R.ok(chatService.confirm(req, user, ip));
    }

    @Operation(summary = "我的 Token 用量")
    @PostMapping("/token-usage")
    public R<Map<String, Long>> tokenUsage() {
        long[] usage = userService.getTokenUsage(SecurityContextHolder.getUserId());
        return R.ok(Map.of("quota", usage[0], "used", usage[1]));
    }

    @Operation(summary = "我的会话列表")
    @PostMapping("/conversations")
    public R<List<SysAiConversation>> conversations() {
        return R.ok(chatService.conversations(SecurityContextHolder.getUserId()));
    }

    @Operation(summary = "会话消息")
    @PostMapping("/conversations/{id}/messages")
    public R<List<SysAiMessage>> messages(@PathVariable Long id) {
        return R.ok(chatService.messages(id, SecurityContextHolder.getUserId()));
    }

    @Operation(summary = "删除会话")
    @DeleteMapping("/conversations/{id}")
    public R<Void> deleteConversation(@PathVariable Long id) {
        chatService.deleteConversation(id, SecurityContextHolder.getUserId());
        return R.ok();
    }

    @Operation(summary = "重命名会话")
    @PutMapping("/conversations/{id}/title")
    public R<Void> renameConversation(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        chatService.renameConversation(id, SecurityContextHolder.getUserId(), body.get("title"));
        return R.ok();
    }

    @Operation(summary = "上传文件并提取文本内容")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Map<String, String>> uploadFile(@RequestParam("file") MultipartFile file) throws IOException {
        // 校验文件大小（10MB）
        if (file.getSize() > 10 * 1024 * 1024) {
            throw com.example.sys.common.exception.BizException.raw("文件大小不能超过 10MB");
        }
        String token = fileExtractService.extractAndCache(file);
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown";
        return R.ok(Map.of(
                "token", token,
                "filename", filename
        ));
    }
}
