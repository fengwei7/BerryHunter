package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 单把武器的运行时状态。
 */
@Data
public class WeaponState {
    private String weaponId;
    /** 对应仓库物品实例编码（由装备带入时记录，供结算扣除/保留） */
    private String itemInstanceCode;
    private List<String> mods = new ArrayList<>();
    private double durability = -1.0;
    private String loadedAmmoId;
    private String selectedAmmoId;
    private String reloadAmmoId;
    private int ammoInMag;
    private int reserveAmmo;
    private int fireCooldownTicks;
    private int reloadTicksRemaining;
    private int consecutiveShots;
    private int ticksSinceLastShot;
    private long shotsFired;
}
