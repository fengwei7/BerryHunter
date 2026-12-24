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
    public static final String M4A1 = "m4a1";
    public static final String MP5 = "mp5";
    public static final String AMMO_545 = "ammo_545";
    public static final String AMMO_918 = "ammo_918";
    public static final String AMMO_556 = "ammo_556";
    public static final String AMMO_919 = "ammo_919";

    private final Map<String, WeaponConfig> weapons;
    private final Map<String, AmmoConfig> ammos;
    private final Map<Limb, Double> limbMultipliers;
    private final ExplosionConfig explosion;
    private final List<String> defaultLoadout;
    private final Map<String, WeaponModConfig> mods;
    private final double armorPenetrationPerRating;
    private final double armorBluntDamageFactor;
    private final double armorDurabilityLossFactor;

    public CombatConfig(Map<String, WeaponConfig> weapons, Map<String, AmmoConfig> ammos,
                        Map<Limb, Double> limbMultipliers, ExplosionConfig explosion,
                        List<String> defaultLoadout, double armorPenetrationPerRating,
                        double armorBluntDamageFactor, double armorDurabilityLossFactor) {
        this(weapons, ammos, limbMultipliers, explosion, defaultLoadout, Map.of(),
                armorPenetrationPerRating, armorBluntDamageFactor, armorDurabilityLossFactor);
    }

    public CombatConfig(Map<String, WeaponConfig> weapons, Map<String, AmmoConfig> ammos,
                        Map<Limb, Double> limbMultipliers, ExplosionConfig explosion,
                        List<String> defaultLoadout, Map<String, WeaponModConfig> mods,
                        double armorPenetrationPerRating,
                        double armorBluntDamageFactor, double armorDurabilityLossFactor) {
        this.weapons = Map.copyOf(weapons);
        this.ammos = Map.copyOf(ammos);
        EnumMap<Limb, Double> limbMap = new EnumMap<>(Limb.class);
        limbMap.putAll(limbMultipliers);
        this.limbMultipliers = Map.copyOf(limbMap);
        this.explosion = explosion;
        this.defaultLoadout = List.copyOf(defaultLoadout);
        this.mods = mods == null ? Map.of() : Map.copyOf(mods);
        this.armorPenetrationPerRating = armorPenetrationPerRating;
        this.armorBluntDamageFactor = armorBluntDamageFactor;
        this.armorDurabilityLossFactor = armorDurabilityLossFactor;
    }

    public static CombatConfig defaults() {
        WeaponConfig ak74m = new WeaponConfig(AK74M, "AK-74M", 36, 650.0, 30, 90, 90,
                0.0, 0.12, 1.2, 0.5, 4.0, 35, AMMO_545, 100, 0.25, 0.5, 8.0);
        WeaponConfig pm = new WeaponConfig(PM, "PM 手枪", 18, 300.0, 8, 24, 60,
                0.25, 0.45, 3.0, 0.3, 1.8, 30, AMMO_918, 100, 0.2, 0.5, 4.0);
        WeaponConfig m4a1 = new WeaponConfig(M4A1, "M4A1", 32, 750.0, 30, 120, 80,
                0.0, 0.08, 0.9, 0.35, 2.8, 30, AMMO_556, 100, 0.22, 0.5, 10.0);
        WeaponConfig mp5 = new WeaponConfig(MP5, "MP5", 22, 800.0, 30, 120, 75,
                0.3, 0.18, 2.2, 0.22, 1.6, 25, AMMO_919, 100, 0.18, 0.5, 6.0);
        AmmoConfig ammo545 = new AmmoConfig(AMMO_545, 900.0, 40.0, 1.0, 25.0, 15.0,
                1500.0, 800.0, 0.001, 0.15);
        AmmoConfig ammo918 = new AmmoConfig(AMMO_918, 600.0, 35.0, 1.0, 12.0, 8.0,
                900.0, 500.0, 0.0015, 0.18);
        AmmoConfig ammo556 = new AmmoConfig(AMMO_556, 950.0, 40.0, 1.0, 28.0, 18.0,
                1600.0, 900.0, 0.0009, 0.14);
        AmmoConfig ammo919 = new AmmoConfig(AMMO_919, 420.0, 30.0, 1.0, 10.0, 8.0,
                700.0, 350.0, 0.002, 0.2);
        Map<String, WeaponConfig> weapons = Map.of(
                AK74M, ak74m,
                PM, pm,
                M4A1, m4a1,
                MP5, mp5);
        Map<String, AmmoConfig> ammos = Map.of(
                AMMO_545, ammo545,
                AMMO_918, ammo918,
                AMMO_556, ammo556,
                AMMO_919, ammo919);
        Map<Limb, Double> limbMultipliers = Map.of(
                Limb.HEAD, 2.0,
                Limb.TORSO, 1.0,
                Limb.STOMACH, 1.0,
                Limb.ARM, 0.7,
                Limb.LEG, 0.6);
        ExplosionConfig explosion = new ExplosionConfig(
                140.0, 80, 8, 15, 600.0, 10.0, 45, 420.0, 600.0, 0.45, 220.0, 0.15, 360.0);
        Map<String, WeaponModConfig> mods = new java.util.LinkedHashMap<>();
        mods.put("ak_muzzle_brake", new WeaponModConfig("ak_muzzle_brake", "AK 制退器",
                "降低连发后坐力，略微收紧散射", "muzzle", java.util.Set.of(AK74M), 1500,
                0, 0, 0, 0.0, -0.02, -0.1, -0.12, -0.8));
        mods.put("ak_extended_mag", new WeaponModConfig("ak_extended_mag", "AK 40 发弹匣",
                "弹匣容量 +10，换弹略慢", "magazine", java.util.Set.of(AK74M), 1200,
                0, 10, 15, 0.0, 0.0, 0.0, 0.0, 0.0));
        mods.put("ak_foregrip", new WeaponModConfig("ak_foregrip", "AK 战术握把",
                "改善连续射击散布", "grip", java.util.Set.of(AK74M), 1000,
                0, 0, 0, 0.0, -0.05, -0.3, -0.05, -0.2));
        mods.put("pm_match_trigger", new WeaponModConfig("pm_match_trigger", "PM 比赛扳机",
                "手枪首发与连发散布降低", "trigger", java.util.Set.of(PM), 600,
                2, 0, -5, -0.1, -0.1, -0.2, -0.05, -0.2));
        mods.put("pm_extended_mag", new WeaponModConfig("pm_extended_mag", "PM 加长弹匣",
                "弹匣容量 +4", "magazine", java.util.Set.of(PM), 500,
                0, 4, 10, 0.0, 0.0, 0.0, 0.0, 0.0));
        mods.put("m4_muzzle_brake", new WeaponModConfig("m4_muzzle_brake", "M4 制退器",
                "降低连发后坐力", "muzzle", java.util.Set.of(M4A1), 1600,
                0, 0, 0, 0.0, -0.01, -0.1, -0.10, -0.7));
        mods.put("m4_extended_mag", new WeaponModConfig("m4_extended_mag", "M4 40 发弹匣",
                "弹匣容量 +10", "magazine", java.util.Set.of(M4A1), 1300,
                0, 10, 12, 0.0, 0.0, 0.0, 0.0, 0.0));
        mods.put("mp5_foregrip", new WeaponModConfig("mp5_foregrip", "MP5 垂直握把",
                "改善连发散布与后坐力", "grip", java.util.Set.of(MP5), 900,
                0, 0, 0, 0.0, -0.05, -0.3, -0.04, -0.2));
        mods.put("mp5_extended_mag", new WeaponModConfig("mp5_extended_mag", "MP5 45 发弹匣",
                "弹匣容量 +15", "magazine", java.util.Set.of(MP5), 800,
                0, 15, 10, 0.0, 0.0, 0.0, 0.0, 0.0));
        return new CombatConfig(weapons, ammos, limbMultipliers, explosion,
                List.of(AK74M, PM), mods, 5.0, 0.2, 0.25);
    }

    public boolean hasWeapon(String id) {
        return weapons.containsKey(id);
    }

    public Map<String, WeaponConfig> weapons() {
        return weapons;
    }

    public WeaponConfig weapon(String id) {
        WeaponConfig config = weapons.get(id);
        if (config == null) {
            throw new IllegalArgumentException("Unknown weapon: " + id);
        }
        return config;
    }

    public Map<String, WeaponModConfig> mods() {
        return mods;
    }

    public boolean hasMod(String id) {
        return mods.containsKey(id);
    }

    public WeaponModConfig mod(String id) {
        WeaponModConfig config = mods.get(id);
        if (config == null) {
            throw new IllegalArgumentException("Unknown weapon mod: " + id);
        }
        return config;
    }

    /** 计算应用配件后的有效武器属性（按满耐久） */
    public WeaponConfig effectiveWeapon(String id, List<String> modIds) {
        return effectiveWeapon(id, modIds, -1.0);
    }

    /** 计算应用配件与当前耐久后的有效武器属性（对弹匣/伤害/换弹与散布/后坐力做下限保护） */
    public WeaponConfig effectiveWeapon(String id, List<String> modIds, double durability) {
        WeaponConfig base = weapon(id);
        int damage = base.damage();
        int magazine = base.magazineSize();
        int reload = base.reloadTicks();
        double spread = base.spreadDegrees();
        double spreadPerShot = base.spreadPerShotDegrees();
        double maxSpread = base.maxSpreadDegrees();
        double recoilPerShot = base.recoilPerShotDegrees();
        double maxRecoil = base.maxRecoilDegrees();
        if (modIds != null) {
            for (String modId : modIds) {
                WeaponModConfig mod = mods.get(modId);
                if (mod == null || !mod.allowedWeapons().contains(id)) {
                    continue;
                }
                damage += mod.damageDelta();
                magazine += mod.magazineSizeDelta();
                reload += mod.reloadTicksDelta();
                spread += mod.spreadDegreesDelta();
                spreadPerShot += mod.spreadPerShotDegreesDelta();
                maxSpread += mod.maxSpreadDegreesDelta();
                recoilPerShot += mod.recoilPerShotDegreesDelta();
                maxRecoil += mod.maxRecoilDegreesDelta();
            }
        }
        double actualDurability = durability < 0.0 ? base.maxDurability()
                : Math.min(durability, base.maxDurability());
        double ratio = base.maxDurability() <= 0 ? 1.0
                : Math.max(0.0, Math.min(1.0, actualDurability / base.maxDurability()));
        double wornMultiplier = 1.0 + (1.0 - ratio) * Math.max(0.0, base.wornPenalty());
        spread *= wornMultiplier;
        spreadPerShot *= wornMultiplier;
        maxSpread *= wornMultiplier;
        recoilPerShot *= wornMultiplier;
        maxRecoil *= wornMultiplier;
        return new WeaponConfig(base.id(), base.name(), Math.max(1, damage), base.fireRateRpm(),
                Math.max(1, magazine), base.reserveAmmo(), Math.max(1, reload),
                Math.max(0.0, spread), Math.max(0.0, spreadPerShot), Math.max(0.0, maxSpread),
                Math.max(0.0, recoilPerShot), Math.max(0.0, maxRecoil),
                base.recoilRecoveryTicks(), base.ammoId(), base.maxDurability(),
                base.durabilityLossPerShot(), base.wornPenalty(), base.repairCostPerPoint());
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
