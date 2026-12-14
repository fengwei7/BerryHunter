package com.berry.backend.common.infra.debounce;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口防抖注解：防止用户在短时间内重复提交或重复点击。
 * <p>
 * 与限流的区别：
 * <ul>
 *   <li>限流 —— 窗口期内允许 N 次请求（计数器）</li>
 *   <li>防抖 —— 窗口期内只允许 1 次请求，重复请求直接拒绝</li>
 * </ul>
 * <p>
 * 使用示例：
 * <pre>
 *   &#64;PostMapping("/submit")
 *   &#64;Debounce(key = "user", intervalSeconds = 5, message = "请勿重复提交")
 *   public Result&lt;Void&gt; submit(...) { ... }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Debounce {

    /**
     * 防抖维度：支持 ip / user / ip:user / global 及自定义前缀，用法同 @RateLimit。
     * <p>
     * 实际存储的 key = 方法签名 + ":" + 解析后的维度值，确保不同接口之间互不干扰。
     */
    String key() default "user";

    /** 防抖时间窗口（秒），在此期间同一 key 的重复请求会被拒绝 */
    int intervalSeconds() default 5;

    /** 触发防抖时的提示消息 */
    String message() default "操作过于频繁，请稍后再试";
}
