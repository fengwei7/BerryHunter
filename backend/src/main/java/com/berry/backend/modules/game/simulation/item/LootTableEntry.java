package com.berry.backend.modules.game.simulation.item;

/**
 * 掉落表条目。
 */
public record LootTableEntry(String itemId, int weight, int minCount, int maxCount) {
}
