package com.example.sys.module.ai.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.dto.AiToolView;
import com.example.sys.module.ai.entity.SysAiTool;
import com.example.sys.module.ai.mapper.SysAiToolMapper;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AI 工具开关配置。工具定义以代码（{@link ToolRegistry} 收集的 {@link AiTool}）为准，
 * 本表仅维护运行时可配项（启用/排序/备注）。读取时以代码为主、合并库配置；
 * 库中无记录时回退默认（只读工具启用、写工具禁用），保证未同步时写工具不会漏网。
 * <p>缓存：工具开关表行数极少（~11 行），但每次对话都会查询。用 30 秒 TTL 的内存缓存减少 DB 压力，
 * 在 {@link #changeEnabled} / {@link #update} 时主动失效。
 */
@Service
@RequiredArgsConstructor
public class SysAiToolService {

    private static final long CACHE_TTL_MS = 30_000L;

    private final SysAiToolMapper toolMapper;
    private final ToolRegistry toolRegistry;

    /** 简单内存缓存：snapshot + 过期时间戳。 */
    private final AtomicReference<CacheSnapshot> cache = new AtomicReference<>();

    private record CacheSnapshot(Map<String, SysAiTool> dbMap, long expiresAt) {
    }

    /** 工具管理页列表：代码工具（代码为源），合并库开关配置，按 sort、name 排序。 */
    public List<AiToolView> listView() {
        Map<String, SysAiTool> db = getDbMap();
        List<AiToolView> list = new ArrayList<>();
        for (AiTool tool : toolRegistry.codeTools()) {
            SysAiTool row = db.get(tool.name());
            int enabled = row != null ? nz(row.getEnabled()) : (tool.write() ? 0 : 1);
            int sort = row != null && row.getSort() != null ? row.getSort() : 0;
            String remark = row != null ? StrUtil.nullToEmpty(row.getRemark()) : "";
            list.add(new AiToolView(tool.name(), tool.description(), tool.module(),
                    tool.requiredPermission(), tool.write(), enabled, sort, remark));
        }
        list.sort(Comparator.comparingInt(AiToolView::sort).thenComparing(AiToolView::name));
        return list;
    }

    /** 当前启用（对 AI 可见）的工具名集合：代码工具按库开关/默认（只读启用、写禁用）。 */
    public Set<String> enabledToolNames() {
        Map<String, SysAiTool> db = getDbMap();
        Set<String> names = new HashSet<>();
        for (AiTool tool : toolRegistry.codeTools()) {
            SysAiTool row = db.get(tool.name());
            boolean enabled = row != null ? (nz(row.getEnabled()) == 1) : !tool.write();
            if (enabled) {
                names.add(tool.name());
            }
        }
        return names;
    }

    /** 执行闸门用：单个工具是否启用。走缓存，避免每次工具执行都查库。 */
    public boolean isEnabled(String toolName) {
        Map<String, SysAiTool> db = getDbMap();
        SysAiTool row = db.get(toolName);
        if (row != null) {
            return nz(row.getEnabled()) == 1;
        }
        AiTool tool = toolRegistry.get(toolName);
        return tool != null && !tool.write();
    }

    public void changeEnabled(String toolName, Integer enabled) {
        SysAiTool row = requireRow(toolName);
        SysAiTool upd = new SysAiTool();
        upd.setId(row.getId());
        upd.setEnabled(enabled != null && enabled == 1 ? 1 : 0);
        toolMapper.updateById(upd);
        invalidateCache();
    }

    /** 仅允许修改排序与备注；write/所需权限由代码决定，不可经此修改。 */
    public void update(String toolName, Integer sort, String remark) {
        SysAiTool row = requireRow(toolName);
        SysAiTool upd = new SysAiTool();
        upd.setId(row.getId());
        upd.setSort(sort == null ? 0 : sort);
        upd.setRemark(StrUtil.nullToEmpty(remark));
        toolMapper.updateById(upd);
        invalidateCache();
    }

    private SysAiTool requireRow(String toolName) {
        SysAiTool row = getByName(toolName);
        if (row == null) {
            throw BizException.raw("AI 工具不存在: " + toolName);
        }
        return row;
    }

    private SysAiTool getByName(String toolName) {
        return toolMapper.selectOne(new LambdaQueryWrapper<SysAiTool>()
                .eq(SysAiTool::getToolName, toolName)
                .last("limit 1"));
    }

    /** 带缓存的 dbMap：30 秒 TTL，写操作后主动失效。 */
    private Map<String, SysAiTool> getDbMap() {
        CacheSnapshot snap = cache.get();
        if (snap != null && System.currentTimeMillis() < snap.expiresAt()) {
            return snap.dbMap();
        }
        Map<String, SysAiTool> fresh = loadDbMap();
        cache.set(new CacheSnapshot(fresh, System.currentTimeMillis() + CACHE_TTL_MS));
        return fresh;
    }

    private void invalidateCache() {
        cache.set(null);
    }

    private Map<String, SysAiTool> loadDbMap() {
        Map<String, SysAiTool> map = new HashMap<>();
        for (SysAiTool t : toolMapper.selectList(null)) {
            map.put(t.getToolName(), t);
        }
        return map;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
