package com.example.sys.module.system.role.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.system.role.entity.SysRole;
import com.example.sys.module.system.role.mapper.SysRoleMapper;
import com.example.sys.module.system.role.mapper.SysRoleMenuMapper;
import com.example.sys.module.system.user.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SysRoleService {

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;

    public Page<SysRole> page(long current, long size, String keyword) {
        LambdaQueryWrapper<SysRole> qw = new LambdaQueryWrapper<SysRole>()
                .and(StrUtil.isNotBlank(keyword),
                        w -> w.like(SysRole::getName, keyword).or().like(SysRole::getCode, keyword))
                .orderByAsc(SysRole::getSort);
        return roleMapper.selectPage(new Page<>(current, size), qw);
    }

    public List<SysRole> listAll() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getSort));
    }

    public SysRole getById(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role != null) {
            role.setMenuIds(roleMenuMapper.selectMenuIdsByRoleId(id));
        }
        return role;
    }

    public List<String> roleCodesByUserId(Long userId) {
        return roleMapper.selectRolesByUserId(userId).stream().map(SysRole::getCode).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(SysRole role) {
        // 角色标识唯一
        LambdaQueryWrapper<SysRole> qw = new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getCode, role.getCode())
                .ne(role.getId() != null, SysRole::getId, role.getId());
        if (roleMapper.selectCount(qw) > 0) {
            throw BizException.of("role.code.exists");
        }
        if (role.getId() == null) {
            roleMapper.insert(role);
        } else {
            roleMapper.updateById(role);
        }
        // 重建角色-菜单
        roleMenuMapper.deleteByRoleId(role.getId());
        if (role.getMenuIds() != null) {
            for (Long menuId : role.getMenuIds()) {
                roleMenuMapper.insert(role.getId(), menuId);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        if (userRoleMapper.countByRoleId(id) > 0) {
            throw BizException.raw("该角色已分配给用户，无法删除");
        }
        roleMenuMapper.deleteByRoleId(id);
        roleMapper.deleteById(id);
    }
}
