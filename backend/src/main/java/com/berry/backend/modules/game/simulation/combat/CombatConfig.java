package com.berry.backend.modules.game.simulation.combat;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 战斗配置聚合（当前使用内置安全默认值，后续接入 ConfigSnapshot 配置表）。
 */
public final class CombatConfig {

    public static final String TEST_RIFLE = "test_rifle";
    public static final String TEST_PISTOL = "test_pistol";
    public static final String TEST_AMMO = "test_ammo";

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
        WeaponConfig rifle = new WeaponConfig(TEST_RIFLE, 30, 600.0, 30, 90, 90,
                2.0, 0.8, TEST_AMMO);
        WeaponConfig pistol = new WeaponConfig(TEST_PISTOL, 20, 300.0, 12, 48, 60,
                1.5, 0.6, TEST_AMMO);
        AmmoConfig ammo = new AmmoConfig(TEST_AMMO, 900.0, 40.0, 1.0, 25.0, 15.0,
                1500.0, 800.0, 0.001, 0.15);
        Map<String, WeaponConfig> weapons = Map.of(
                TEST_RIFLE, rifle,
                TEST_PISTOL, pistol);
        Map<String, AmmoConfig> ammos = Map.of(TEST_AMMO, ammo);
        Map<Limb, Double> limbMultipliers = Map.of(
                Limb.HEAD, 2.0,
                Limb.TORSO, 1.0,
                Limb.STOMACH, 1.0,
                Limb.ARM, 0.7,
                Limb.LEG, 0.6);
        ExplosionConfig explosion = new ExplosionConfig(
                140.0, 80, 8, 15, 600.0, 10.0, 45, 420.0, 600.0, 0.45, 220.0, 0.15, 360.0);
        return new CombatConfig(weapons, ammos, limbMultipliers, explosion,
                List.of(TEST_RIFLE, TEST_PISTOL), 5.0, 0.2, 0.25);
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
