package com.berry.backend.modules.game.simulation.item;

import com.berry.backend.modules.game.simulation.affix.AffixInstance;

import java.util.List;

/**
 * 服务端生成的物品实例（itemInstanceCode 对外唯一，内部无数据库主键）。
 */
public record ItemInstance(
        String itemInstanceCode,
        String itemId,
        String name,
        ItemCategory category,
        double weight,
        int gridWidth,
        int gridHeight,
        List<AffixInstance> affixes) {

    public ItemInstance {
        affixes = affixes == null ? List.of() : List.copyOf(affixes);
    }
}
