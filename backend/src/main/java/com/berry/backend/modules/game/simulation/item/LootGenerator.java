package com.berry.backend.modules.game.simulation.item;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.affix.AffixGenerator;
import com.berry.backend.modules.game.simulation.affix.AffixInstance;
import com.berry.backend.modules.game.simulation.random.RngStream;

import java.util.ArrayList;
import java.util.List;

/**
 * 容器掉落确定性生成：物品按容器子流生成，词条按物品实例子流生成。
 */
public final class LootGenerator {

    private static final int MIN_ITEMS = 1;
    private static final int EXTRA_ITEM_BOUND = 3;

    private LootGenerator() {
    }

    public static List<ItemInstance> generateContainer(LootConfig lootConfig, AffixConfig affixConfig,
                                                       String lootTableId, String containerCode,
                                                       RngStream rng) {
        List<LootTableEntry> table = lootConfig.table(lootTableId);
        if (table.isEmpty()) {
            return List.of();
        }
        int count = MIN_ITEMS + rng.nextInt(EXTRA_ITEM_BOUND);
        List<ItemInstance> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LootTableEntry entry = weightedPick(table, rng);
            ItemDefinition def = lootConfig.item(entry.itemId());
            String itemCode = "item-" + containerCode + "-" + i;
            int amount = def.category() == ItemCategory.AMMO ? lootConfig.ammoRoundsPerItem() : 1;
            items.add(new ItemInstance(itemCode, def.id(), def.name(), def.category(),
                    def.weight(), def.gridWidth(), def.gridHeight(), List.of(), amount));
        }
        return List.copyOf(items);
    }

    public static List<ItemInstance> generateAffixedItem(LootConfig lootConfig, AffixConfig affixConfig,
                                                         String itemId, String itemCode, int itemLevel,
                                                         int affixCount, RngStream affixRng) {
        ItemDefinition def = lootConfig.item(itemId);
        List<AffixInstance> affixes = affixCount <= 0 ? List.of()
                : AffixGenerator.generate(affixConfig, def.tags(), itemLevel, affixRng, affixCount);
        return List.of(new ItemInstance(itemCode, def.id(), def.name(), def.category(),
                def.weight(), def.gridWidth(), def.gridHeight(), affixes));
    }

    private static LootTableEntry weightedPick(List<LootTableEntry> table, RngStream rng) {
        int total = table.stream().mapToInt(LootTableEntry::weight).sum();
        int roll = rng.nextInt(Math.max(1, total));
        int cumulative = 0;
        for (LootTableEntry entry : table) {
            cumulative += entry.weight();
            if (roll < cumulative) {
                return entry;
            }
        }
        return table.get(table.size() - 1);
    }
}
