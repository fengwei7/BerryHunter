package com.berry.backend.modules.game.simulation.affix;

import com.berry.backend.modules.game.simulation.stat.ModifierOp;
import com.berry.backend.modules.game.simulation.stat.StatKey;

/**
 * 已掷出的词条属性值。
 */
public record AffixStatValue(StatKey statKey, ModifierOp op, String group, double value) {
}
