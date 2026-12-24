package com.berry.backend.modules.game.vo;

public record ArmorDurabilityVO(String armorCode, String name, int armorClass, int maxDurability,
                                boolean headProtection, boolean torsoProtection,
                                double repairCostPerPoint) {
}
