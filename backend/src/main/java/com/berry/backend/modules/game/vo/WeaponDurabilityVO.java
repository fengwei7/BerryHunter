package com.berry.backend.modules.game.vo;

public record WeaponDurabilityVO(String weaponCode, String name, int maxDurability,
                                 double repairCostPerPoint) {
}
