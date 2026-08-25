package com.example.sys.module.ai.tool;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工具注册表：收集所有 {@link AiTool} 实现（Spring bean，代码为源），生成对模型暴露的 OpenAI 工具定义。
 * <p>工具的定义（名称/参数/读写/所需权限）由代码决定；{@code sys_ai_tool} 开关表只维护运行时可配项
 * （启用/排序/备注）。工具的启用与否由「工具管理」页维护。
 */
@Component
public class ToolRegistry {

    /** 代码工具（代码为源）。 */
    private final Map<String, AiTool> tools = new LinkedHashMap<>();

    public ToolRegistry(List<AiTool> toolList) {
        for (AiTool tool : toolList) {
            tools.put(tool.name(), tool);
        }
    }

    public AiTool get(String name) {
        return tools.get(name);
    }

    public boolean has(String name) {
        return tools.containsKey(name);
    }

    /** 全部代码工具，供「工具管理」页与同步器使用。 */
    public List<AiTool> codeTools() {
        return new ArrayList<>(tools.values());
    }

    /** 全部运行时工具（等同代码工具）。 */
    public List<AiTool> all() {
        return new ArrayList<>(tools.values());
    }

    /**
     * 生成 OpenAI Chat Completions 的 tools 定义：
     * [{"type":"function","function":{"name","description","parameters"}}]
     */
    public List<Map<String, Object>> toOpenAiTools() {
        return toOpenAiTools(null);
    }

    /**
     * 生成 OpenAI 工具定义，仅暴露 allowedNames 中的工具（null 表示全部）。
     * 用于按「工具管理」的启用开关过滤对模型可见的工具——禁用的工具模型将看不到。
     */
    public List<Map<String, Object>> toOpenAiTools(Collection<String> allowedNames) {
        List<Map<String, Object>> defs = new ArrayList<>();
        for (AiTool tool : all()) {
            if (allowedNames != null && !allowedNames.contains(tool.name())) {
                continue;
            }
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", tool.name());
            function.put("description", tool.description());
            function.put("parameters", tool.parameters());

            Map<String, Object> def = new LinkedHashMap<>();
            def.put("type", "function");
            def.put("function", function);
            defs.add(def);
        }
        return defs;
    }
}
