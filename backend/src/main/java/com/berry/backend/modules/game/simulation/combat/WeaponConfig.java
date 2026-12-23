package com.berry.backend.modules.game.simulation.combat;

/**
 * 武器配置（后续由配置表加载）。
 */
public record WeaponConfig(
        String id,
        String name,
        int damage,
        double fireRateRpm,
        int magazineSize,
        int reserveAmmo,
        int reloadTicks,
        double spreadDegrees,
        double recoilPerShotDegrees,
        String ammoId) {
}
