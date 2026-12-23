package com.berry.backend.modules.game.enums;

import com.baomidou.mybatisplus.annotation.IEnum;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;

/**
 * 战局日志状态（与 t_game_raid_log.status 映射：0撤离/1死亡/2迷失/3中止）。
 */
public enum RaidLogStatus implements IEnum<Integer> {
    EXTRACTED(0),
    DIED(1),
    MISSING(2),
    ABORTED(3);

    private final Integer value;

    RaidLogStatus(Integer value) {
        this.value = value;
    }

    @Override
    public Integer getValue() {
        return value;
    }

    public static RaidLogStatus fromRaidStatus(RaidStatus status) {
        if (status == null) {
            return ABORTED;
        }
        return switch (status) {
            case EXTRACTED -> EXTRACTED;
            case DIED -> DIED;
            case MISSING -> MISSING;
            case ABORTED -> ABORTED;
        };
    }
}
