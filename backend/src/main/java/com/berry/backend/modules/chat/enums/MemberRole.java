package com.berry.backend.modules.chat.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

/**
 * 会话成员角色，库值：0普通成员/订阅者 / 1管理员 / 2拥有者
 * <p>
 * 声明顺序即权限高低，isAtLeast 基于此比较
 */
public enum MemberRole implements IEnum<Integer> {

    MEMBER(0),
    ADMIN(1),
    OWNER(2);

    private final int code;

    MemberRole(int code) {
        this.code = code;
    }

    @Override
    public Integer getValue() {
        return code;
    }

    /** 当前角色是否不低于 other（权限比较唯一入口） */
    public boolean isAtLeast(MemberRole other) {
        return this.compareTo(other) >= 0;
    }
}