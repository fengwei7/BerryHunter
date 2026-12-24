package com.berry.backend.modules.game.simulation.combat;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 战斗配置聚合（由配置表 combat 加载；defaults() 为配置缺失时的安全兜底）。
 */
public final class CombatConfig {

    public static final String AK74M = "ak74m";
    public static final String PM = "pm";
    public static final String AMMO_545 = "ammo_545";
    public static final String AMMO_918 = "ammo_918";

    private final Map<String, WeaponConfig> weapons;
    private final Map<String, AmmoConfig> ammos;
    private final Map<Limb, Double> limbMultipliers;
    private final ExplosionConfig explosion;
    private final List<String> defaultLoadout;
    private final double armorPenetrationPerRating;
    private final double armorBluntDamageFactor;
    private final double armorDurabilityLossFactor;

    public CombatConfig(Map<String, WeaponConfig> weapons, Map<String, AmmoConfig> ammos,
                        Map<Limb, Double> limbMultipliers, ExplosionConfig explosion,
                        List<String> defaultLoadout, double armorPenetrationPerRating,
                        double armorBluntDamageFactor, double armorDurabilityLossFactor) {
        this.weapons = Map.copyOf(weapons);
        this.ammos = Map.copyOf(ammos);
        EnumMap<Limb, Double> limbMap = new EnumMap<>(Limb.class);
        limbMap.putAll(limbMultipliers);
        this.limbMultipliers = Map.copyOf(limbMap);
        this.explosion = explosion;
        this.defaultLoadout = List.copyOf(defaultLoadout);
        this.armorPenetrationPerRating = armorPenetrationPerRating;
        this.armorBluntDamageFactor = armorBluntDamageFactor;
        this.armorDurabilityLossFactor = armorDurabilityLossFactor;
    }

    public static CombatConfig defaults() {
        WeaponConfig ak74m = new WeaponConfig(AK74M, "AK-74M", 36, 650.0, 30, 90, 90,
                0.0, 0.12, 1.2, 0.5, 4.0, 35, AMMO_545);
        WeaponConfig pm = new WeaponConfig(PM, "PM 手枪", 18, 300.0, 8, 24, 60,
                0.25, 0.45, 3.0, 0.3, 1.8, 30, AMMO_918);
        AmmoConfig ammo545 = new AmmoConfig(AMMO_545, 900.0, 40.0, 1.0, 25.0, 15.0,
                1500.0, 800.0, 0.001, 0.15);
        AmmoConfig ammo918 = new AmmoConfig(AMMO_918, 600.0, 35.0, 1.0, 12.0, 8.0,
                900.0, 500.0, 0.0015, 0.18);
        Map<String, WeaponConfig> weapons = Map.of(
                AK74M, ak74m,
                PM, pm);
        Map<String, AmmoConfig> ammos = Map.of(
                AMMO_545, ammo545,
                AMMO_918, ammo918);
        Map<Limb, Double> limbMultipliers = Map.of(
                Limb.HEAD, 2.0,
                Limb.TORSO, 1.0,
                Limb.STOMACH, 1.0,
                Limb.ARM, 0.7,
                Limb.LEG, 0.6);
        ExplosionConfig explosion = new ExplosionConfig(
                140.0, 80, 8, 15, 600.0, 10.0, 45, 420.0, 600.0, 0.45, 220.0, 0.15, 360.0);
        return new CombatConfig(weapons, ammos, limbMultipliers, explosion,
                List.of(AK74M, PM), 5.0, 0.2, 0.25);
    }

    public boolean hasWeapon(String id) {
        return weapons.containsKey(id);
    }

    public WeaponConfig weapon(String id) {
        WeaponConfig config = weapons.get(id);
        if (config == null) {
            throw new IllegalArgumentException("Unknown weapon: " + id);
        }
        return config;
    }

    public AmmoConfig ammo(String id) {
        AmmoConfig config = ammos.get(id);
        if (config == null) {
            throw new IllegalArgumentException("Unknown ammo: " + id);
        }
        return config;
    }

    public double limbMultiplier(Limb limb) {
        return limbMultipliers.getOrDefault(limb, 1.0);
    }

    public ExplosionConfig explosion() {
        return explosion;
    }

    public List<String> defaultLoadout() {
        return defaultLoadout;
    }

    public double armorPenetrationPerRating() {
        return armorPenetrationPerRating;
    }

    public double armorBluntDamageFactor() {
        return armorBluntDamageFactor;
    }

    public double armorDurabilityLossFactor() {
        return armorDurabilityLossFactor;
    }
}
