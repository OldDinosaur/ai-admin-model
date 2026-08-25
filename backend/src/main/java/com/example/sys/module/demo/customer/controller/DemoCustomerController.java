package com.example.sys.module.demo.customer.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.demo.customer.dto.CustomerQuery;
import com.example.sys.module.demo.customer.entity.DemoCustomer;
import com.example.sys.module.demo.customer.entity.DemoCustomerAttachment;
import com.example.sys.module.demo.customer.service.DemoCustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 业务示例：客户管理。查询走 POST，写操作 POST/PUT/DELETE，导出以二进制流下载，
 * 导入通过 multipart 上传 CSV 并解析。
 */
@Tag(name = "业务示例-客户")
@RestController
@RequestMapping("/demo/customers")
@RequiredArgsConstructor
public class DemoCustomerController {

    private final DemoCustomerService customerService;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Operation(summary = "分页查询")
    @RequiresPermission("demo:customer:list")
    @PostMapping("/page")
    public R<PageResult<DemoCustomer>> page(@RequestBody CustomerQuery q) {
        Page<DemoCustomer> page = customerService.page(q.current(), q.size(), q.keyword(), q.status(), q.level());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "详情")
    @RequiresPermission("demo:customer:query")
    @PostMapping("/{id}")
    public R<DemoCustomer> detail(@PathVariable Long id) {
        return R.ok(customerService.getById(id));
    }

    @Operation(summary = "新增")
    @RequiresPermission("demo:customer:add")
    @Log("客户-新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody DemoCustomer entity) {
        entity.setId(null);
        customerService.save(entity);
        return R.ok();
    }

    @Operation(summary = "修改")
    @RequiresPermission("demo:customer:edit")
    @Log("客户-修改")
    @PutMapping
    public R<Void> update(@Valid @RequestBody DemoCustomer entity) {
        customerService.save(entity);
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("demo:customer:remove")
    @Log("客户-删除")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        customerService.remove(id);
        return R.ok();
    }

    @Operation(summary = "导出CSV")
    @RequiresPermission("demo:customer:export")
    @PostMapping("/export")
    public void export(@RequestBody CustomerQuery q, HttpServletResponse response) throws IOException {
        List<DemoCustomer> rows = customerService.list(q.keyword(), q.status(), q.level(), 10000);
        byte[] body = customerService.toCsv(rows).getBytes(StandardCharsets.UTF_8);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"customers.csv\"");
        // 写 UTF-8 BOM，保证 Excel 正确识别中文编码
        java.io.OutputStream out = response.getOutputStream();
        out.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
        out.write(body);
        out.flush();
    }

    @Operation(summary = "导入CSV")
    @RequiresPermission("demo:customer:add")
    @Log("客户-导入")
    @PostMapping("/import")
    public R<Map<String, Object>> importCustomers(@RequestParam("file") MultipartFile file) throws IOException {
        String csvText = new String(file.getBytes(), StandardCharsets.UTF_8);
        List<DemoCustomer> rows = customerService.parseCsvText(csvText, true);
        int success = customerService.importBatch(rows);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", rows.size());
        result.put("success", success);
        result.put("skipped", rows.size() - success);
        return R.ok(result);
    }

    // ============================================================
    //  客户附件管理
    // ============================================================

    @Operation(summary = "附件列表")
    @RequiresPermission("demo:customer:query")
    @GetMapping("/{id}/attachments")
    public R<List<DemoCustomerAttachment>> listAttachments(@PathVariable Long id) {
        return R.ok(customerService.listAttachments(id));
    }

    @Operation(summary = "保存附件记录")
    @RequiresPermission("demo:customer:edit")
    @Log("客户-保存附件")
    @PostMapping("/{id}/attachments")
    public R<DemoCustomerAttachment> saveAttachment(@PathVariable Long id, @RequestBody DemoCustomerAttachment att) {
        if (customerService.getById(id) == null) {
            throw com.example.sys.common.exception.BizException.raw("客户不存在：id=" + id);
        }
        att.setId(null);
        att.setCustomerId(id);
        customerService.saveAttachment(att);
        return R.ok(att);
    }

    @Operation(summary = "删除附件记录")
    @RequiresPermission("demo:customer:edit")
    @Log("客户-删除附件")
    @DeleteMapping("/attachments/{attId}")
    public R<Void> deleteAttachment(@PathVariable Long attId) {
        DemoCustomerAttachment att = customerService.getAttachment(attId);
        if (att == null) {
            throw com.example.sys.common.exception.BizException.raw("附件不存在");
        }
        // 删除物理文件（通过统一接口路径）
        if (att.getFilePath() != null && !att.getFilePath().isBlank()) {
            try {
                Path file = Paths.get(uploadDir, att.getFilePath());
                Files.deleteIfExists(file);
            } catch (IOException e) {
                // 文件删除失败不阻断记录删除
            }
        }
        // 删除数据库记录
        customerService.removeAttachment(attId);
        return R.ok();
    }
}
