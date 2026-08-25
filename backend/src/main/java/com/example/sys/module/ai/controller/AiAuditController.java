package com.example.sys.module.ai.controller;

import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.ai.dto.AuditQuery;
import com.example.sys.module.ai.entity.SysAiAudit;
import com.example.sys.module.ai.service.AiAuditService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI 助手-调用审计")
@RestController
@RequestMapping("/ai/audit")
@RequiredArgsConstructor
public class AiAuditController {

    private final AiAuditService auditService;

    @Operation(summary = "分页查询审计记录")
    @RequiresPermission("ai:audit:list")
    @PostMapping
    public R<PageResult<SysAiAudit>> page(@RequestBody AuditQuery q) {
        Page<SysAiAudit> page = auditService.page(q.current(), q.size(), q.toolName(), q.status(),
                q.userName(), q.conversationId(), q.startTime(), q.endTime());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }
}
