package com.berry.backend.modules.game.simulation.combat;

/**
 * 战斗计算常量（非业务数值统一收敛于此）。
 */
public final class CombatConstants {

    private CombatConstants() {
    }

    public static final double HIT_SAMPLE_STEP = 4.0;
    public static final double LINE_OF_SIGHT_STEP = 8.0;
    public static final double TILE_PENETRATION_DAMAGE_MULTIPLIER = 0.85;
    public static final double ENTITY_PENETRATION_DAMAGE_MULTIPLIER = 0.75;
    public static final double EXPLOSION_KNOCKBACK_FACTOR = 1.0;
    public static final double EXPLOSION_LIMB_SAMPLE_OFFSET = 0.25;
    public static final int MIN_TICKS = 1;
}
