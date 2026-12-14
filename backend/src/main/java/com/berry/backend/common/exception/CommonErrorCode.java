package com.berry.backend.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 通用错误码枚举。
 * <p>
 * 适用于所有模块的公共错误场景，如参数校验、认证授权、系统异常等。
 * 按 HTTP 语义码分组，便于前端统一拦截处理。
 */
@Getter
@RequiredArgsConstructor
public enum CommonErrorCode implements ErrorCode {

    // ==================== 2xx 成功 ====================
    SUCCESS(200, "success"),

    // ==================== 4xx 客户端错误 ====================
    PARAM_VALIDATION_FAILED(400, "参数校验失败: %s"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    DATA_NOT_FOUND(404, "%s不存在"),
    CONFLICT(409, "数据冲突"),
    DATA_ALREADY_EXISTS(409, "%s已被占用"),

    // ==================== 5xx 服务端错误 ====================
    INTERNAL_ERROR(500, "服务器内部错误"),

    // ----- 导出相关 -----
    EXPORT_FAILED(500, "数据导出失败"),
    EXPORT_SOURCE_NOT_FOUND(404, "导出数据源不存在: %s");

    private final int code;
    private final String message;
}
