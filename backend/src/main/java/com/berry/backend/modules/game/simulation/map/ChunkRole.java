package com.berry.backend.modules.game.simulation.map;

/**
 * 地图区块角色类型。
 */
public enum ChunkRole {
    START("start"),
    COMBAT("combat"),
    HIGH_VALUE("high_value"),
    CONNECTOR("connector"),
    EVENT("event"),
    END("end"),
    HIDDEN("hidden");

    private final String wire;

    ChunkRole(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
