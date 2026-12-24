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
        String lootTableId,
        int healAmount,
        int storageSlots) {

    public ItemDefinition(String id, String name, ItemCategory category, double weight, int gridWidth,
                          int gridHeight, Set<String> tags, int maxAffixes, String lootTableId) {
        this(id, name, category, weight, gridWidth, gridHeight, tags, maxAffixes, lootTableId, 0, 0);
    }

    public ItemDefinition(String id, String name, ItemCategory category, double weight, int gridWidth,
                          int gridHeight, Set<String> tags, int maxAffixes, String lootTableId,
                          int healAmount) {
        this(id, name, category, weight, gridWidth, gridHeight, tags, maxAffixes, lootTableId, healAmount, 0);
    }

    public ItemDefinition {
        tags = Set.copyOf(tags);
    }
}
