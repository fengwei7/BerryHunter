package com.berry.backend.modules.game.simulation.physics;

/**
 * 2D 横版移动物理常量（后续由配置表覆盖，MVP 阶段使用安全默认值）。
 */
public final class PhysicsConstants {

    private PhysicsConstants() {
    }

    public static final int TILE_SIZE = 32;
    public static final double PLAYER_WIDTH = 24.0;
    public static final double PLAYER_HEIGHT = 48.0;
    public static final double WALK_SPEED = 180.0;
    public static final double SPRINT_SPEED = 300.0;
    public static final double CROUCH_SPEED = 90.0;
    public static final double JUMP_SPEED = 430.0;
    public static final double GRAVITY = 1100.0;
    public static final double LADDER_SPEED = 130.0;
    public static final double MAX_FALL_SPEED = 900.0;
    public static final double GROUND_ACCELERATION = 2200.0;
    public static final double AIR_ACCELERATION = 1200.0;
    public static final double GROUND_FRICTION = 2600.0;
    public static final double AIR_FRICTION = 400.0;
    public static final double EPSILON = 1e-6;
}
