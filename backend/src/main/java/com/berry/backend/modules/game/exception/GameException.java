package com.berry.backend.modules.game.exception;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.exception.ErrorCode;

/**
 * 游戏模块根异常。
 * <p>
 * 所有 game 模块业务异常的基类，便于按模块维度捕获（如 {@code catch (GameException e)}）。
 */
public class GameException extends BusinessException {

    public GameException(ErrorCode errorCode, Object... args) {
        super(errorCode, args);
    }

    public GameException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(errorCode, cause, args);
    }
}
