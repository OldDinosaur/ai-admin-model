package com.example.sys.module.ai.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.R;
import com.example.sys.module.ai.dto.AiToolView;
import com.example.sys.module.ai.entity.SysAiTool;
import com.example.sys.module.ai.service.SysAiToolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 工具管理：管理员可动态启用/停用工具、调整排序与备注。
 * <p>工具的 write（是否写操作）与所需权限由代码决定，此处仅读展示、不可修改，
 * 以防把写工具误配成只读而绕过“人在回路”确认。
 */
@Tag(name = "AI 助手-工具管理")
@RestController
@RequestMapping("/ai/tools")
@RequiredArgsConstructor
public class SysAiToolController {

    private final SysAiToolService toolService;

    @Operation(summary = "工具列表(合并代码定义与开关配置)")
    @RequiresPermission("ai:tool:list")
    @PostMapping
    public R<List<AiToolView>> list() {
        return R.ok(toolService.listView());
    }

    @Operation(summary = "启用/停用")
    @RequiresPermission("ai:tool:edit")
    @Log("AI工具-改状态")
    @PutMapping("/{name}/enabled")
    public R<Void> changeEnabled(@PathVariable String name, @RequestParam Integer enabled) {
        toolService.changeEnabled(name, enabled);
        return R.ok();
    }

    @Operation(summary = "修改排序/备注(write 与权限不可改)")
    @RequiresPermission("ai:tool:edit")
    @Log("AI工具-改配置")
    @PutMapping
    public R<Void> update(@RequestBody SysAiTool req) {
        toolService.update(req.getToolName(), req.getSort(), req.getRemark());
        return R.ok();
    }
}
