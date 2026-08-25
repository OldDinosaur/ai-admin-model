package com.example.sys.module.ai.tool;

import cn.hutool.core.util.StrUtil;

import java.util.Map;

/**
 * 工具参数解析辅助方法集中点。所有 {@link AiTool} 实现共用，消除各工具中重复定义的 str/intOrNull/longOrNull。
 */
public final class ToolArgs {

    private ToolArgs() {
    }

    /** 取字符串参数，空白返回 null。 */
    public static String str(Map<String, Object> args, String key) {
        if (args == null || args.get(key) == null) {
            return null;
        }
        String s = args.get(key).toString();
        return StrUtil.isBlank(s) ? null : s.trim();
    }

    /** 取原始字符串（不 trim），null 返回 null。 */
    public static String rawStr(Map<String, Object> args, String key) {
        if (args == null || args.get(key) == null) {
            return null;
        }
        return args.get(key).toString();
    }

    /** 取 Integer 参数，无法解析返回 null。 */
    public static Integer intOrNull(Map<String, Object> args, String key) {
        Long v = longOrNull(args, key);
        return v == null ? null : v.intValue();
    }

    /** 取 Long 参数，无法解析返回 null。 */
    public static Long longOrNull(Map<String, Object> args, String key) {
        if (args == null || args.get(key) == null) {
            return null;
        }
        Object v = args.get(key);
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(v.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
