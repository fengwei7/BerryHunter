package com.berry.backend.modules.game.simulation.combat;

import com.berry.backend.modules.game.simulation.component.ArmorComponent;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.protocol.PlayerState;
import com.berry.backend.modules.game.simulation.world.SimEntity;

/**
 * 伤害管线：部位倍率、护甲穿透/钝伤、护甲耐久、死亡判定。
 */
public final class DamagePipeline {

    private DamagePipeline() {
    }

    public record DamageResult(
            int damage,
            int armorDamage,
            Limb limb,
            int healthBefore,
            int healthAfter,
            boolean killed) {
    }

    public static DamageResult apply(CombatConfig config, double rawDamage, double penetration,
                                     SimEntity target, double hitX, double hitY) {
        return apply(config, rawDamage, penetration, 1.0, target, hitX, hitY);
    }

    public static DamageResult apply(CombatConfig config, double rawDamage, double penetration,
                                     double armorDamageMultiplier, SimEntity target,
                                     double hitX, double hitY) {
        TransformComponent transform = target.require(TransformComponent.class);
        ColliderComponent collider = target.require(ColliderComponent.class);
        HealthComponent health = target.require(HealthComponent.class);
        Limb limb = determineLimb(transform, collider, hitX, hitY);
        double damage = rawDamage * config.limbMultiplier(limb);
        int armorDamage = 0;
        ArmorComponent armor = target.get(ArmorComponent.class);
        if (armor != null && armor.getDurability() > 0 && protects(armor, limb)) {
            double effectivePenetration = penetration - armor.getRating() * config.armorPenetrationPerRating();
            double armorFactor;
            if (effectivePenetration >= 0) {
                double penetrationRatio = Math.min(1.0, effectivePenetration /
                        Math.max(1.0, config.armorPenetrationPerRating() * 2.0));
                armorFactor = 0.5 + 0.35 * penetrationRatio;
            } else {
                armorFactor = config.armorBluntDamageFactor();
            }
            damage *= armorFactor;
            armorDamage = (int) Math.max(1, Math.round(rawDamage * config.armorDurabilityLossFactor()
                    * config.limbMultiplier(limb) * Math.max(0.05, armorDamageMultiplier)));
            armor.setDurability(Math.max(0, armor.getDurability() - armorDamage));
        }
        int finalDamage = Math.max(0, (int) Math.round(damage));
        int before = health.getCurrent();
        int after = Math.max(0, before - finalDamage);
        health.setCurrent(after);
        boolean killed = after == 0;
        if (killed) {
            PlayerStateComponent state = target.get(PlayerStateComponent.class);
            if (state != null) {
                state.setState(PlayerState.DEAD);
            }
        }
        return new DamageResult(finalDamage, armorDamage, limb, before, after, killed);
    }

    public static Limb determineLimb(TransformComponent transform, ColliderComponent collider,
                                     double hitX, double hitY) {
        // MVP 阶段采用按纵向比例划分的简化 hitbox；后续可替换为多矩形 hitbox 再启用 ARM 区分
        double relY = (hitY - transform.getY()) / Math.max(1.0, collider.getHeight());
        if (relY < 0.22) {
            return Limb.HEAD;
        }
        if (relY >= 0.68) {
            return Limb.LEG;
        }
        if (relY >= 0.55) {
            return Limb.STOMACH;
        }
        return Limb.TORSO;
    }

    private static boolean protects(ArmorComponent armor, Limb limb) {
        if (limb == Limb.HEAD) {
            return armor.isHeadProtection();
        }
        if (limb == Limb.ARM || limb == Limb.LEG) {
            return false;
        }
        return armor.isTorsoProtection();
    }
}
