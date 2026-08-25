package com.example.sys.module.auth.service;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.example.sys.common.config.AppProperties;
import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.exception.BizException;
import com.example.sys.common.util.IpUtils;
import com.example.sys.module.auth.dto.CaptchaResp;
import com.example.sys.module.auth.dto.LoginReq;
import com.example.sys.module.auth.dto.LoginResp;
import com.example.sys.module.auth.dto.UserInfoResp;
import com.example.sys.module.monitor.entity.SysLoginLog;
import com.example.sys.module.monitor.mapper.SysLoginLogMapper;
import com.example.sys.module.system.menu.entity.SysMenu;
import com.example.sys.module.system.menu.service.SysMenuService;
import com.example.sys.module.system.role.service.SysRoleService;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.service.SysUserService;
import com.example.sys.security.LoginUser;
import com.example.sys.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String CAPTCHA_PREFIX = "captcha:";
    private static final String LOGIN_FAIL_PREFIX = "login:fail:";
    private static final int MAX_FAIL_COUNT = 5;
    private static final int LOCK_MINUTES = 15;

    private final AppProperties appProperties;
    private final TokenService tokenService;
    private final SysUserService userService;
    private final SysRoleService roleService;
    private final SysMenuService menuService;
    private final SysLoginLogMapper loginLogMapper;
    private final StringRedisTemplate stringRedisTemplate;

    /** 生成图形验证码。 */
    public CaptchaResp captcha() {
        if (!appProperties.getSecurity().isCaptchaEnabled()) {
            return new CaptchaResp(null, null, false);
        }
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 40, 4, 20);
        String key = IdUtil.fastSimpleUUID();
        stringRedisTemplate.opsForValue().set(CAPTCHA_PREFIX + key, captcha.getCode(), 5, TimeUnit.MINUTES);
        return new CaptchaResp(key, captcha.getImageBase64Data(), true);
    }

    public LoginResp login(LoginReq req, HttpServletRequest request) {
        String ip = IpUtils.getIpAddr(request);
        UserAgent ua = UserAgentUtil.parse(request.getHeader("User-Agent"));
        // ── 登录防爆破：按用户名锁定 ──
        String failKey = LOGIN_FAIL_PREFIX + req.username();
        String lockedMsg = checkLoginLock(failKey);
        if (lockedMsg != null) {
            saveLoginLog(req.username(), ip, ua, 0, lockedMsg);
            throw BizException.raw(lockedMsg);
        }
        try {
            validateCaptcha(req);
            SysUser user = userService.getByUsername(req.username());
            if (user == null || !BCrypt.checkpw(req.password(), user.getPassword())) {
                throw BizException.of("auth.login.badCredentials");
            }
            if (user.getStatus() != null && user.getStatus() == 0) {
                throw BizException.of("auth.login.disabled");
            }

            List<String> roleCodes = roleService.roleCodesByUserId(user.getId());
            boolean admin = roleCodes.contains("admin");
            Set<String> perms = admin ? Set.of("*:*:*") : menuService.permsByUserId(user.getId());

            LoginUser loginUser = new LoginUser();
            loginUser.setUserId(user.getId());
            loginUser.setUsername(user.getUsername());
            loginUser.setNickname(user.getNickname());
            loginUser.setRoles(new HashSet<>(roleCodes));
            loginUser.setPermissions(new HashSet<>(perms));
            loginUser.setIp(ip);
            loginUser.setBrowser(ua == null ? "" : String.valueOf(ua.getBrowser()));
            loginUser.setOs(ua == null ? "" : String.valueOf(ua.getOs()));
            // 加载 Token 配额信息（0 = 不限制）
            loginUser.setTokenQuota(user.getTokenQuota() != null ? user.getTokenQuota() : 0L);
            loginUser.setTokenUsed(user.getTokenUsed() != null ? user.getTokenUsed() : 0L);

            String token = tokenService.createToken(loginUser);
            // 登录成功：清除失败计数
            stringRedisTemplate.delete(failKey);
            saveLoginLog(user.getUsername(), ip, ua, 1, "登录成功");
            return new LoginResp(token);
        } catch (BizException e) {
            // 凭证错误时累加失败计数
            if ("auth.login.badCredentials".equals(e.getCode())) {
                recordLoginFailure(failKey);
            }
            saveLoginLog(req.username(), ip, ua, 0, e.getMessage());
            throw e;
        }
    }

    public UserInfoResp getInfo() {
        LoginUser loginUser = SecurityContextHolder.getRequired();
        SysUser user = userService.getById(loginUser.getUserId());
        return new UserInfoResp(
                user,
                new ArrayList<>(loginUser.getRoles()),
                new ArrayList<>(loginUser.getPermissions()));
    }

    public List<SysMenu> getRouters() {
        LoginUser loginUser = SecurityContextHolder.getRequired();
        return menuService.routeTree(loginUser.getUserId(), loginUser.isAdmin());
    }

    public void logout(HttpServletRequest request) {
        tokenService.logout(tokenService.extractToken(request));
    }

    private void validateCaptcha(LoginReq req) {
        if (!appProperties.getSecurity().isCaptchaEnabled()) {
            return;
        }
        if (StrUtil.isBlank(req.captchaKey()) || StrUtil.isBlank(req.captchaCode())) {
            throw BizException.of("auth.login.captchaError");
        }
        String redisKey = CAPTCHA_PREFIX + req.captchaKey();
        String code = stringRedisTemplate.opsForValue().get(redisKey);
        stringRedisTemplate.delete(redisKey);
        if (code == null || !code.equalsIgnoreCase(req.captchaCode())) {
            throw BizException.of("auth.login.captchaError");
        }
    }

    /** 检查账号是否已被锁定，返回锁定提示消息（null 表示未锁定）。 */
    private String checkLoginLock(String failKey) {
        String countStr = stringRedisTemplate.opsForValue().get(failKey);
        if (countStr != null && Integer.parseInt(countStr) >= MAX_FAIL_COUNT) {
            long ttl = stringRedisTemplate.getExpire(failKey, TimeUnit.MINUTES);
            long mins = ttl > 0 ? ttl : 1;
            return "账号已被锁定，请 " + mins + " 分钟后重试";
        }
        return null;
    }

    /** 记录一次登录失败，达到阈值时设置锁定 TTL。 */
    private void recordLoginFailure(String failKey) {
        Long count = stringRedisTemplate.opsForValue().increment(failKey);
        if (count != null && count == 1L) {
            stringRedisTemplate.expire(failKey, LOCK_MINUTES, TimeUnit.MINUTES);
        }
    }

    private void saveLoginLog(String username, String ip, UserAgent ua, int status, String msg) {
        try {
            SysLoginLog logEntry = new SysLoginLog();
            logEntry.setUsername(username);
            logEntry.setIp(ip);
            logEntry.setBrowser(ua == null ? "" : String.valueOf(ua.getBrowser()));
            logEntry.setOs(ua == null ? "" : String.valueOf(ua.getOs()));
            logEntry.setStatus(status);
            logEntry.setMsg(msg);
            logEntry.setLoginTime(LocalDateTime.now());
            loginLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("记录登录日志失败: {}", e.getMessage());
        }
    }
}
