package com.berry.backend.common.exception;

import lombok.Getter;

/**
 * 业务异常。
 * <p>
 * 支持两种构造模式：
 * <ul>
 *   <li><b>规范模式</b>：传入 {@link ErrorCode} 枚举，错误码与消息集中管理，推荐。</li>
 *   <li><b>兼容模式</b>：直接传 code + message，用于临时或极简场景。</li>
 * </ul>
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    /**
     * 通过错误码枚举构造，消息自动格式化。
     *
     * @param errorCode 错误码枚举
     * @param args      消息模板参数（用于 {@link String#format}）
     */
    public BusinessException(ErrorCode errorCode, Object... args) {
        super(args.length > 0 ? String.format(errorCode.getMessage(), args) : errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 传入错误码枚举与 cause，消息自动格式化。
     */
    public BusinessException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(args.length > 0 ? String.format(errorCode.getMessage(), args) : errorCode.getMessage(), cause);
        this.code = errorCode.getCode();
    }
    
    /**
     * 兼容模式：指定状态码、消息和 cause。
     */
    public BusinessException(int code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    /**
     * 兼容模式：直接指定状态码和消息。
     */
    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 兼容模式：指定消息和 cause，状态码默认为 500。
     */
    public BusinessException(String message, Throwable cause) {
        super(message, cause);
        this.code = 500;
    }

    /**
     * 兼容模式：直接指定消息，状态码默认为 500。
     */
    public BusinessException(String message) {
        super(message);
        this.code = 500;
    }

}
