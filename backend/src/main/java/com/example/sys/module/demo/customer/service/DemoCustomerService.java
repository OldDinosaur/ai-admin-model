package com.example.sys.module.demo.customer.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.module.demo.customer.entity.DemoCustomer;
import com.example.sys.module.demo.customer.entity.DemoCustomerAttachment;
import com.example.sys.module.demo.customer.mapper.DemoCustomerMapper;
import com.example.sys.module.demo.customer.mapper.DemoCustomerAttachmentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 客户业务服务。分页/列表/详情/保存/删除/导入/导出，供 Controller 与 AI 工具共用。
 * 无独立接口层，直接以 {@link DemoCustomerMapper} 为数据出入口（与本项目其它模块一致）。
 */
@Service
@RequiredArgsConstructor
public class DemoCustomerService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DemoCustomerMapper customerMapper;
    private final DemoCustomerAttachmentMapper attachmentMapper;

    public Page<DemoCustomer> page(long current, long size, String keyword, Integer status, Integer level) {
        return customerMapper.selectPage(new Page<>(current, size), query(keyword, status, level));
    }

    /** 不分页列表（用于导出），limit 兜底 1，防止全表拉取。 */
    public List<DemoCustomer> list(String keyword, Integer status, Integer level, int limit) {
        return customerMapper.selectList(query(keyword, status, level).last("limit " + Math.max(1, limit)));
    }

    private LambdaQueryWrapper<DemoCustomer> query(String keyword, Integer status, Integer level) {
        return new LambdaQueryWrapper<DemoCustomer>()
                .and(StrUtil.isNotBlank(keyword),
                        w -> w.like(DemoCustomer::getName, keyword)
                                .or().like(DemoCustomer::getContactPerson, keyword)
                                .or().like(DemoCustomer::getCompany, keyword)
                                .or().like(DemoCustomer::getPhone, keyword))
                .eq(status != null, DemoCustomer::getStatus, status)
                .eq(level != null, DemoCustomer::getLevel, level)
                .orderByDesc(DemoCustomer::getId);
    }

    public DemoCustomer getById(Long id) {
        return customerMapper.selectById(id);
    }

    public void save(DemoCustomer entity) {
        if (entity.getId() == null) {
            customerMapper.insert(entity);
        } else {
            customerMapper.updateById(entity);
        }
    }

    public void remove(Long id) {
        // 删除客户时一并删除其附件记录
        attachmentMapper.delete(new LambdaQueryWrapper<DemoCustomerAttachment>()
                .eq(DemoCustomerAttachment::getCustomerId, id));
        customerMapper.deleteById(id);
    }

    // ---- 附件相关 ----

    /** 查询某客户的附件列表。 */
    public List<DemoCustomerAttachment> listAttachments(Long customerId) {
        return attachmentMapper.selectList(new LambdaQueryWrapper<DemoCustomerAttachment>()
                .eq(DemoCustomerAttachment::getCustomerId, customerId)
                .orderByDesc(DemoCustomerAttachment::getId));
    }

    /** 保存附件记录。 */
    public void saveAttachment(DemoCustomerAttachment att) {
        attachmentMapper.insert(att);
    }

    /** 按 id 获取附件。 */
    public DemoCustomerAttachment getAttachment(Long id) {
        return attachmentMapper.selectById(id);
    }

    /** 删除附件记录。 */
    public void removeAttachment(Long id) {
        attachmentMapper.deleteById(id);
    }

    /** 批量导入客户（跳过名称为空的行，返回成功条数）。 */
    public int importBatch(List<DemoCustomer> rows) {
        int count = 0;
        for (DemoCustomer c : rows) {
            if (StrUtil.isBlank(c.getName())) {
                continue;
            }
            c.setId(null);
            if (c.getLevel() == null) {
                c.setLevel(1);
            }
            if (c.getStatus() == null) {
                c.setStatus(0);
            }
            customerMapper.insert(c);
            count++;
        }
        return count;
    }

    /**
     * 解析 CSV 文本为客户列表（含表头，UTF-8，兼容 BOM），供「CSV 导入」接口与 AI 导入工具复用。
     * 列顺序：客户名称,联系人,电话,邮箱,公司,等级,状态,备注
     *
     * @param csvText CSV 内容（可带或不带表头；不带表头时按列顺序解析）
     * @param hasHeader 是否跳过第一行表头
     * @return 解析出的客户列表（未入库）
     */
    public List<DemoCustomer> parseCsvText(String csvText, boolean hasHeader) {
        List<DemoCustomer> rows = new ArrayList<>();
        if (StrUtil.isBlank(csvText)) {
            return rows;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(csvText.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = reader.readLine()) != null) {
                if (first) {
                    first = false;
                    if (hasHeader) {
                        continue; // 跳过表头
                    }
                }
                if (line.isBlank()) {
                    continue;
                }
                // 去掉 BOM 前缀
                line = line.replace("\uFEFF", "");
                String[] fields = parseCsvLine(line);
                DemoCustomer c = new DemoCustomer();
                if (fields.length > 0) c.setName(fields[0]);
                if (fields.length > 1) c.setContactPerson(fields[1]);
                if (fields.length > 2) c.setPhone(fields[2]);
                if (fields.length > 3) c.setEmail(fields[3]);
                if (fields.length > 4) c.setCompany(fields[4]);
                if (fields.length > 5) c.setLevel(parseLevel(fields[5]));
                if (fields.length > 6) c.setStatus(parseStatus(fields[6]));
                if (fields.length > 7) c.setRemark(fields[7]);
                rows.add(c);
            }
        } catch (Exception e) {
            throw new RuntimeException("CSV 解析失败：" + e.getMessage(), e);
        }
        return rows;
    }

    /** 解析 CSV 单行（支持双引号转义）。 */
    private String[] parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                fields.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        fields.add(sb.toString().trim());
        return fields.toArray(new String[0]);
    }

    private Integer parseLevel(String v) {
        if (v == null || v.isBlank()) return null;
        return switch (v.trim()) {
            case "VIP", "vip", "2" -> 2;
            case "战略", "3" -> 3;
            default -> 1;
        };
    }

    private Integer parseStatus(String v) {
        if (v == null || v.isBlank()) return null;
        return switch (v.trim()) {
            case "活跃", "1" -> 1;
            case "流失", "2" -> 2;
            default -> 0;
        };
    }

    /** 生成 CSV（含表头，UTF-8）。等级/状态转可读文案。供导出接口与 AI 导出工具复用。 */
    public String toCsv(List<DemoCustomer> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("id,客户名称,联系人,电话,邮箱,公司,等级,状态,创建时间\n");
        for (DemoCustomer c : rows) {
            sb.append(c.getId()).append(',')
                    .append(csv(c.getName())).append(',')
                    .append(csv(c.getContactPerson())).append(',')
                    .append(csv(c.getPhone())).append(',')
                    .append(csv(c.getEmail())).append(',')
                    .append(csv(c.getCompany())).append(',')
                    .append(levelLabel(c.getLevel())).append(',')
                    .append(statusLabel(c.getStatus())).append(',')
                    .append(c.getCreateTime() == null ? "" : c.getCreateTime().format(DTF))
                    .append('\n');
        }
        return sb.toString();
    }

    public static String levelLabel(Integer level) {
        if (level == null) return "普通";
        return switch (level) {
            case 2 -> "VIP";
            case 3 -> "战略";
            default -> "普通";
        };
    }

    public static String statusLabel(Integer status) {
        if (status == null) return "潜在";
        return switch (status) {
            case 1 -> "活跃";
            case 2 -> "流失";
            default -> "潜在";
        };
    }

    /** CSV 字段转义：含逗号/引号/换行时用双引号包裹并转义内部双引号。 */
    private String csv(String v) {
        if (v == null) {
            return "";
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
