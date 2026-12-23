package com.berry.backend.modules.game.simulation.protocol;

/**
 * 玩家输入按键位掩码常量。
 */
public final class InputKeys {

    private InputKeys() {
    }

    public static final int LEFT = 1;
    public static final int RIGHT = 1 << 1;
    public static final int UP = 1 << 2;
    public static final int DOWN = 1 << 3;
    public static final int JUMP = 1 << 4;
    public static final int CROUCH = 1 << 5;
    public static final int SPRINT = 1 << 6;
    public static final int INTERACT = 1 << 7;

    public static final int ALL_MASK = LEFT | RIGHT | UP | DOWN | JUMP | CROUCH | SPRINT | INTERACT;
}
