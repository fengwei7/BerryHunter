package com.berry.backend.modules.game.simulation.protocol;

import java.util.Arrays;
import java.util.Optional;

/**
 * 交互动作枚举。
 */
public enum InteractAction {
    OPEN("open"),
    CLOSE("close"),
    SEARCH("search"),
    PICKUP("pickup"),
    DROP("drop"),
    UNLOCK("unlock"),
    USE("use");

    private final String wire;

    InteractAction(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public static Optional<InteractAction> fromWire(String wire) {
        return Arrays.stream(values()).filter(v -> v.wire.equals(wire)).findFirst();
    }
}
