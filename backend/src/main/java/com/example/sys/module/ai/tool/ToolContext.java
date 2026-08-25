package com.example.sys.module.ai.tool;

import com.example.sys.security.LoginUser;

/**
 * 工具执行上下文：携带真实登录用户与请求信息，供服务端重新鉴权与审计。
 * 注意：这里的 user 是【当前登录用户】，不是模型——鉴权永远以此为准。
 */
public record ToolContext(LoginUser user, Long conversationId, String ip, String model) {
}
