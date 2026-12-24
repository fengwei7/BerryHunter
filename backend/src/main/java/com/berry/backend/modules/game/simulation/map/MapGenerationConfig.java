package com.berry.backend.modules.game.simulation.map;

import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.AiSpawnSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.LadderSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.LootAnchorSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.PlatformSpec;
import com.berry.backend.modules.game.simulation.world.TileType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 地图生成配置（默认内置示例模板，后续由配置表加载）。
 */
public final class MapGenerationConfig {

    public static final String DEFAULT_TEMPLATE = "factory";

    private final Map<String, MapTemplateConfig> templates;

    public MapGenerationConfig(Map<String, MapTemplateConfig> templates) {
        this.templates = Map.copyOf(templates);
    }

    public MapTemplateConfig template(String code) {
        MapTemplateConfig template = templates.get(code);
        if (template == null) {
            throw new IllegalArgumentException("Unknown map template: " + code);
        }
        return template;
    }

    public boolean hasTemplate(String code) {
        return templates.containsKey(code);
    }

}
