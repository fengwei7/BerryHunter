package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 投射物运行时数据。
 */
@Data
public class ProjectileComponent {
    private long ownerEntityId;
    private String ownerEntityCode;
    private String weaponId;
    private String ammoId;
    private double armorDamageMultiplier = 1.0;
    private double fragmentationChance;
    private double fragmentationDamageMultiplier = 1.0;
    private double damage;
    private double penetrationRemaining;
    private double distanceTravelled;
    private int ageTicks;
    private int maxAgeTicks;
    private double gravity;
    private Set<Long> hitEntityIds = new LinkedHashSet<>();
    private Set<Long> penetratedTileKeys = new LinkedHashSet<>();
    private double damageDecayPerPenetration;
    private double falloffStart;
    private double falloffPerUnit;
}
