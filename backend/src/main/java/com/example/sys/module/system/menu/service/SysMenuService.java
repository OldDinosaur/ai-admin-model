package com.example.sys.module.system.menu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.system.menu.entity.SysMenu;
import com.example.sys.module.system.menu.mapper.SysMenuMapper;
import com.example.sys.module.system.role.mapper.SysRoleMenuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysMenuService {

    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    /** 全部菜单（含按钮），按 sort 排序。 */
    public List<SysMenu> listAll() {
        return menuMapper.selectList(new LambdaQueryWrapper<SysMenu>().orderByAsc(SysMenu::getSort));
    }

    /** 管理端菜单树（含 M/C/F）。 */
    public List<SysMenu> treeAll() {
        return buildTree(listAll(), 0L);
    }

    /** 某用户权限标识集合。 */
    public Set<String> permsByUserId(Long userId) {
        return menuMapper.selectPermsByUserId(userId).stream()
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.toSet());
    }

    /** 全部权限标识（超级管理员用）。 */
    public Set<String> allPerms() {
        return listAll().stream()
                .map(SysMenu::getPerms)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.toSet());
    }

    /** 动态路由菜单树：admin 返回全部 M/C，其余按角色。 */
    public List<SysMenu> routeTree(Long userId, boolean admin) {
        List<SysMenu> menus;
        if (admin) {
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .in(SysMenu::getType, "M", "C")
                    .eq(SysMenu::getVisible, 1)
                    .orderByAsc(SysMenu::getSort));
        } else {
            menus = menuMapper.selectMenusByUserId(userId);
        }
        return buildTree(menus, 0L);
    }

    public SysMenu getById(Long id) {
        return menuMapper.selectById(id);
    }

    public void save(SysMenu menu) {
        if (menu.getParentId() == null) {
            menu.setParentId(0L);
        }
        if (menu.getId() == null) {
            menuMapper.insert(menu);
        } else {
            menuMapper.updateById(menu);
        }
    }

    public void remove(Long id) {
        long children = menuMapper.selectCount(
                new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getParentId, id));
        if (children > 0) {
            throw BizException.raw("存在子菜单，无法删除");
        }
        roleMenuMapper.deleteByMenuId(id);
        menuMapper.deleteById(id);
    }

    /** 由扁平列表构建树。 */
    private List<SysMenu> buildTree(List<SysMenu> menus, Long parentId) {
        List<SysMenu> tree = new ArrayList<>();
        for (SysMenu m : menus) {
            if (Objects.equals(m.getParentId(), parentId)) {
                m.setChildren(buildTree(menus, m.getId()));
                tree.add(m);
            }
        }
        return tree;
    }
}
