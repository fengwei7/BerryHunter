package com.berry.backend.common.infra.audit;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

/**
 * 审计日志切面：环绕通知收集方法执行信息，通过事件异步落库。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogAspect {

    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint point, AuditLog auditLog) throws Throwable {
        long start = System.currentTimeMillis();
        AuditLogRecord record = new AuditLogRecord();
        record.setModule(auditLog.module());
        record.setOperation(auditLog.operation());
        record.setCreateTime(LocalDateTime.now());

        // 解析请求信息
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest request = attrs.getRequest();
            record.setIp(resolveClientIp(request));
            record.setUserAgent(request.getHeader("User-Agent"));
        }

        // 解析用户信息
        if (StpUtil.isLogin()) {
            record.setUserId(StpUtil.getLoginIdAsLong());
            record.setUsername((String) StpUtil.getLoginIdDefaultNull());
        }

        // 参数（限制长度，避免过大）
        record.setParams(truncate(toJson(point.getArgs()), 2000));

        Object result;
        try {
            result = point.proceed();
            record.setStatus(0);
            record.setResult(truncate(toJson(result), 1000));
        } catch (Throwable e) {
            record.setStatus(1);
            record.setErrorMsg(truncate(e.getMessage(), 500));
            throw e;
        } finally {
            record.setDurationMs(System.currentTimeMillis() - start);
            eventPublisher.publishEvent(new AuditLogEvent(this, record));
        }
        return result;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip != null ? ip : "unknown";
    }

    private String toJson(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return obj.toString();
        }
    }

    private String truncate(String str, int maxLen) {
        if (str == null || str.length() <= maxLen) {
            return str;
        }
        return str.substring(0, maxLen) + "...";
    }
}
