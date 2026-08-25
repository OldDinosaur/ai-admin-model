package com.example.sys.module.i18n.dto;

import cn.hutool.core.util.StrUtil;

/** 公开文案加载请求。lang 缺省 zh-CN，复刻原 @RequestParam(defaultValue="zh-CN")。 */
public record LangReq(String lang) {
    public LangReq {
        if (StrUtil.isBlank(lang)) lang = "zh-CN";
    }
}
