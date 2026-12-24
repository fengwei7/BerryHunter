package com.berry.backend.modules.game.simulation.combat;

import java.util.Set;

/**
 * 武器配件配置（工作台改装用；允许通过配置表 hot 调整数值）。
 */
public record WeaponModConfig(
        String id,
        String name,
        String description,
        String slot,
        Set<String> allowedWeapons,
        int costRubles,
        int damageDelta,
        int magazineSizeDelta,
        int reloadTicksDelta,
        double spreadDegreesDelta,
        double spreadPerShotDegreesDelta,
        double maxSpreadDegreesDelta,
        double recoilPerShotDegreesDelta,
        double maxRecoilDegreesDelta) {

    public WeaponModConfig {
        allowedWeapons = allowedWeapons == null ? Set.of() : Set.copyOf(allowedWeapons);
        if (id == null || name == null || slot == null || costRubles < 0) {
            throw new IllegalArgumentException("Invalid weapon mod config: " + id);
        }
    }
}
