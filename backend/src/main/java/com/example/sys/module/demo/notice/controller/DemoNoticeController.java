package com.example.sys.module.demo.notice.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.demo.notice.dto.NoticeQuery;
import com.example.sys.module.demo.notice.entity.DemoNotice;
import com.example.sys.module.demo.notice.service.DemoNoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 业务示例：公告管理。查询走 POST，写操作 POST/PUT/DELETE，导出以二进制流下载。
 * 每个接口用 {@link RequiresPermission} 声明所需权限；同名权限点也被对应 AI 工具引用，
 * 由服务端按当前登录用户统一鉴权（前端 v-hasPermi 仅控制显隐，非安全边界）。
 */
@Tag(name = "业务示例-公告")
@RestController
@RequestMapping("/demo/notices")
@RequiredArgsConstructor
public class DemoNoticeController {

    private final DemoNoticeService noticeService;

    @Operation(summary = "分页查询")
    @RequiresPermission("demo:notice:list")
    @PostMapping("/page")
    public R<PageResult<DemoNotice>> page(@RequestBody NoticeQuery q) {
        Page<DemoNotice> page = noticeService.page(q.current(), q.size(), q.keyword(), q.status(), q.type());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "详情")
    @RequiresPermission("demo:notice:query")
    @PostMapping("/{id}")
    public R<DemoNotice> detail(@PathVariable Long id) {
        return R.ok(noticeService.getById(id));
    }

    @Operation(summary = "新增")
    @RequiresPermission("demo:notice:add")
    @Log("公告-新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody DemoNotice entity) {
        entity.setId(null);
        noticeService.save(entity);
        return R.ok();
    }

    @Operation(summary = "修改")
    @RequiresPermission("demo:notice:edit")
    @Log("公告-修改")
    @PutMapping
    public R<Void> update(@Valid @RequestBody DemoNotice entity) {
        noticeService.save(entity);
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("demo:notice:remove")
    @Log("公告-删除")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        noticeService.remove(id);
        return R.ok();
    }

    @Operation(summary = "导出CSV")
    @RequiresPermission("demo:notice:export")
    @PostMapping("/export")
    public void export(@RequestBody NoticeQuery q, HttpServletResponse response) throws IOException {
        List<DemoNotice> rows = noticeService.list(q.keyword(), q.status(), q.type(), 10000);
        byte[] body = noticeService.toCsv(rows).getBytes(StandardCharsets.UTF_8);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"notices.csv\"");
        // 写 UTF-8 BOM，保证 Excel 正确识别中文编码
        OutputStream out = response.getOutputStream();
        out.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
        out.write(body);
        out.flush();
    }
}
