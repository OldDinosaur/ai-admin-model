package com.example.sys.module.system.menu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.sys.module.system.menu.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /** 某用户可用的权限标识（去空、去重）。 */
    @Select("""
            SELECT DISTINCT m.perms FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            JOIN sys_user_role ur ON ur.role_id = rm.role_id
            WHERE ur.user_id = #{userId} AND m.perms <> ''
            """)
    List<String> selectPermsByUserId(Long userId);

    /** 某用户可见的目录/菜单（M/C），用于构建动态路由。 */
    @Select("""
            SELECT DISTINCT m.* FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            JOIN sys_user_role ur ON ur.role_id = rm.role_id
            WHERE ur.user_id = #{userId} AND m.type IN ('M','C') AND m.visible = 1
            ORDER BY m.sort ASC
            """)
    List<SysMenu> selectMenusByUserId(Long userId);
}
