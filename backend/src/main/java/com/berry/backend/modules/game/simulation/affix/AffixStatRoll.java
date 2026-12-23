package com.berry.backend.modules.game.simulation.affix;

import com.berry.backend.modules.game.simulation.stat.ModifierOp;
import com.berry.backend.modules.game.simulation.stat.StatKey;

/**
 * 词条单条属性掷骰定义。
 */
public record AffixStatRoll(StatKey statKey, ModifierOp op, String group, double min, double max) {
}
