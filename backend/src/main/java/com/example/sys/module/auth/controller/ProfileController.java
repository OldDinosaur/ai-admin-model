package com.example.sys.module.auth.controller;

import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.exception.BizException;
import com.example.sys.common.result.R;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.service.SysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * 个人中心：当前登录用户自助管理个人资料、头像、密码。
 * 所有接口仅操作当前登录用户，无需任何权限注解。
 */
@Tag(name = "个人中心")
@RestController
@RequestMapping("/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final SysUserService userService;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    /** 头像最大 2MB */
    private static final long MAX_AVATAR_SIZE = 2 * 1024 * 1024;

    @Operation(summary = "更新个人资料")
    @PutMapping("/info")
    public R<SysUser> updateInfo(@Valid @RequestBody UpdateProfileReq req) {
        Long userId = SecurityContextHolder.getUserId();
        SysUser update = new SysUser();
        update.setId(userId);
        update.setNickname(req.nickname());
        update.setEmail(req.email());
        update.setPhone(req.phone());
        update.setGender(req.gender());
        userService.updateProfile(update);
        return R.ok(userService.getById(userId));
    }

    @Operation(summary = "上传头像")
    @PostMapping("/avatar")
    public R<SysUser> uploadAvatar(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw BizException.raw("文件不能为空");
        }
        if (file.getSize() > MAX_AVATAR_SIZE) {
            throw BizException.raw("头像大小不能超过 2MB");
        }
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "avatar";
        String ext = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf('.')).toLowerCase()
                : ".png";
        // 只允许图片格式
        if (!ext.matches("\\.(png|jpg|jpeg|gif|webp)")) {
            throw BizException.raw("仅支持 PNG / JPG / GIF / WebP 格式");
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;
        Path dirPath = Paths.get(uploadDir, "avatars");
        Files.createDirectories(dirPath);
        Path dest = dirPath.resolve(storedName);
        Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);

        // 更新用户 avatar 字段为相对路径
        String avatarPath = "avatars/" + storedName;
        Long userId = SecurityContextHolder.getUserId();
        userService.updateAvatar(userId, avatarPath);
        return R.ok(userService.getById(userId));
    }

    @Operation(summary = "修改密码")
    @PutMapping("/password")
    public R<Void> changePassword(@Valid @RequestBody ChangePasswordReq req) {
        Long userId = SecurityContextHolder.getUserId();
        userService.changePassword(userId, req.oldPassword(), req.newPassword());
        return R.ok();
    }
}
