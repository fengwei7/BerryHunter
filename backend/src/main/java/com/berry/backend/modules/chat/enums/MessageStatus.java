package com.berry.backend.modules.chat.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

/**
 * 消息状态，库值：0正常 / 1已撤回
 */
public enum MessageStatus implements IEnum<Integer> {

    NORMAL(0),
    RECALLED(1);

    private final int code;

    MessageStatus(int code) {
        this.code = code;
    }

    @Override
    public Integer getValue() {
        return code;
    }
}