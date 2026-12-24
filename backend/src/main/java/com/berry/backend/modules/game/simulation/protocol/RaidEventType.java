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
    EXPLOSION("explosion"),
    CONTAINER_SEARCHED("container_searched"),
    ITEM_PICKED_UP("item_picked_up"),
    DOG_TAG_DRAWN("dog_tag_drawn"),
    ITEM_USED("item_used");

    private final String wire;

    RaidEventType(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
