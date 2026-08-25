package com.example.sys.module.ai.tool;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工具参数 JSON Schema 构建器（OpenAI function parameters 格式）。
 * <p>用流式 API 代替每个工具中重复的 LinkedHashMap 手写 Schema，减少样板代码。
 * <pre>
 * // 示例
 * ToolSchema.create()
 *     .string("keyword", "搜索关键字，可选")
 *     .integer("type", "类型筛选", List.of(1, 2))
 *     .required("keyword")
 *     .build();
 * </pre>
 */
public final class ToolSchema {

    private final Map<String, Object> properties = new LinkedHashMap<>();
    private final List<String> required = new ArrayList<>();

    private ToolSchema() {
    }

    public static ToolSchema create() {
        return new ToolSchema();
    }

    /** 添加 string 类型参数。 */
    public ToolSchema string(String name, String description) {
        Map<String, Object> prop = new LinkedHashMap<>();
        prop.put("type", "string");
        prop.put("description", description);
        properties.put(name, prop);
        return this;
    }

    /** 添加 integer 类型参数。 */
    public ToolSchema integer(String name, String description) {
        Map<String, Object> prop = new LinkedHashMap<>();
        prop.put("type", "integer");
        prop.put("description", description);
        properties.put(name, prop);
        return this;
    }

    /** 添加 integer 类型参数（带 enum 约束）。 */
    public ToolSchema integer(String name, String description, List<?> enumValues) {
        Map<String, Object> prop = new LinkedHashMap<>();
        prop.put("type", "integer");
        prop.put("description", description);
        prop.put("enum", enumValues);
        properties.put(name, prop);
        return this;
    }

    /** 标记必填参数（可多次调用）。 */
    public ToolSchema required(String name) {
        required.add(name);
        return this;
    }

    /** 构建最终的 JSON Schema Map。 */
    public Map<String, Object> build() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        return schema;
    }
}
