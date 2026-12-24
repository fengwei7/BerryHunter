package com.berry.backend.modules.game.simulation.combat;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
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
    private final Map<String, ArmorConfig> armors;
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
        this(weapons, ammos, limbMultipliers, explosion, defaultLoadout, mods, Map.of(),
                armorPenetrationPerRating, armorBluntDamageFactor, armorDurabilityLossFactor);
    }

    public CombatConfig(Map<String, WeaponConfig> weapons, Map<String, AmmoConfig> ammos,
                        Map<Limb, Double> limbMultipliers, ExplosionConfig explosion,
                        List<String> defaultLoadout, Map<String, WeaponModConfig> mods,
                        Map<String, ArmorConfig> armors,
                        double armorPenetrationPerRating,
                        double armorBluntDamageFactor, double armorDurabilityLossFactor) {
        this.weapons = Map.copyOf(weapons);
        this.ammos = Collections.unmodifiableMap(new LinkedHashMap<>(ammos));
        EnumMap<Limb, Double> limbMap = new EnumMap<>(Limb.class);
        limbMap.putAll(limbMultipliers);
        this.limbMultipliers = Map.copyOf(limbMap);
        this.explosion = explosion;
        this.defaultLoadout = List.copyOf(defaultLoadout);
        this.mods = mods == null ? Map.of() : Map.copyOf(mods);
        this.armors = armors == null ? Map.of() : Map.copyOf(armors);
        this.armorPenetrationPerRating = armorPenetrationPerRating;
        this.armorBluntDamageFactor = armorBluntDamageFactor;
        this.armorDurabilityLossFactor = armorDurabilityLossFactor;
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

    public Map<String, ArmorConfig> armors() {
        return armors;
    }

    public boolean hasArmor(String id) {
        return armors.containsKey(id);
    }

    public ArmorConfig armor(String id) {
        ArmorConfig config = armors.get(id);
        if (config == null) {
            throw new IllegalArgumentException("Unknown armor: " + id);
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

    public boolean hasAmmo(String id) {
        return ammos.containsKey(id);
    }

    public Map<String, AmmoConfig> ammos() {
        return ammos;
    }

    /** 武器口径（由默认弹药配置推导） */
    public String caliberForWeapon(String weaponId) {
        return ammo(weapon(weaponId).ammoId()).caliber();
    }

    public boolean isAmmoCompatible(String weaponId, String ammoId) {
        if (!hasWeapon(weaponId) || !hasAmmo(ammoId)) {
            return false;
        }
        return caliberForWeapon(weaponId).equals(ammo(ammoId).caliber());
    }

    public List<AmmoConfig> compatibleAmmo(String weaponId) {
        String caliber = caliberForWeapon(weaponId);
        return ammos.values().stream().filter(a -> caliber.equals(a.caliber())).toList();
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
