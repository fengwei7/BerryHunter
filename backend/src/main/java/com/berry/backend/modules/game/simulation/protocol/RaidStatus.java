package com.berry.backend.modules.game.simulation.protocol;

import java.util.Arrays;
import java.util.Optional;

/**
 * 战局结束状态。
 */
public enum RaidStatus {
    EXTRACTED("extracted"),
    DIED("died"),
    MISSING("missing"),
    ABORTED("aborted");

    private final String wire;

    RaidStatus(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public static Optional<RaidStatus> fromWire(String wire) {
        return Arrays.stream(values()).filter(v -> v.wire.equals(wire)).findFirst();
    }
}
