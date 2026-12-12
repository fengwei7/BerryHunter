package com.berry.backend.common.exception;

/**
 * 错误码契约接口。
 * <p>
 * 借鉴 biz-rule-mng 的 CommonResultCode 设计，将散落在各处的魔法数字/字符串
 * 收敛到枚举中，实现错误码的统一管理和可维护性。
 */
public interface ErrorCode {

    /**
     * HTTP 语义状态码（200/400/401/403/404/409/500 等）。
     * 前端据此做全局处理（如 401 跳转登录、403 提示无权限）。
     */
    int getCode();

    /**
     * 错误消息模板，支持 {@link String#format} 占位符（如 %s、%d）。
     */
    String getMessage();
}
