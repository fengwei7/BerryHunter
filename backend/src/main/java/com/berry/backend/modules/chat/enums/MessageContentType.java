package com.berry.backend.modules.chat.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

/**
 * 消息内容类型，库值：1文本 / 2图片 / 3系统提示（tip 占用 seq）
 */
public enum MessageContentType implements IEnum<Integer> {

    TEXT(1),
    IMAGE(2),
    TIP(3);

    private final int code;

    MessageContentType(int code) {
        this.code = code;
    }

    @Override
    public Integer getValue() {
        return code;
    }

    /** 按库值/入参解析，未知返回 null（由调用方报 400） */
    public static MessageContentType of(Integer code) {
        if (code == null) {
            return null;
        }
        for (MessageContentType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        return null;
    }
}