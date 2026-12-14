package com.berry.backend.common.infra.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 审计日志注解：标记需要记录操作日志的方法。
 * <p>
 * 使用示例：
 * <pre>
 *   &#64;PostMapping("/user/{code}/roles")
 *   &#64;AuditLog(module = "用户管理", operation = "分配角色", bizKey = "#code")
 *   public Result&lt;Void&gt; assignRoles(@PathVariable String code, ...) { ... }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {

    /** 功能模块 */
    String module();

    /** 操作类型 */
    String operation();

    /** 业务主键（SpEL 表达式，如 #code、#dto.username） */
    String bizKey() default "";
}
