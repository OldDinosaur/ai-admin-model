package com.example.sys.module.ai.init;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.sys.module.ai.entity.SysAiTool;
import com.example.sys.module.ai.mapper.SysAiToolMapper;
import com.example.sys.module.ai.tool.AiTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 首启/重启时把代码中新增的 AI 工具同步进 {@code sys_ai_tool}（幂等）。
 * <p>安全取向：新入库的<b>写操作工具默认禁用</b>（enabled=0），需管理员在「工具管理」页显式开启；
 * 只读工具默认启用。已存在记录一律保留管理员的开关/排序/备注设置，不覆盖。
 */
@Slf4j
@Order(2)
@Component
@RequiredArgsConstructor
public class AiToolSyncRunner implements CommandLineRunner {

    private final List<AiTool> tools;
    private final SysAiToolMapper toolMapper;

    @Override
    public void run(String... args) {
        int sort = 0;
        int added = 0;
        for (AiTool tool : tools) {
            sort++;
            SysAiTool exist = toolMapper.selectOne(new LambdaQueryWrapper<SysAiTool>()
                    .eq(SysAiTool::getToolName, tool.name())
                    .last("limit 1"));
            if (exist != null) {
                continue;
            }
            SysAiTool row = new SysAiTool();
            row.setToolName(tool.name());
            row.setEnabled(tool.write() ? 0 : 1);
            row.setSort(sort);
            row.setRemark("");
            toolMapper.insert(row);
            added++;
        }
        if (added > 0) {
            log.info("AI 工具同步：新增 {} 个工具开关配置（写工具默认禁用）", added);
        }
    }
}
