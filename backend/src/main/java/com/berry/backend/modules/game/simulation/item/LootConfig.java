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

    public LootConfig(Map<String, ItemDefinition> items, Map<String, List<LootTableEntry>> tables,
                      int searchTicks, int inventoryMaxSlots, double inventoryMaxWeight) {
        this.items = Map.copyOf(items);
        Map<String, List<LootTableEntry>> tableCopy = new LinkedHashMap<>();
        tables.forEach((k, v) -> tableCopy.put(k, List.copyOf(v)));
        this.tables = Map.copyOf(tableCopy);
        this.searchTicks = searchTicks;
        this.inventoryMaxSlots = inventoryMaxSlots;
        this.inventoryMaxWeight = inventoryMaxWeight;
    }

    public static final String DOG_TAG_SCAV = "dog_tag_scav";
    public static final String DOG_TAG_BOSS = "dog_tag_boss";

    public static LootConfig defaults() {
        Map<String, ItemDefinition> items = new LinkedHashMap<>();
        items.put(CombatConfig.AK74M, new ItemDefinition(CombatConfig.AK74M, "AK-74M", ItemCategory.WEAPON,
                3.3, 4, 2, Set.of("weapon", "rifle"), 0, "weapon"));
        items.put(CombatConfig.PM, new ItemDefinition(CombatConfig.PM, "PM 手枪", ItemCategory.WEAPON,
                0.73, 2, 1, Set.of("weapon", "pistol"), 0, "weapon"));
        items.put(CombatConfig.M4A1, new ItemDefinition(CombatConfig.M4A1, "M4A1", ItemCategory.WEAPON,
                3.1, 4, 2, Set.of("weapon", "rifle"), 0, "weapon"));
        items.put(CombatConfig.MP5, new ItemDefinition(CombatConfig.MP5, "MP5", ItemCategory.WEAPON,
                2.5, 3, 2, Set.of("weapon", "smg"), 0, "weapon"));
        items.put(CombatConfig.AMMO_556, new ItemDefinition(CombatConfig.AMMO_556, "5.56 弹药", ItemCategory.AMMO,
                0.01, 1, 1, Set.of("ammo"), 0, "ammo"));
        items.put(CombatConfig.AMMO_919, new ItemDefinition(CombatConfig.AMMO_919, "9×19 弹药", ItemCategory.AMMO,
                0.01, 1, 1, Set.of("ammo"), 0, "ammo"));
        items.put("bandage", new ItemDefinition("bandage", "绷带", ItemCategory.MEDICAL, 0.1, 1, 1,
                Set.of("medical"), 0, "common"));
        items.put("ammo_545", new ItemDefinition("ammo_545", "5.45 弹药", ItemCategory.AMMO, 0.01, 1, 1,
                Set.of("ammo"), 0, "ammo"));
        items.put("gold_chain", new ItemDefinition("gold_chain", "金链", ItemCategory.VALUABLE, 0.5, 1, 1,
                Set.of("valuable"), 0, "rare"));
        items.put("hard_drive", new ItemDefinition("hard_drive", "硬盘", ItemCategory.VALUABLE, 0.3, 1, 1,
                Set.of("valuable", "quest"), 0, "rare"));
        items.put(DOG_TAG_SCAV, new ItemDefinition(DOG_TAG_SCAV, "Scav 狗牌", ItemCategory.DOG_TAG, 0.05, 1, 1,
                Set.of("dog_tag"), 3, "dog_tag"));
        items.put(DOG_TAG_BOSS, new ItemDefinition(DOG_TAG_BOSS, "Boss 狗牌", ItemCategory.DOG_TAG, 0.05, 1, 1,
                Set.of("dog_tag"), 3, "dog_tag"));

        Map<String, List<LootTableEntry>> tables = new LinkedHashMap<>();
        tables.put("common", List.of(
                new LootTableEntry("bandage", 60, 1, 1),
                new LootTableEntry("ammo_545", 40, 1, 1)));
        tables.put("ammo", List.of(new LootTableEntry("ammo_545", 100, 1, 1)));
        tables.put("military", List.of(
                new LootTableEntry("ammo_545", 50, 1, 1),
                new LootTableEntry("gold_chain", 30, 1, 1),
                new LootTableEntry("hard_drive", 20, 1, 1),
                new LootTableEntry("mp5", 8, 1, 1),
                new LootTableEntry("ammo_919", 20, 1, 1)));
        tables.put("rare", List.of(
                new LootTableEntry("gold_chain", 50, 1, 1),
                new LootTableEntry("hard_drive", 30, 1, 1),
                new LootTableEntry("ammo_545", 20, 1, 1),
                new LootTableEntry("m4a1", 8, 1, 1),
                new LootTableEntry("ammo_556", 12, 1, 1)));
        return new LootConfig(items, tables, 45, 20, 30.0);
    }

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
}
