package com.example.sys.module.i18n.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.i18n.dto.I18nQuery;
import com.example.sys.module.i18n.dto.LangReq;
import com.example.sys.module.i18n.entity.SysI18n;
import com.example.sys.module.i18n.service.SysI18nService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 国际化文案接口。
 * <p>POST /i18n/messages 为公开接口（在放行名单中，前端启动时加载）；
 * 管理类接口全部挂在 /i18n/manage 下，避免与放行路径冲突（放行名单按路径匹配、不区分方法）。
 */
@Tag(name = "国际化文案")
@RestController
@RequestMapping("/i18n")
@RequiredArgsConstructor
public class SysI18nController {

    private final SysI18nService i18nService;

    @Operation(summary = "加载某语言文案(公开, 前端启动时调用)")
    @PostMapping("/messages")
    public R<Map<String, String>> messages(@RequestBody(required = false) LangReq body) {
        return R.ok(i18nService.messages(body == null ? "zh-CN" : body.lang()));
    }

    @Operation(summary = "分页查询")
    @RequiresPermission("i18n:message:list")
    @PostMapping("/manage/page")
    public R<PageResult<SysI18n>> page(@RequestBody I18nQuery q) {
        Page<SysI18n> page = i18nService.page(q.current(), q.size(), q.lang(), q.keyword());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "新增")
    @RequiresPermission("i18n:message:add")
    @Log("国际化-新增")
    @PostMapping("/manage")
    public R<Void> create(@Valid @RequestBody SysI18n entity) {
        entity.setId(null);
        i18nService.save(entity);
        return R.ok();
    }

    @Operation(summary = "修改")
    @RequiresPermission("i18n:message:edit")
    @Log("国际化-修改")
    @PutMapping("/manage")
    public R<Void> update(@Valid @RequestBody SysI18n entity) {
        i18nService.save(entity);
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("i18n:message:remove")
    @Log("国际化-删除")
    @DeleteMapping("/manage/{id}")
    public R<Void> remove(@PathVariable Long id) {
        i18nService.remove(id);
        return R.ok();
    }
}
