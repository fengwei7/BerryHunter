package com.berry.backend.common.infra.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口限流注解：基于滑动窗口计数器，默认本地内存存储。
 * <p>
 * 使用示例：
 * <pre>
 *   &#64;PostMapping("/login")
 *   &#64;RateLimit(key = "ip", maxRequests = 5, windowSeconds = 300)
 *   public Result&lt;String&gt; login(...) { ... }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /**
     * 限流维度：支持 SpEL 表达式，常用值：
     * <ul>
     *   <li>{@code "ip"} — 按客户端 IP 限流（默认）</li>
     *   <li>{@code "user"} — 按登录用户限流</li>
     *   <li>{@code "ip:user"} — IP + 用户联合限流</li>
     *   <li>{@code "global"} — 全局统一限流</li>
     * </ul>
     */
    String key() default "ip";

    /** 时间窗口内允许的最大请求数 */
    int maxRequests();

    /** 时间窗口长度（秒） */
    int windowSeconds();

    /** 触发限流时的提示消息 */
    String message() default "请求过于频繁，请稍后再试";
}
