package com.berry.backend.modules.game.simulation.stat;

/**
 * 属性 Key 枚举（wire value 稳定，供配置/词条/客户端展示）。
 */
public enum StatKey {
    MAX_HEALTH("max_health"),
    WALK_SPEED("walk_speed"),
    SPRINT_SPEED("sprint_speed"),
    CROUCH_SPEED("crouch_speed"),
    JUMP_SPEED("jump_speed"),
    MOVE_SPEED_MULTIPLIER("move_speed_multiplier"),
    DAMAGE_MULTIPLIER("damage_multiplier"),
    LOOT_SPEED("loot_speed"),
    CARRY_WEIGHT("carry_weight");

    private final String wire;

    StatKey(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
