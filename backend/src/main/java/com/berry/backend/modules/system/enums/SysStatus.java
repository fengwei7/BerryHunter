package com.berry.backend.modules.system.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

/**
 * 通用启用/禁用状态（用户/角色/权限），库值：1启用 / 0禁用
 */
public enum SysStatus implements IEnum<Integer> {

    ENABLED(1),
    DISABLED(0);

    private final int code;

    SysStatus(int code) {
        this.code = code;
    }

    @Override
    public Integer getValue() {
        return code;
    }

    /** 按库值/入参解析，未知返回 null（由调用方按业务语义处理） */
    public static SysStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        for (SysStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return null;
    }
}