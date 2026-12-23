package com.berry.backend.modules.game.simulation.combat;

/**
 * 弹药与弹道配置。
 */
public record AmmoConfig(
        String id,
        double velocity,
        double gravity,
        double damageMultiplier,
        double penetration,
        double armorPenetration,
        double maxRange,
        double falloffStart,
        double falloffPerUnit,
        double damageDecayPerPenetration) {
}
