package com.berry.backend.modules.game.simulation.affix;

import java.util.List;

/**
 * 词条档位定义。
 */
public record AffixTier(int tier, int minItemLevel, List<AffixStatRoll> stats) {
    public AffixTier {
        stats = List.copyOf(stats);
    }
}
