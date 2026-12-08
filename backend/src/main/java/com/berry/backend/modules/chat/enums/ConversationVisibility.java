package com.berry.backend.modules.chat.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

/**
 * 会话可见性，库值：0公开 / 1私密（私密频道/邀请链接为预留能力）
 */
public enum ConversationVisibility implements IEnum<Integer> {

    PUBLIC(0),
    PRIVATE(1);

    private final int code;

    ConversationVisibility(int code) {
        this.code = code;
    }

    @Override
    public Integer getValue() {
        return code;
    }
}