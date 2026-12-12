package com.berry.backend.modules.system.exception;

import com.berry.backend.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 系统管理模块错误码枚举。
 * <p>
 * 覆盖用户、角色、权限、文件等系统管理域的业务异常。
 */
@Getter
@RequiredArgsConstructor
public enum SystemErrorCode implements ErrorCode {

    // ----- 用户相关 -----
    LOGIN_FAILED(401, "用户名或密码错误"),
    USER_NOT_FOUND(404, "用户不存在"),
    USER_DISABLED(403, "账号已被禁用"),
    CANNOT_DELETE_SELF(403, "不能删除当前登录账号"),
    OLD_PASSWORD_ERROR(400, "原密码错误"),
    USERNAME_EXISTS(409, "用户名已被占用"),
    EMAIL_EXISTS(409, "邮箱已被占用"),
    PHONE_EXISTS(409, "手机号已被占用"),
    USER_CODE_EXISTS(409, "用户编码已被占用"),

    // ----- 角色相关 -----
    ROLE_NOT_FOUND(404, "角色不存在"),
    ROLE_CODE_EXISTS(409, "角色编码已被占用"),
    BUILTIN_ROLE_PROTECTED(403, "内置角色禁止删除"),
    ROLE_LIST_EMPTY(400, "角色编码列表不能为空"),

    // ----- 权限相关 -----
    PERMISSION_NOT_FOUND(404, "权限不存在"),
    PERMISSION_CODE_EXISTS(409, "权限编码已被占用"),
    PERMISSION_PARENT_SELF(400, "父权限不能是自身"),
    PERMISSION_PARENT_NOT_FOUND(404, "父权限不存在: %s"),
    PERMISSION_CODE_NOT_FOUND(404, "权限不存在: %s"),

    // ----- 文件相关 -----
    FILE_EMPTY(400, "文件为空"),
    FILE_TOO_LARGE(400, "文件大小超过限制: %s"),
    FILE_TYPE_NOT_SUPPORTED(400, "不支持的文件类型: %s"),
    FILE_NOT_FOUND(404, "文件不存在"),
    FILE_READ_FAILED(500, "文件读取失败"),
    FILE_ACCESS_DENIED(403, "无权访问该文件"),
    FILE_STORAGE_FAILED(500, "文件存储失败");

    private final int code;
    private final String message;
}
