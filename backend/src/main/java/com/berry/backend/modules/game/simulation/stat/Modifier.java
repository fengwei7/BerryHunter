package com.berry.backend.modules.game.simulation.stat;

/**
 * 属性修正器：由装备/词条/状态/狗牌等来源产生，由 StatEngine 按确定性顺序聚合。
 */
public record Modifier(
        String sourceId,
        StatKey statKey,
        ModifierOp op,
        String group,
        double value,
        int priority) {

    public static final String DEFAULT_GROUP = "default";

    public Modifier(String sourceId, StatKey statKey, ModifierOp op, double value) {
        this(sourceId, statKey, op, DEFAULT_GROUP, value, 0);
    }
}
