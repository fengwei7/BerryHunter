package com.berry.backend.modules.game.simulation.combat;

/**
 * 护甲配置（防弹衣/头盔，工作台可维修；配置化）。
 */
public record ArmorConfig(
        String id,
        String name,
        int armorClass,
        int maxDurability,
        boolean headProtection,
        boolean torsoProtection,
        double repairCostPerPoint) {

    public ArmorConfig {
        if (id == null || id.isBlank() || name == null || armorClass < 1 || maxDurability <= 0
                || repairCostPerPoint < 0) {
            throw new IllegalArgumentException("Invalid armor config: " + id);
        }
    }
}
