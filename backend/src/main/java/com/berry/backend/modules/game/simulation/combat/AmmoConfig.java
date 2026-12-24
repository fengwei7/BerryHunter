package com.berry.backend.modules.game.simulation.combat;

/**
 * 弹药配置（同口径可配置多种弹种，参考塔科夫弹药体系）：
 * - damageMultiplier：肉伤系数（与武器基础伤害相乘）
 * - penetration：穿透值（决定对护甲等级/材质的穿透能力）
 * - armorDamageMultiplier：命中护甲时对护甲耐久的伤害系数
 * - fragmentationChance / fragmentationDamageMultiplier：破片（额外伤害）概率与倍率
 * - spreadModifier / recoilModifier：散布与后坐力系数（<1 更稳，>1 更难控）
 * - noiseMultiplier：枪声噪音系数（亚音速弹更安静）
 */
public record AmmoConfig(
        String id,
        String name,
        String caliber,
        double velocity,
        double gravity,
        double damageMultiplier,
        double penetration,
        double armorDamageMultiplier,
        double fragmentationChance,
        double fragmentationDamageMultiplier,
        double spreadModifier,
        double recoilModifier,
        double noiseMultiplier,
        double maxRange,
        double falloffStart,
        double falloffPerUnit,
        double damageDecayPerPenetration,
        String description) {

    public AmmoConfig {
        if (id == null || id.isBlank() || caliber == null || caliber.isBlank()) {
            throw new IllegalArgumentException("Invalid ammo config: " + id);
        }
    }
}
