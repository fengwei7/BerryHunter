package com.berry.backend.modules.game.simulation.affix;

import com.berry.backend.modules.game.simulation.random.RngStream;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 词条确定性生成器：权重、等级档位、冲突组/互斥、可重复上限。
 */
public final class AffixGenerator {

    private AffixGenerator() {
    }

    public static List<AffixInstance> generate(AffixConfig config, Set<String> itemTags,
                                               int itemLevel, RngStream rng, int count) {
        if (count <= 0) {
            return List.of();
        }
        List<AffixDefinition> eligible = new ArrayList<>();
        for (AffixDefinition def : config.definitions().values()) {
            if (def.minItemLevel() > itemLevel) {
                continue;
            }
            boolean tagOk = def.allowedTags().contains("all")
                    || def.allowedTags().stream().anyMatch(itemTags::contains);
            if (tagOk) {
                eligible.add(def);
            }
        }
        List<AffixInstance> result = new ArrayList<>();
        Set<String> usedIds = new HashSet<>();
        Set<String> usedGroups = new HashSet<>();
        int attempts = 0;
        while (result.size() < count && attempts < count * 8 + 8 && !eligible.isEmpty()) {
            attempts++;
            AffixDefinition def = weightedPick(eligible, rng);
            if (usedIds.contains(def.id())) {
                continue;
            }
            boolean conflict = def.conflictGroups().stream().anyMatch(usedGroups::contains);
            if (conflict) {
                continue;
            }
            AffixTier tier = pickTier(def, itemLevel);
            List<AffixStatValue> stats = new ArrayList<>();
            for (AffixStatRoll roll : tier.stats()) {
                double rolled = roll.min() + (roll.max() - roll.min()) * rng.nextDouble();
                rolled = Math.round(rolled * 100.0) / 100.0;
                stats.add(new AffixStatValue(roll.statKey(), roll.op(), roll.group(), rolled));
            }
            result.add(new AffixInstance(def.id(), def.name(), def.flavorText(), def.slot(),
                    tier.tier(), stats));
            usedIds.add(def.id());
            usedGroups.addAll(def.conflictGroups());
        }
        return List.copyOf(result);
    }

    private static AffixTier pickTier(AffixDefinition def, int itemLevel) {
        AffixTier chosen = def.tiers().get(0);
        for (AffixTier tier : def.tiers()) {
            if (tier.minItemLevel() <= itemLevel) {
                chosen = tier;
            }
        }
        return chosen;
    }

    private static AffixDefinition weightedPick(List<AffixDefinition> pool, RngStream rng) {
        int total = pool.stream().mapToInt(AffixDefinition::weight).sum();
        int roll = rng.nextInt(Math.max(1, total));
        int cumulative = 0;
        for (AffixDefinition def : pool) {
            cumulative += def.weight();
            if (roll < cumulative) {
                return def;
            }
        }
        return pool.get(pool.size() - 1);
    }
}
