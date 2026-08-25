package com.example.sys.module.setting.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.example.sys.module.setting.entity.SysUserSetting;
import com.example.sys.module.setting.mapper.SysUserSettingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysUserSettingService {

    private final SysUserSettingMapper settingMapper;

    /** 当前用户设置（解析为对象；无记录返回空对象）。 */
    public Map<String, Object> get(Long userId) {
        SysUserSetting entity = settingMapper.selectById(userId);
        if (entity == null || StrUtil.isBlank(entity.getSettings())) {
            return Collections.emptyMap();
        }
        return JSONUtil.parseObj(entity.getSettings());
    }

    /** 保存/更新当前用户设置。 */
    public void save(Long userId, Map<String, Object> settings) {
        String json = JSONUtil.toJsonStr(settings == null ? Collections.emptyMap() : settings);
        SysUserSetting existing = settingMapper.selectById(userId);
        SysUserSetting entity = new SysUserSetting();
        entity.setUserId(userId);
        entity.setSettings(json);
        entity.setUpdateTime(LocalDateTime.now());
        if (existing == null) {
            settingMapper.insert(entity);
        } else {
            settingMapper.updateById(entity);
        }
    }
}
