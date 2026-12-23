package com.berry.backend.common.infra.ratelimit;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.lang.reflect.Method;

/**
 * 限流拦截器：在 Controller 方法执行前检查 @RateLimit 注解。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimitStore rateLimitStore;

    @Value("${security.rate-limit.enabled:true}")
    private boolean enabled;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!enabled || !(handler instanceof HandlerMethod)) {
            return true;
        }
        Method method = ((HandlerMethod) handler).getMethod();
        RateLimit annotation = method.getAnnotation(RateLimit.class);
        if (annotation == null) {
            return true;
        }

        String key = resolveKey(annotation.key(), request);
        boolean acquired = rateLimitStore.tryAcquire(key, annotation.maxRequests(), annotation.windowSeconds());
        if (!acquired) {
            log.warn("Rate limit triggered: method={}, key={}, limit={}/{}",
                    method.getName(), key, annotation.maxRequests(), annotation.windowSeconds());
            throw new BusinessException(429, annotation.message());
        }
        return true;
    }

    private String resolveKey(String keyExpr, HttpServletRequest request) {
        StringBuilder sb = new StringBuilder();
        String[] parts = keyExpr.split(":");
        for (String part : parts) {
            if (sb.length() > 0) {
                sb.append(":");
            }
            switch (part.trim()) {
                case "ip":
                    sb.append(resolveClientIp(request));
                    break;
                case "user":
                    sb.append(StpUtil.isLogin() ? String.valueOf(StpUtil.getLoginIdAsLong()) : "anonymous");
                    break;
                case "global":
                    sb.append("global");
                    break;
                default:
                    sb.append(part);
                    break;
            }
        }
        return sb.toString();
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
}
