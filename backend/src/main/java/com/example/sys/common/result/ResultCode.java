package com.example.sys.common.result;

import lombok.Getter;

/**
 * 业务状态码。code 与 HTTP 语义对齐，msgKey 走后端 i18n。
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "common.success"),
    ERROR(500, "common.error"),
    BAD_REQUEST(400, "common.error"),
    UNAUTHORIZED(401, "auth.token.invalid"),
    FORBIDDEN(403, "auth.permission.denied"),
    NOT_FOUND(404, "common.error");

    private final int code;
    private final String msgKey;

    ResultCode(int code, String msgKey) {
        this.code = code;
        this.msgKey = msgKey;
    }
}
