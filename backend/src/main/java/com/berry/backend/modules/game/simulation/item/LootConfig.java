package com.berry.backend.modules.game.simulation.item;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 搜刮与物品配置（默认示例，后续由配置表加载）。
 */
public final class LootConfig {

    private final Map<String, ItemDefinition> items;
    private final Map<String, List<LootTableEntry>> tables;
    private final int searchTicks;
    private final int inventoryMaxSlots;
    private final double inventoryMaxWeight;
    private final int ammoRoundsPerItem;

    public LootConfig(Map<String, ItemDefinition> items, Map<String, List<LootTableEntry>> tables,
                      int searchTicks, int inventoryMaxSlots, double inventoryMaxWeight,
                      int ammoRoundsPerItem) {
        this.items = Map.copyOf(items);
        Map<String, List<LootTableEntry>> tableCopy = new LinkedHashMap<>();
        tables.forEach((k, v) -> tableCopy.put(k, List.copyOf(v)));
        this.tables = Map.copyOf(tableCopy);
        this.searchTicks = searchTicks;
        this.inventoryMaxSlots = inventoryMaxSlots;
        this.inventoryMaxWeight = inventoryMaxWeight;
        this.ammoRoundsPerItem = Math.max(1, ammoRoundsPerItem);
    }

    public static final String DOG_TAG_SCAV = "dog_tag_scav";
    public static final String DOG_TAG_BOSS = "dog_tag_boss";

    public ItemDefinition item(String id) {
        ItemDefinition def = items.get(id);
        if (def == null) {
            throw new IllegalArgumentException("Unknown item: " + id);
        }
        return def;
    }

    public List<LootTableEntry> table(String id) {
        return tables.getOrDefault(id, List.of());
    }

    public Map<String, ItemDefinition> items() {
        return items;
    }

    public int searchTicks() {
        return searchTicks;
    }

    public int inventoryMaxSlots() {
        return inventoryMaxSlots;
    }

    public double inventoryMaxWeight() {
        return inventoryMaxWeight;
    }

    public int ammoRoundsPerItem() {
        return ammoRoundsPerItem;
    }
}
