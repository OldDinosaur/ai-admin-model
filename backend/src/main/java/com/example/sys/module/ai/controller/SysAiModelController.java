package com.example.sys.module.ai.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.ai.client.ChatCompletionResult;
import com.example.sys.module.ai.dto.ModelQuery;
import com.example.sys.module.ai.entity.SysAiModel;
import com.example.sys.module.ai.service.SysAiModelService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "AI 助手-模型配置")
@RestController
@RequestMapping("/ai/models")
@RequiredArgsConstructor
public class SysAiModelController {

    private final SysAiModelService modelService;

    @Operation(summary = "分页查询(api_key 脱敏)")
    @RequiresPermission("ai:model:list")
    @PostMapping("/page")
    public R<PageResult<SysAiModel>> page(@RequestBody ModelQuery q) {
        Page<SysAiModel> page = modelService.page(q.current(), q.size(), q.keyword());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "启用模型列表(供对话切换, 仅需登录)")
    @PostMapping("/enabled")
    public R<List<SysAiModel>> enabled() {
        return R.ok(modelService.listEnabled());
    }

    @Operation(summary = "详情(api_key 脱敏)")
    @RequiresPermission("ai:model:query")
    @PostMapping("/{id}")
    public R<SysAiModel> get(@PathVariable Long id) {
        return R.ok(modelService.getMasked(id));
    }

    @Operation(summary = "新增")
    @RequiresPermission("ai:model:add")
    @Log("AI模型-新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody SysAiModel model) {
        model.setId(null);
        modelService.save(model);
        return R.ok();
    }

    @Operation(summary = "修改(api_key 留空则保留原值)")
    @RequiresPermission("ai:model:edit")
    @Log("AI模型-修改")
    @PutMapping
    public R<Void> update(@Valid @RequestBody SysAiModel model) {
        modelService.save(model);
        return R.ok();
    }

    @Operation(summary = "设为默认")
    @RequiresPermission("ai:model:edit")
    @Log("AI模型-设默认")
    @PutMapping("/{id}/default")
    public R<Void> setDefault(@PathVariable Long id) {
        modelService.setDefault(id);
        return R.ok();
    }

    @Operation(summary = "启用/停用")
    @RequiresPermission("ai:model:edit")
    @Log("AI模型-改状态")
    @PutMapping("/{id}/enabled")
    public R<Void> changeEnabled(@PathVariable Long id, @RequestParam Integer enabled) {
        modelService.changeEnabled(id, enabled);
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("ai:model:remove")
    @Log("AI模型-删除")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        modelService.remove(id);
        return R.ok();
    }

    @Operation(summary = "测试连通性(返回真实 token 用量)")
    @RequiresPermission("ai:model:edit")
    @Log("AI模型-测试连通性")
    @PostMapping("/{id}/test")
    public R<ChatCompletionResult.TestResult> test(@PathVariable Long id) {
        return R.ok(modelService.test(id));
    }

    @Operation(summary = "测试未保存的模型配置(弹窗内测试)")
    @RequiresPermission("ai:model:edit")
    @Log("AI模型-测试配置")
    @PostMapping("/test")
    public R<ChatCompletionResult.TestResult> testDraft(@RequestBody SysAiModel draft) {
        return R.ok(modelService.testDraft(draft));
    }

    @Operation(summary = "查询供应商可用模型列表")
    @RequiresPermission("ai:model:edit")
    @PostMapping("/remote-models")
    public R<String> listRemoteModels(@RequestBody SysAiModel draft) {
        return R.ok(modelService.listRemoteModels(draft));
    }

    @Operation(summary = "查询供应商账户余额(Kimi/Moonshot)")
    @RequiresPermission("ai:model:edit")
    @PostMapping("/balance")
    public R<String> queryBalance(@RequestBody SysAiModel draft) {
        return R.ok(modelService.queryBalance(draft));
    }
}
