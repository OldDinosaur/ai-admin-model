package com.example.sys.module.i18n.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.i18n.entity.SysI18n;
import com.example.sys.module.i18n.mapper.SysI18nMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysI18nService {

    private final SysI18nMapper i18nMapper;

    /** 供前端动态加载：某语言的 key→value 扁平映射。 */
    public Map<String, String> messages(String lang) {
        List<SysI18n> list = i18nMapper.selectList(
                new LambdaQueryWrapper<SysI18n>().eq(SysI18n::getLang, lang));
        Map<String, String> map = new LinkedHashMap<>();
        for (SysI18n item : list) {
            map.put(item.getMsgKey(), item.getMsgValue());
        }
        return map;
    }

    public Page<SysI18n> page(long current, long size, String lang, String keyword) {
        LambdaQueryWrapper<SysI18n> qw = new LambdaQueryWrapper<SysI18n>()
                .eq(StrUtil.isNotBlank(lang), SysI18n::getLang, lang)
                .and(StrUtil.isNotBlank(keyword),
                        w -> w.like(SysI18n::getMsgKey, keyword).or().like(SysI18n::getMsgValue, keyword))
                .orderByAsc(SysI18n::getMsgKey);
        return i18nMapper.selectPage(new Page<>(current, size), qw);
    }

    public void save(SysI18n entity) {
        LambdaQueryWrapper<SysI18n> qw = new LambdaQueryWrapper<SysI18n>()
                .eq(SysI18n::getLang, entity.getLang())
                .eq(SysI18n::getMsgKey, entity.getMsgKey())
                .ne(entity.getId() != null, SysI18n::getId, entity.getId());
        if (i18nMapper.selectCount(qw) > 0) {
            throw BizException.raw("同语言下该文案键已存在");
        }
        if (entity.getId() == null) {
            i18nMapper.insert(entity);
        } else {
            i18nMapper.updateById(entity);
        }
    }

    public void remove(Long id) {
        i18nMapper.deleteById(id);
    }
}
