package com.berry.backend.modules.game.simulation.stat;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.affix.AffixGenerator;
import com.berry.backend.modules.game.simulation.affix.AffixInstance;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.random.RngStream;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatAndAffixTest {

    @Test
    void statEngine_appliesPhasesDeterministically() {
        Map<StatKey, Double> base = new EnumMap<>(StatKey.class);
        base.put(StatKey.DAMAGE_MULTIPLIER, 1.0);
        List<Modifier> modifiers = List.of(
                new Modifier("a", StatKey.DAMAGE_MULTIPLIER, ModifierOp.ADD_FLAT, "flat", 10, 0),
                new Modifier("b", StatKey.DAMAGE_MULTIPLIER, ModifierOp.ADD_PERCENT, "damage", 20, 0),
                new Modifier("c", StatKey.DAMAGE_MULTIPLIER, ModifierOp.ADD_PERCENT, "damage", 10, 0),
                new Modifier("d", StatKey.DAMAGE_MULTIPLIER, ModifierOp.MULTIPLY, "mul", 0.5, 0));
        StatSnapshot snapshot = StatEngine.compute(base, modifiers);
        // (1 + 10) * (1 + 30%) * 0.5 = 7.15
        assertEquals(7.15, snapshot.value(StatKey.DAMAGE_MULTIPLIER), 1e-9);

        StatSnapshot reversed = StatEngine.compute(base, new ArrayList<>(modifiers).reversed());
        assertEquals(snapshot.value(StatKey.DAMAGE_MULTIPLIER),
                reversed.value(StatKey.DAMAGE_MULTIPLIER), 1e-9);
    }

    @Test
    void statEngine_setOverridesBaseAndFlat() {
        Map<StatKey, Double> base = new EnumMap<>(StatKey.class);
        base.put(StatKey.MAX_HEALTH, 100.0);
        StatSnapshot snapshot = StatEngine.compute(base, List.of(
                new Modifier("set", StatKey.MAX_HEALTH, ModifierOp.SET, "default", 50, 10),
                new Modifier("flat", StatKey.MAX_HEALTH, ModifierOp.ADD_FLAT, "default", 20, 0)));
        assertEquals(50.0, snapshot.value(StatKey.MAX_HEALTH), 1e-9);
    }

    @Test
    void affixGenerator_deterministicAndConflictFree() {
        AffixConfig config = TestGameConfig.snapshot().affixConfig();
        RngStream a = new RngStream(12345L);
        RngStream b = new RngStream(12345L);
        List<AffixInstance> listA = AffixGenerator.generate(config, Set.of("dog_tag"), 1, a, 2);
        List<AffixInstance> listB = AffixGenerator.generate(config, Set.of("dog_tag"), 1, b, 2);
        assertEquals(listA, listB);
        assertFalse(listA.isEmpty());
        assertTrue(listA.size() <= 2);
        Set<String> ids = new java.util.HashSet<>();
        Set<String> conflicts = new java.util.HashSet<>();
        for (AffixInstance affix : listA) {
            assertTrue(ids.add(affix.affixId()));
            assertFalse(affix.stats().isEmpty());
            assertFalse(affix.flavorText().isBlank());
            var def = config.definition(affix.affixId());
            for (String group : def.conflictGroups()) {
                assertTrue(conflicts.add(group), "conflict group duplicated: " + group);
            }
        }
    }

    @Test
    void affixPool_containsPositiveNegativeMemeAffixes() {
        AffixConfig config = TestGameConfig.snapshot().affixConfig();
        assertTrue(config.definitions().containsKey("sharp"));
        assertTrue(config.definitions().containsKey("slavic_economics"));
        assertTrue(config.definitions().containsKey("soviet_joke"));
        assertTrue(config.definitions().containsKey("queue_bread"));
        assertTrue(config.definitions().get("slavic_economics").flavorText().contains("钱"));
    }

    @Test
    void playerStatCalculator_appliesDogTagAffixModifiers() {
        AffixConfig config = TestGameConfig.snapshot().affixConfig();
        RngStream rng = new RngStream(999L);
        List<AffixInstance> affixes = AffixGenerator.generate(config, Set.of("dog_tag"), 1, rng, 1);
        assertFalse(affixes.isEmpty());
        ItemInstance tag = new ItemInstance("item-1", "dog_tag_scav", "Scav 狗牌",
                ItemCategory.DOG_TAG, 0.05, 1, 1, affixes);
        InventoryComponent inventory = new InventoryComponent();
        inventory.setMaxSlots(10);
        inventory.setMaxWeight(30);
        inventory.getItems().add(tag);
        StatComponent stat = StatComponent.defaults();
        PlayerStatCalculator.recompute(stat, inventory, config);
        double expectedDamage = StatEngine.compute(StatSnapshot.defaultBase(),
                affixes.stream().flatMap(a -> a.stats().stream()
                        .filter(s -> s.statKey() == StatKey.DAMAGE_MULTIPLIER)
                        .map(s -> new Modifier("x", s.statKey(), s.op(), s.group(), s.value(), 0)))
                        .toList()).value(StatKey.DAMAGE_MULTIPLIER);
        assertEquals(expectedDamage, stat.getDamageMultiplier(), 1e-9);
    }
}
