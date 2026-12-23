package com.berry.backend.modules.game.simulation.protocol;

import java.util.Arrays;
import java.util.Optional;

/**
 * 地图生成模式。
 */
public enum MapGenerationMode {
    STANDARD("standard"),
    ENDLESS("endless");

    private final String wire;

    MapGenerationMode(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public static Optional<MapGenerationMode> fromWire(String wire) {
        return Arrays.stream(values()).filter(v -> v.wire.equals(wire)).findFirst();
    }
}
