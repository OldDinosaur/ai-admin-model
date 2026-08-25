package com.example.sys.module.demo.notice.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.module.demo.notice.entity.DemoNotice;
import com.example.sys.module.demo.notice.mapper.DemoNoticeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 公告业务服务。分页/列表/详情/保存/删除/导出，供 Controller 与 AI 工具共用。
 * 无独立接口层，直接以 {@link DemoNoticeMapper} 为数据出入口（与本项目其它模块一致）。
 */
@Service
@RequiredArgsConstructor
public class DemoNoticeService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DemoNoticeMapper noticeMapper;

    public Page<DemoNotice> page(long current, long size, String keyword, Integer status, Integer type) {
        return noticeMapper.selectPage(new Page<>(current, size), query(keyword, status, type));
    }

    /** 不分页列表（用于导出），limit 兜底 1，防止全表拉取。 */
    public List<DemoNotice> list(String keyword, Integer status, Integer type, int limit) {
        return noticeMapper.selectList(query(keyword, status, type).last("limit " + Math.max(1, limit)));
    }

    private LambdaQueryWrapper<DemoNotice> query(String keyword, Integer status, Integer type) {
        return new LambdaQueryWrapper<DemoNotice>()
                .and(StrUtil.isNotBlank(keyword),
                        w -> w.like(DemoNotice::getTitle, keyword).or().like(DemoNotice::getContent, keyword))
                .eq(status != null, DemoNotice::getStatus, status)
                .eq(type != null, DemoNotice::getType, type)
                .orderByDesc(DemoNotice::getId);
    }

    public DemoNotice getById(Long id) {
        return noticeMapper.selectById(id);
    }

    public void save(DemoNotice entity) {
        if (entity.getId() == null) {
            noticeMapper.insert(entity);
        } else {
            noticeMapper.updateById(entity);
        }
    }

    public void remove(Long id) {
        noticeMapper.deleteById(id);
    }

    /** 生成 CSV（含表头，UTF-8）。类型/状态转可读文案。供导出接口与 AI 导出工具复用。 */
    public String toCsv(List<DemoNotice> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("id,标题,类型,状态,创建时间\n");
        for (DemoNotice n : rows) {
            sb.append(n.getId()).append(',')
                    .append(csv(n.getTitle())).append(',')
                    .append(typeLabel(n.getType())).append(',')
                    .append(statusLabel(n.getStatus())).append(',')
                    .append(n.getCreateTime() == null ? "" : n.getCreateTime().format(DTF))
                    .append('\n');
        }
        return sb.toString();
    }

    public static String typeLabel(Integer type) {
        return type != null && type == 2 ? "公告" : "通知";
    }

    public static String statusLabel(Integer status) {
        return status != null && status == 1 ? "已发布" : "草稿";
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
