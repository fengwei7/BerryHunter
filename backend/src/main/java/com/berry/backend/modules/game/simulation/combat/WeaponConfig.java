package com.berry.backend.modules.game.simulation.combat;

/**
 * 武器配置（由配置表 combat 加载）。
 * <p>
 * spread：首发基础散射（0 表示首发完全精准）；每连发增加 spreadPerShotDegrees，上限 maxSpreadDegrees。
 * recoil：每连发产生向上的后坐力偏移 recoilPerShotDegrees，上限 maxRecoilDegrees；
 *         停止开火 recoilRecoveryTicks 个 tick 后连发计数归零。
 * durability：每次开火损耗 durabilityLossPerShot；耐久越低散布/后坐力按 wornPenalty 放大，耐久为 0 无法开火。
 * repairCostPerPoint：工作台每点耐久维修费用（卢布）。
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
        double spreadPerShotDegrees,
        double maxSpreadDegrees,
        double recoilPerShotDegrees,
        double maxRecoilDegrees,
        int recoilRecoveryTicks,
        String ammoId,
        int maxDurability,
        double durabilityLossPerShot,
        double wornPenalty,
        double repairCostPerPoint) {
}
