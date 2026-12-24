package com.berry.backend.modules.game.simulation.item;

/**
 * 物品分类。
 */
public enum ItemCategory {
    WEAPON("weapon"),
    AMMO("ammo"),
    ARMOR("armor"),
    BACKPACK("backpack"),
    MEDICAL("medical"),
    FOOD("food"),
    MATERIAL("material"),
    VALUABLE("valuable"),
    DOG_TAG("dog_tag");

    private final String wire;

    ItemCategory(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }
}
