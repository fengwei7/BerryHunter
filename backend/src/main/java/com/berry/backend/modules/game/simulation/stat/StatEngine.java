package com.berry.backend.modules.game.simulation.stat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 属性计算引擎：纯函数、确定性聚合顺序。
 * SET（最高优先级覆盖） -> ADD_FLAT -> 分组 ADD_PERCENT -> MULTIPLY -> MIN/MAX/CLAMP。
 */
public final class StatEngine {

    private StatEngine() {
    }

    public static StatSnapshot compute(Map<StatKey, Double> base, List<Modifier> modifiers) {
        EnumMap<StatKey, Double> result = new EnumMap<>(StatKey.class);
        Map<StatKey, List<Modifier>> grouped = new EnumMap<>(StatKey.class);
        if (modifiers != null) {
            for (Modifier modifier : modifiers) {
                if (modifier == null || modifier.statKey() == null) {
                    continue;
                }
                grouped.computeIfAbsent(modifier.statKey(), k -> new ArrayList<>()).add(modifier);
            }
        }
        for (StatKey key : StatKey.values()) {
            double value = base != null ? base.getOrDefault(key, 0.0) : 0.0;
            List<Modifier> list = grouped.get(key);
            if (list == null || list.isEmpty()) {
                result.put(key, value);
                continue;
            }
            List<Modifier> sorted = new ArrayList<>(list);
            sorted.sort(Comparator.comparingInt(Modifier::priority)
                    .thenComparing(m -> m.sourceId() == null ? "" : m.sourceId())
                    .thenComparingInt(m -> m.op().ordinal()));

            Modifier setModifier = null;
            double addFlat = 0.0;
            Map<String, Double> addPercentByGroup = new HashMap<>();
            List<Double> multipliers = new ArrayList<>();
            List<Modifier> bounds = new ArrayList<>();
            for (Modifier modifier : sorted) {
                switch (modifier.op()) {
                    case SET -> {
                        if (setModifier == null || modifier.priority() >= setModifier.priority()) {
                            setModifier = modifier;
                        }
                    }
                    case ADD_FLAT -> addFlat += modifier.value();
                    case ADD_PERCENT -> addPercentByGroup.merge(
                            modifier.group() == null ? Modifier.DEFAULT_GROUP : modifier.group(),
                            modifier.value(), Double::sum);
                    case MULTIPLY -> multipliers.add(modifier.value());
                    case MIN, MAX, CLAMP -> bounds.add(modifier);
                }
            }
            if (setModifier != null) {
                value = setModifier.value();
            } else {
                value += addFlat;
            }
            // 分组百分比：组内相加后乘入；按 group 名排序保证确定性
            List<String> percentGroups = new ArrayList<>(addPercentByGroup.keySet());
            percentGroups.sort(String::compareTo);
            for (String group : percentGroups) {
                value *= (1.0 + addPercentByGroup.get(group) / 100.0);
            }
            for (Double multiplier : multipliers) {
                value *= multiplier;
            }
            for (Modifier bound : bounds) {
                switch (bound.op()) {
                    case MIN -> value = Math.max(value, bound.value());
                    case MAX -> value = Math.min(value, bound.value());
                    case CLAMP -> value = Math.max(0.0, Math.min(value, bound.value()));
                    default -> {
                    }
                }
            }
            result.put(key, value);
        }
        return new StatSnapshot(result);
    }
}
