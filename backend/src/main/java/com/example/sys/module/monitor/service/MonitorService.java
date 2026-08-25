package com.example.sys.module.monitor.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.module.monitor.dto.OnlineUser;
import com.example.sys.module.monitor.entity.SysLoginLog;
import com.example.sys.module.monitor.entity.SysOperLog;
import com.example.sys.module.monitor.mapper.SysLoginLogMapper;
import com.example.sys.module.monitor.mapper.SysOperLogMapper;
import com.example.sys.security.LoginUser;
import com.example.sys.security.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MonitorService {

    private final TokenService tokenService;
    private final SysLoginLogMapper loginLogMapper;
    private final SysOperLogMapper operLogMapper;

    /** 在线用户（按登录时间倒序），可按用户名/IP 过滤。 */
    public List<OnlineUser> onlineUsers(String keyword) {
        return tokenService.listOnline().stream()
                .filter(u -> StrUtil.isBlank(keyword)
                        || StrUtil.containsIgnoreCase(u.getUsername(), keyword)
                        || StrUtil.containsIgnoreCase(u.getIp(), keyword))
                .sorted(Comparator.comparingLong(LoginUser::getLoginTime).reversed())
                .map(u -> new OnlineUser(u.getToken(), u.getUserId(), u.getUsername(),
                        u.getNickname(), u.getIp(), u.getBrowser(), u.getOs(), u.getLoginTime()))
                .toList();
    }

    /** 强制下线。 */
    public void forceLogout(String token) {
        tokenService.forceLogout(token);
    }

    public Page<SysLoginLog> loginLogPage(long current, long size, String username, Integer status) {
        LambdaQueryWrapper<SysLoginLog> qw = new LambdaQueryWrapper<SysLoginLog>()
                .like(StrUtil.isNotBlank(username), SysLoginLog::getUsername, username)
                .eq(status != null, SysLoginLog::getStatus, status)
                .orderByDesc(SysLoginLog::getId);
        return loginLogMapper.selectPage(new Page<>(current, size), qw);
    }

    public Page<SysOperLog> operLogPage(long current, long size, String title, Integer status) {
        LambdaQueryWrapper<SysOperLog> qw = new LambdaQueryWrapper<SysOperLog>()
                .like(StrUtil.isNotBlank(title), SysOperLog::getTitle, title)
                .eq(status != null, SysOperLog::getStatus, status)
                .orderByDesc(SysOperLog::getId);
        return operLogMapper.selectPage(new Page<>(current, size), qw);
    }

    /** 统计用于仪表盘/AI 只读工具。 */
    public long onlineCount() {
        return tokenService.listOnline().size();
    }
}
