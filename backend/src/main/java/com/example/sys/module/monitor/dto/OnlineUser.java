package com.example.sys.module.monitor.dto;

/** 在线用户视图（脱敏，仅暴露展示与踢人所需字段）。 */
public record OnlineUser(
        String token,
        Long userId,
        String username,
        String nickname,
        String ip,
        String browser,
        String os,
        long loginTime
) {
}
