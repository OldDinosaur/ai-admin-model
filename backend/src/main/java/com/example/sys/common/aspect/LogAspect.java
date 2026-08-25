package com.example.sys.common.aspect;

import cn.hutool.json.JSON;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.sys.common.annotation.Log;
import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.util.IpUtils;
import com.example.sys.common.util.ServletUtils;
import com.example.sys.module.monitor.entity.SysOperLog;
import com.example.sys.module.monitor.mapper.SysOperLogMapper;
import com.example.sys.security.LoginUser;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 操作日志切面：记录被 @Log 标注的写操作。异常不影响主流程。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class LogAspect {

    private final SysOperLogMapper operLogMapper;

    /** 疑似敏感字段名（大小写不敏感、子串匹配）：其值在写入操作日志前统一掩码，避免明文入库。 */
    private static final Pattern SENSITIVE_KEY = Pattern.compile("(?i)(password|passwd|pwd|secret)");

    @Around("@annotation(logAnno)")
    public Object around(ProceedingJoinPoint pjp, Log logAnno) throws Throwable {
        SysOperLog entry = new SysOperLog();
        entry.setTitle(logAnno.value());
        entry.setOperTime(LocalDateTime.now());

        HttpServletRequest req = ServletUtils.getRequest();
        if (req != null) {
            entry.setRequestMethod(req.getMethod());
            entry.setOperUrl(truncate(req.getRequestURI(), 255));
            entry.setOperIp(IpUtils.getIpAddr(req));
        }
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        entry.setMethod(sig.getDeclaringTypeName() + "." + sig.getName() + "()");

        LoginUser user = SecurityContextHolder.get();
        entry.setOperName(user != null ? user.getUsername() : "");
        entry.setOperParam(truncate(safeJson(filterArgs(pjp.getArgs())), 2000));

        try {
            Object result = pjp.proceed();
            entry.setStatus(1);
            entry.setJsonResult(truncate(safeJson(result), 2000));
            return result;
        } catch (Throwable ex) {
            entry.setStatus(0);
            entry.setErrorMsg(truncate(ex.getMessage(), 1900));
            throw ex;
        } finally {
            try {
                operLogMapper.insert(entry);
            } catch (Exception e) {
                log.warn("记录操作日志失败: {}", e.getMessage());
            }
        }
    }

    /** 过滤掉无法/不宜序列化的参数。 */
    private Object[] filterArgs(Object[] args) {
        if (args == null) {
            return new Object[0];
        }
        return Arrays.stream(args)
                .filter(a -> !(a instanceof ServletRequest)
                        && !(a instanceof ServletResponse)
                        && !(a instanceof MultipartFile))
                .toArray();
    }

    private String safeJson(Object obj) {
        if (obj == null) {
            return "";
        }
        try {
            JSON json = JSONUtil.parse(obj);
            maskSensitive(json);
            return json.toString();
        } catch (Exception e) {
            // 解析/脱敏失败时退回普通序列化，尽量不影响日志记录
            try {
                return JSONUtil.toJsonStr(obj);
            } catch (Exception ignore) {
                return "";
            }
        }
    }

    /** 递归遍历 JSON，将键名疑似敏感（密码/密钥等）的字段值替换为掩码，避免明文入库。 */
    private void maskSensitive(Object node) {
        if (node instanceof JSONObject obj) {
            for (String key : obj.keySet().toArray(new String[0])) {
                if (SENSITIVE_KEY.matcher(key).find()) {
                    obj.set(key, "****");
                } else {
                    maskSensitive(obj.get(key));
                }
            }
        } else if (node instanceof JSONArray arr) {
            for (Object item : arr) {
                maskSensitive(item);
            }
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
