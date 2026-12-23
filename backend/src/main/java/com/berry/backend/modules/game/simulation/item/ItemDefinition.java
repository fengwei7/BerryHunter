package com.berry.backend.modules.game.simulation.item;

import java.util.Set;

/**
 * 物品定义配置。
 */
public record ItemDefinition(
        String id,
        String name,
        ItemCategory category,
        double weight,
        int gridWidth,
        int gridHeight,
        Set<String> tags,
        int maxAffixes,
        String lootTableId) {

    public ItemDefinition {
        tags = Set.copyOf(tags);
    }
}
