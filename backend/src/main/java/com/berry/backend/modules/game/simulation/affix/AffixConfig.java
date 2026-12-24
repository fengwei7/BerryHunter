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

}
