package com.berry.backend.modules.game.simulation.affix;

import java.util.List;
import java.util.Set;

/**
 * 词条定义（数据驱动，可含正面/负面/烂梗双刃效果与风味文本）。
 */
public record AffixDefinition(
        String id,
        String name,
        String flavorText,
        AffixSlot slot,
        Set<String> allowedTags,
        Set<String> conflictGroups,
        int weight,
        int minItemLevel,
        List<AffixTier> tiers) {

    public AffixDefinition {
        allowedTags = Set.copyOf(allowedTags);
        conflictGroups = Set.copyOf(conflictGroups);
        tiers = List.copyOf(tiers);
        if (id == null || name == null || weight <= 0 || tiers.isEmpty()) {
            throw new IllegalArgumentException("Invalid affix definition");
        }
    }
}
