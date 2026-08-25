package com.example.sys.common.exception;

import com.example.sys.common.result.ResultCode;
import com.example.sys.common.util.MessageUtils;
import lombok.Getter;

/**
 * 业务异常。message 在抛出时即按当前 Locale 解析好，交给全局处理器直接返回。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /** 用 i18n key 构造（推荐）。 */
    public static BizException of(String msgKey, Object... args) {
        return new BizException(ResultCode.ERROR.getCode(), MessageUtils.message(msgKey, args));
    }

    /** 用预定义状态码构造。 */
    public static BizException of(ResultCode rc) {
        return new BizException(rc.getCode(), MessageUtils.message(rc.getMsgKey()));
    }

    /** 指定状态码 + i18n key。 */
    public static BizException of(ResultCode rc, String msgKey, Object... args) {
        return new BizException(rc.getCode(), MessageUtils.message(msgKey, args));
    }

    /** 直接用原文构造（不走 i18n）。 */
    public static BizException raw(String message) {
        return new BizException(ResultCode.ERROR.getCode(), message);
    }
}
