package com.berry.backend.modules.game.simulation.affix;

import java.util.List;

/**
 * 物品实例上的词条实例：只存定义引用与掷出的值，运行时转 Modifier。
 */
public record AffixInstance(
        String affixId,
        String name,
        String flavorText,
        AffixSlot slot,
        int tier,
        List<AffixStatValue> stats) {

    public AffixInstance {
        stats = List.copyOf(stats);
    }
}
