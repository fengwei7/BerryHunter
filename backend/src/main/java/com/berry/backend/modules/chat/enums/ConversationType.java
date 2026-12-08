package com.berry.backend.modules.chat.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

/**
 * 会话类型，库值：1单聊 / 2群聊 / 3频道
 */
public enum ConversationType implements IEnum<Integer> {

    SINGLE(1),
    GROUP(2),
    /** 频道：仅管理员可发布，订阅者只读 */
    CHANNEL(3);

    private final int code;

    ConversationType(int code) {
        this.code = code;
    }

    @Override
    public Integer getValue() {
        return code;
    }

    /** 按库值/入参解析，未知返回 null（由调用方按业务语义报错） */
    public static ConversationType of(Integer code) {
        if (code == null) {
            return null;
        }
        for (ConversationType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        return null;
    }
}