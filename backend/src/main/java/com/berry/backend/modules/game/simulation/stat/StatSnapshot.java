package com.berry.backend.modules.game.simulation.stat;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * 不可变属性计算快照。
 */
public final class StatSnapshot {

    private final Map<StatKey, Double> values;

    public StatSnapshot(Map<StatKey, Double> values) {
        EnumMap<StatKey, Double> copy = new EnumMap<>(StatKey.class);
        copy.putAll(values);
        this.values = Collections.unmodifiableMap(copy);
    }

    public double value(StatKey key) {
        return values.getOrDefault(key, 0.0);
    }

    public Map<StatKey, Double> values() {
        return values;
    }

    public static Map<StatKey, Double> defaultBase() {
        EnumMap<StatKey, Double> map = new EnumMap<>(StatKey.class);
        map.put(StatKey.MAX_HEALTH, 100.0);
        map.put(StatKey.WALK_SPEED, 180.0);
        map.put(StatKey.SPRINT_SPEED, 300.0);
        map.put(StatKey.CROUCH_SPEED, 90.0);
        map.put(StatKey.JUMP_SPEED, 430.0);
        map.put(StatKey.MOVE_SPEED_MULTIPLIER, 1.0);
        map.put(StatKey.DAMAGE_MULTIPLIER, 1.0);
        map.put(StatKey.LOOT_SPEED, 1.0);
        map.put(StatKey.CARRY_WEIGHT, 30.0);
        return Collections.unmodifiableMap(map);
    }
}
