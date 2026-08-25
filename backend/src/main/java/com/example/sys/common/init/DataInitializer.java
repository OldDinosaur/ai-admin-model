package com.example.sys.common.init;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.sys.common.config.AppProperties;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 首启数据初始化：把种子数据中密码为占位符 {@code __INIT__} 的账号，
 * 用配置的默认明文密码做 BCrypt 加密写回。幂等——已初始化过的账号不会被再次处理。
 * <p>如此便无需在 SQL 里硬编码 BCrypt 串（不同环境可配不同默认密码）。
 */
@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    /** 与 sql/data.sql 中的占位密码保持一致。 */
    public static final String INIT_PLACEHOLDER = "__INIT__";

    private final AppProperties appProperties;
    private final SysUserMapper userMapper;

    @Override
    public void run(String... args) {
        if (!appProperties.getSecurity().isInitSeedPassword()) {
            return;
        }
        List<SysUser> pending = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getPassword, INIT_PLACEHOLDER));
        if (pending.isEmpty()) {
            return;
        }
        for (SysUser user : pending) {
            String raw = resolveDefaultPassword(user.getUsername());
            userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                    .set(SysUser::getPassword, BCrypt.hashpw(raw))
                    .eq(SysUser::getId, user.getId()));
        }
        log.info("已初始化 {} 个种子账号的密码（占位符 -> BCrypt）", pending.size());
    }

    private String resolveDefaultPassword(String username) {
        AppProperties.Security sec = appProperties.getSecurity();
        if ("admin".equalsIgnoreCase(username)) {
            return sec.getDefaultAdminPassword();
        }
        if ("user".equalsIgnoreCase(username)) {
            return sec.getDefaultUserPassword();
        }
        return StrUtil.blankToDefault(sec.getDefaultUserPassword(), "123456");
    }
}
