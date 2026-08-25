package com.example.sys.module.ai.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.client.ChatCompletionResult;
import com.example.sys.module.ai.client.OpenAiChatClient;
import com.example.sys.module.ai.entity.SysAiModel;
import com.example.sys.module.ai.mapper.SysAiModelMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SysAiModelService {

    private static final String MASK = "********";

    private final SysAiModelMapper modelMapper;
    private final OpenAiChatClient chatClient;

    /** 分页（api_key 脱敏）。 */
    public Page<SysAiModel> page(long current, long size, String keyword) {
        LambdaQueryWrapper<SysAiModel> qw = new LambdaQueryWrapper<SysAiModel>()
                .and(StrUtil.isNotBlank(keyword),
                        w -> w.like(SysAiModel::getName, keyword).or().like(SysAiModel::getModel, keyword))
                .orderByDesc(SysAiModel::getIsDefault)
                .orderByAsc(SysAiModel::getSort);
        Page<SysAiModel> page = modelMapper.selectPage(new Page<>(current, size), qw);
        page.getRecords().forEach(this::mask);
        return page;
    }

    /** 启用的模型（下拉切换用，脱敏）。 */
    public List<SysAiModel> listEnabled() {
        List<SysAiModel> list = modelMapper.selectList(new LambdaQueryWrapper<SysAiModel>()
                .eq(SysAiModel::getEnabled, 1)
                .orderByDesc(SysAiModel::getIsDefault)
                .orderByAsc(SysAiModel::getSort));
        list.forEach(this::mask);
        return list;
    }

    /** 详情（脱敏）。 */
    public SysAiModel getMasked(Long id) {
        SysAiModel model = modelMapper.selectById(id);
        if (model != null) {
            mask(model);
        }
        return model;
    }

    /**
     * 供聊天内部使用的原始模型（含真实 api_key），永不经控制器直接返回。
     * modelId 指定且启用则用之；modelId 指定但模型不存在或未启用时抛异常，不再静默降级。
     * modelId 为 null 时走降级逻辑（默认模型 → 任一启用模型）。
     */
    public SysAiModel resolveForChat(Long modelId) {
        SysAiModel model = null;
        if (modelId != null) {
            model = modelMapper.selectById(modelId);
            if (model == null) {
                throw BizException.raw("指定的模型不存在");
            }
            if (model.getEnabled() == null || model.getEnabled() != 1) {
                throw BizException.raw("指定的模型已停用，请先启用");
            }
            return model;
        }
        if (model == null) {
            model = modelMapper.selectOne(new LambdaQueryWrapper<SysAiModel>()
                    .eq(SysAiModel::getEnabled, 1)
                    .eq(SysAiModel::getIsDefault, 1)
                    .last("limit 1"));
        }
        if (model == null) {
            model = modelMapper.selectOne(new LambdaQueryWrapper<SysAiModel>()
                    .eq(SysAiModel::getEnabled, 1)
                    .orderByAsc(SysAiModel::getSort)
                    .last("limit 1"));
        }
        if (model == null) {
            throw BizException.of("ai.noModel");
        }
        return model;
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(SysAiModel model) {
        boolean isNew = model.getId() == null;
        // 更新时若 api_key 为空或仍是脱敏串，则保留原 key
        if (!isNew && (StrUtil.isBlank(model.getApiKey()) || isMasked(model.getApiKey()))) {
            SysAiModel existing = modelMapper.selectById(model.getId());
            model.setApiKey(existing == null ? "" : existing.getApiKey());
        }
        if (isNew) {
            modelMapper.insert(model);
        } else {
            modelMapper.updateById(model);
        }
        // 保证默认唯一
        if (model.getIsDefault() != null && model.getIsDefault() == 1) {
            clearOtherDefaults(model.getId());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long id) {
        SysAiModel model = modelMapper.selectById(id);
        if (model == null) {
            throw BizException.of("ai.noModel");
        }
        SysAiModel upd = new SysAiModel();
        upd.setId(id);
        upd.setIsDefault(1);
        upd.setEnabled(1);
        modelMapper.updateById(upd);
        clearOtherDefaults(id);
    }

    public void changeEnabled(Long id, Integer enabled) {
        SysAiModel upd = new SysAiModel();
        upd.setId(id);
        upd.setEnabled(enabled);
        modelMapper.updateById(upd);
    }

    public void remove(Long id) {
        modelMapper.deleteById(id);
    }

    /**
     * 测试模型连通性：发送一条简短消息，返回真实 token 用量。
     * 使用数据库中的真实 api_key（非脱敏值）。
     */
    public ChatCompletionResult.TestResult test(Long id) {
        SysAiModel model = modelMapper.selectById(id);
        if (model == null) {
            throw BizException.of("ai.noModel");
        }
        return chatClient.test(model);
    }

    /**
     * 测试未保存的模型配置（新增/编辑弹窗中直接测试，无需先保存）。
     * 若 apiKey 为空或脱敏串且 id 不为空，则从数据库取原 key。
     */
    public ChatCompletionResult.TestResult testDraft(SysAiModel draft) {
        resolveApiKey(draft);
        return chatClient.test(draft);
    }

    private void clearOtherDefaults(Long keepId) {
        modelMapper.update(null, new LambdaUpdateWrapper<SysAiModel>()
                .ne(SysAiModel::getId, keepId)
                .eq(SysAiModel::getIsDefault, 1)
                .set(SysAiModel::getIsDefault, 0));
    }

    /**
     * 查询供应商可用模型列表（GET /v1/models）。
     * 若 apiKey 为空或脱敏串且 id 不为空，则从数据库取原 key。
     */
    public String listRemoteModels(SysAiModel draft) {
        resolveApiKey(draft);
        return chatClient.listModels(draft.getBaseUrl(), draft.getApiKey());
    }

    /**
     * 查询供应商账户余额（Kimi/Moonshot: GET /v1/users/me/balance）。
     */
    public String queryBalance(SysAiModel draft) {
        resolveApiKey(draft);
        return chatClient.queryBalance(draft.getBaseUrl(), draft.getApiKey());
    }

    /** 弹窗测试/查询时，若 apiKey 为空或脱敏串且 id 不为空，从数据库取原 key。 */
    private void resolveApiKey(SysAiModel draft) {
        if (draft.getId() != null && (StrUtil.isBlank(draft.getApiKey()) || isMasked(draft.getApiKey()))) {
            SysAiModel existing = modelMapper.selectById(draft.getId());
            draft.setApiKey(existing == null ? "" : existing.getApiKey());
        }
    }

    private void mask(SysAiModel model) {
        model.setApiKey(model.getApiKey() == null || model.getApiKey().isBlank() ? "" : MASK);
    }

    private boolean isMasked(String key) {
        return key.chars().allMatch(c -> c == '*');
    }
}
