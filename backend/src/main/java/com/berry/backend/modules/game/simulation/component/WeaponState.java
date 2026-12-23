package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

/**
 * 单把武器的运行时状态。
 */
@Data
public class WeaponState {
    private String weaponId;
    private int ammoInMag;
    private int reserveAmmo;
    private int fireCooldownTicks;
    private int reloadTicksRemaining;
    private int consecutiveShots;
    private long shotsFired;
}
