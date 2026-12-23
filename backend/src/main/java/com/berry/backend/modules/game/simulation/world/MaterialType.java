package com.berry.backend.modules.game.simulation.world;

/**
 * 地形材质与子弹穿透消耗。
 */
public enum MaterialType {
    CONCRETE("concrete", 100.0),
    METAL("metal", 200.0),
    WOOD("wood", 8.0),
    GLASS("glass", 4.0);

    private final String wire;
    private final double penetrationCost;

    MaterialType(String wire, double penetrationCost) {
        this.wire = wire;
        this.penetrationCost = penetrationCost;
    }

    public String wire() {
        return wire;
    }

    public double penetrationCost() {
        return penetrationCost;
    }
}
