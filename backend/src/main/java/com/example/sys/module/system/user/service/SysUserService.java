package com.example.sys.module.system.user.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.mapper.SysUserMapper;
import com.example.sys.module.system.user.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SysUserService {

    private static final Long BUILTIN_ADMIN_ID = 1L;

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;

    public SysUser getByUsername(String username) {
        return userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
    }

    public Page<SysUser> page(long current, long size, String keyword, Integer status) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<SysUser>()
                .and(StrUtil.isNotBlank(keyword),
                        w -> w.like(SysUser::getUsername, keyword).or().like(SysUser::getNickname, keyword))
                .eq(status != null, SysUser::getStatus, status)
                .orderByDesc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(current, size), qw);
        // 批量填充 roleIds（@TableField(exist=false)，selectPage 不会自动关联）
        for (SysUser u : page.getRecords()) {
            u.setRoleIds(userRoleMapper.selectRoleIdsByUserId(u.getId()));
        }
        return page;
    }

    public SysUser getById(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user != null) {
            user.setRoleIds(userRoleMapper.selectRoleIdsByUserId(id));
        }
        return user;
    }

    @Transactional(rollbackFor = Exception.class)
    public void create(SysUser user, String rawPassword) {
        if (getByUsername(user.getUsername()) != null) {
            throw BizException.of("user.username.exists");
        }
        if (StrUtil.isBlank(rawPassword)) {
            rawPassword = "123456";
        }
        user.setId(null);
        user.setPassword(BCrypt.hashpw(rawPassword));
        if (user.getStatus() == null) {
            user.setStatus(1);
        }
        userMapper.insert(user);
        saveUserRoles(user.getId(), user.getRoleIds());
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(SysUser user) {
        SysUser exist = userMapper.selectById(user.getId());
        if (exist == null) {
            throw BizException.of("user.notExist");
        }
        // 用户名与密码不在此处更新
        user.setUsername(null);
        user.setPassword(null);
        userMapper.updateById(user);
        userRoleMapper.deleteByUserId(user.getId());
        saveUserRoles(user.getId(), user.getRoleIds());
    }

    public void resetPassword(Long userId, String rawPassword) {
        SysUser update = new SysUser();
        update.setId(userId);
        update.setPassword(BCrypt.hashpw(rawPassword));
        userMapper.updateById(update);
    }

    public void changeStatus(Long userId, Integer status) {
        SysUser update = new SysUser();
        update.setId(userId);
        update.setStatus(status);
        userMapper.updateById(update);
    }

    /** 扣减用户 Token 用量（原子操作，配额为 0 表示不限）。返回扣减后的已用量，-1 表示用户不存在。 */
    public long deductTokens(Long userId, long tokens) {
        if (tokens <= 0) {
            return 0;
        }
        int updated = userMapper.deductTokensAtomic(userId, tokens);
        if (updated == 0) {
            return -1;
        }
        Long used = userMapper.selectTokenUsed(userId);
        return used != null ? used : -1;
    }

    /** 获取用户当前 Token 配额信息。 */
    public long[] getTokenUsage(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return new long[]{0, 0};
        }
        long quota = user.getTokenQuota() != null ? user.getTokenQuota() : 0L;
        long used = user.getTokenUsed() != null ? user.getTokenUsed() : 0L;
        return new long[]{quota, used};
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        if (BUILTIN_ADMIN_ID.equals(id)) {
            throw BizException.raw("内置管理员不可删除");
        }
        userRoleMapper.deleteByUserId(id);
        userMapper.deleteById(id);
    }

    /** 个人中心：更新自己的资料（不含用户名/密码/角色/状态）。 */
    public void updateProfile(SysUser user) {
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setNickname(user.getNickname());
        update.setEmail(user.getEmail());
        update.setPhone(user.getPhone());
        update.setGender(user.getGender());
        userMapper.updateById(update);
    }

    /** 个人中心：更新头像。 */
    public void updateAvatar(Long userId, String avatarPath) {
        SysUser update = new SysUser();
        update.setId(userId);
        update.setAvatar(avatarPath);
        userMapper.updateById(update);
    }

    /** 个人中心：修改密码，需验证旧密码。 */
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.of("user.notExist");
        }
        if (!BCrypt.checkpw(oldPassword, user.getPassword())) {
            throw BizException.raw("旧密码不正确");
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setPassword(BCrypt.hashpw(newPassword));
        userMapper.updateById(update);
    }

    private void saveUserRoles(Long userId, List<Long> roleIds) {
        if (roleIds != null) {
            for (Long roleId : roleIds) {
                userRoleMapper.insert(userId, roleId);
            }
        }
    }
}
