package com.berry.backend.modules.game.simulation.combat;

/**
 * 角色命中部位。
 */
public enum Limb {
    HEAD("head"),
    TORSO("torso"),
    STOMACH("stomach"),
    ARM("arm"),
    LEG("leg");

    private final String wire;

    Limb(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
