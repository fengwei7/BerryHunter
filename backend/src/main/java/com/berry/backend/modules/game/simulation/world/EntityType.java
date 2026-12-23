package com.berry.backend.modules.game.simulation.world;

/**
 * 模拟实体类型。
 */
public enum EntityType {
    PLAYER("player"),
    AI("ai"),
    PROJECTILE("projectile"),
    THROWABLE("throwable"),
    CONTAINER("container"),
    DOOR("door"),
    DESTRUCTIBLE("destructible"),
    EXTRACT_POINT("extract_point"),
    TRIGGER("trigger"),
    ITEM_DROP("item_drop");

    private final String wire;

    EntityType(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
