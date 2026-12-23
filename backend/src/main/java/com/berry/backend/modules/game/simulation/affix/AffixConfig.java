package com.berry.backend.modules.game.simulation.affix;

import com.berry.backend.modules.game.simulation.stat.ModifierOp;
import com.berry.backend.modules.game.simulation.stat.StatKey;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 词条配置聚合（默认内置正/负面/烂梗词条示例，后续可由配置表加载）。
 */
public final class AffixConfig {

    private final Map<String, AffixDefinition> definitions;

    public AffixConfig(Map<String, AffixDefinition> definitions) {
        this.definitions = Collections.unmodifiableMap(new LinkedHashMap<>(definitions));
    }

    public Map<String, AffixDefinition> definitions() {
        return definitions;
    }

    public AffixDefinition definition(String id) {
        return definitions.get(id);
    }

    public static AffixConfig defaults() {
        Map<String, AffixDefinition> defs = new LinkedHashMap<>();
        defs.put("sharp", new AffixDefinition("sharp", "锋锐", "子弹更懂骨头",
                AffixSlot.PREFIX, Set.of("all"), Set.of("damage"), 100, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.DAMAGE_MULTIPLIER, ModifierOp.ADD_PERCENT, "damage", 5, 10))))));
        defs.put("nimble", new AffixDefinition("nimble", "灵活", "腿比脑子快",
                AffixSlot.SUFFIX, Set.of("all"), Set.of("mobility"), 80, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.MOVE_SPEED_MULTIPLIER, ModifierOp.ADD_PERCENT, "move", 3, 8))))));
        defs.put("thick_hide", new AffixDefinition("thick_hide", "厚皮", "皮糙肉厚",
                AffixSlot.SUFFIX, Set.of("all"), Set.of("health"), 80, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.MAX_HEALTH, ModifierOp.ADD_FLAT, "health", 5, 15))))));
        defs.put("slavic_economics", new AffixDefinition("slavic_economics", "斯拉夫经济学",
                "钱多的时候，连子弹都更贵一点",
                AffixSlot.MEME, Set.of("all"), Set.of("damage"), 60, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.DAMAGE_MULTIPLIER, ModifierOp.ADD_PERCENT, "damage", 8, 15),
                        new AffixStatRoll(StatKey.LOOT_SPEED, ModifierOp.ADD_PERCENT, "loot", -12, -5))))));
        defs.put("soviet_joke", new AffixDefinition("soviet_joke", "苏联笑话",
                "笑得太大声，连敌人都听见了",
                AffixSlot.MEME, Set.of("all"), Set.of("mobility"), 60, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.LOOT_SPEED, ModifierOp.ADD_PERCENT, "loot", 10, 18),
                        new AffixStatRoll(StatKey.MOVE_SPEED_MULTIPLIER, ModifierOp.ADD_PERCENT, "move", -8, -3))))));
        defs.put("planned_economy", new AffixDefinition("planned_economy", "计划经济",
                "补给总会来，就是得排队",
                AffixSlot.MEME, Set.of("all"), Set.of("carry"), 50, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.CARRY_WEIGHT, ModifierOp.ADD_FLAT, "carry", 8, 15),
                        new AffixStatRoll(StatKey.DAMAGE_MULTIPLIER, ModifierOp.ADD_PERCENT, "damage", -8, -3))))));
        defs.put("queue_bread", new AffixDefinition("queue_bread", "排队买面包",
                "面包没买到，但学会了翻箱倒柜",
                AffixSlot.MEME, Set.of("all"), Set.of("loot"), 50, 1,
                List.of(new AffixTier(1, 1, List.of(
                        new AffixStatRoll(StatKey.LOOT_SPEED, ModifierOp.ADD_PERCENT, "loot", 12, 20),
                        new AffixStatRoll(StatKey.CARRY_WEIGHT, ModifierOp.ADD_FLAT, "carry", -6, -2))))));
        return new AffixConfig(defs);
    }
}
