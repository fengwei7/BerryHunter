package com.berry.backend.modules.game.simulation.engine;

/**
 * 房间生命周期状态。
 */
public enum RoomState {
    WAITING("waiting"),
    RUNNING("running"),
    ENDED("ended");

    private final String wire;

    RoomState(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public boolean isTerminal() {
        return this == ENDED;
    }
}
