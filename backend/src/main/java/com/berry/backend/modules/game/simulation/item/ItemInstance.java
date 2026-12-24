package com.berry.backend.modules.game.simulation.item;

import com.berry.backend.modules.game.simulation.affix.AffixInstance;

import java.util.List;

/**
 * 服务端生成的物品实例（itemInstanceCode 对外唯一，内部无数据库主键）。
 * count：堆叠数量（弹药为发数；其它物品默认 1）。
 */
public record ItemInstance(
        String itemInstanceCode,
        String itemId,
        String name,
        ItemCategory category,
        double weight,
        int gridWidth,
        int gridHeight,
        List<AffixInstance> affixes,
        int count) {

    public ItemInstance(String itemInstanceCode, String itemId, String name, ItemCategory category,
                        double weight, int gridWidth, int gridHeight, List<AffixInstance> affixes) {
        this(itemInstanceCode, itemId, name, category, weight, gridWidth, gridHeight, affixes, 1);
    }

    public ItemInstance {
        affixes = affixes == null ? List.of() : List.copyOf(affixes);
        count = Math.max(1, count);
    }

    public ItemInstance withCount(int newCount) {
        return new ItemInstance(itemInstanceCode, itemId, name, category, weight, gridWidth, gridHeight,
                affixes, Math.max(1, newCount));
    }
}
