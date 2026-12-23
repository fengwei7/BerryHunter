package com.berry.backend.modules.game.simulation.protocol;

/**
 * 玩家运动/姿态状态。
 */
public enum PlayerState {
    IDLE("idle"),
    WALK("walk"),
    RUN("run"),
    CROUCH("crouch"),
    JUMP("jump"),
    FALL("fall"),
    LADDER("ladder"),
    DEAD("dead");

    private final String wire;

    PlayerState(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
