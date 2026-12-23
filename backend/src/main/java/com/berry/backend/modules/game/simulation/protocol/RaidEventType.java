package com.berry.backend.modules.game.simulation.protocol;

/**
 * 可靠事件类型（raid.event）。
 */
public enum RaidEventType {
    PROJECTILE_FIRED("projectile_fired"),
    RELOAD("reload"),
    HIT("hit"),
    DAMAGE("damage"),
    ENTITY_DIED("entity_died"),
    THROWABLE_THROWN("throwable_thrown"),
    EXPLOSION("explosion");

    private final String wire;

    RaidEventType(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
