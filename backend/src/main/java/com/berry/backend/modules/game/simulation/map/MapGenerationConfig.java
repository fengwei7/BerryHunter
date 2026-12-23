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

    public static MapGenerationConfig defaults() {
        MapTemplateConfig factory = factoryTemplate();
        Map<String, MapTemplateConfig> templates = new LinkedHashMap<>();
        templates.put(DEFAULT_TEMPLATE, factory);
        return new MapGenerationConfig(templates);
    }

    private static MapTemplateConfig factoryTemplate() {
        int h = 24;
        int ground = 18;
        List<ChunkTemplateConfig> startPool = List.of(
                chunk("start_gate_a", ChunkRole.START, 14, h, 10, 2.0, 0,
                        List.of(new PlatformSpec(6, 14, 4, TileType.SOLID)),
                        List.of(new LadderSpec(4, 12, 6)),
                        List.of(new LootAnchorSpec("loot-start-a", "drawer", 10, ground - 1, "common")),
                        List.of(new AiSpawnSpec(9, ground - 1))),
                chunk("start_gate_b", ChunkRole.START, 14, h, 10, 2.0, 0,
                        List.of(new PlatformSpec(5, 14, 4, TileType.SOLID),
                                new PlatformSpec(10, 13, 3, TileType.ONE_WAY)),
                        List.of(),
                        List.of(new LootAnchorSpec("loot-start-b", "crate", 11, ground - 1, "common")),
                        List.of(new AiSpawnSpec(10, ground - 1))));
        List<ChunkTemplateConfig> combatPool = List.of(
                chunk("factory_combat_a", ChunkRole.COMBAT, 16, h, 12, 0, 0,
                        List.of(new PlatformSpec(4, 14, 4, TileType.SOLID),
                                new PlatformSpec(9, 15, 4, TileType.ONE_WAY)),
                        List.of(new LadderSpec(12, 12, 6)),
                        List.of(new LootAnchorSpec("loot-combat-a", "weapon_box", 12, ground - 1, "military")),
                        List.of(new AiSpawnSpec(7, ground - 1), new AiSpawnSpec(13, ground - 1))),
                chunk("factory_combat_b", ChunkRole.COMBAT, 18, h, 10, 0, 0,
                        List.of(new PlatformSpec(3, 13, 5, TileType.SOLID),
                                new PlatformSpec(9, 11, 5, TileType.SOLID),
                                new PlatformSpec(14, 15, 3, TileType.ONE_WAY)),
                        List.of(new LadderSpec(8, 10, 8)),
                        List.of(new LootAnchorSpec("loot-combat-b", "locker", 14, ground - 1, "common")),
                        List.of(new AiSpawnSpec(6, ground - 1), new AiSpawnSpec(15, ground - 1))),
                chunk("factory_combat_c", ChunkRole.COMBAT, 16, h, 8, 0, 0,
                        List.of(new PlatformSpec(5, 14, 5, TileType.SOLID),
                                new PlatformSpec(11, 12, 4, TileType.SOLID)),
                        List.of(),
                        List.of(new LootAnchorSpec("loot-combat-c", "ammo_box", 12, ground - 1, "ammo")),
                        List.of(new AiSpawnSpec(8, ground - 1))));
        List<ChunkTemplateConfig> highValuePool = List.of(
                chunk("factory_vault_a", ChunkRole.HIGH_VALUE, 16, h, 10, 0, 0,
                        List.of(new PlatformSpec(5, 14, 6, TileType.SOLID),
                                new PlatformSpec(10, 11, 4, TileType.SOLID)),
                        List.of(new LadderSpec(4, 11, 7)),
                        List.of(new LootAnchorSpec("loot-vault-a1", "safe", 11, ground - 1, "rare"),
                                new LootAnchorSpec("loot-vault-a2", "weapon_box", 12, 12, "rare")),
                        List.of(new AiSpawnSpec(8, ground - 1), new AiSpawnSpec(13, ground - 1))));
        List<ChunkTemplateConfig> connectorPool = List.of(
                chunk("factory_corridor_a", ChunkRole.CONNECTOR, 12, h, 10, 0, 0,
                        List.of(new PlatformSpec(4, 15, 4, TileType.ONE_WAY)),
                        List.of(),
                        List.of(new LootAnchorSpec("loot-conn-a", "drawer", 7, ground - 1, "common")),
                        List.of(new AiSpawnSpec(6, ground - 1))),
                chunk("factory_corridor_b", ChunkRole.CONNECTOR, 12, h, 10, 0, 0,
                        List.of(new PlatformSpec(6, 14, 3, TileType.SOLID)),
                        List.of(),
                        List.of(new LootAnchorSpec("loot-conn-b", "crate", 8, ground - 1, "common")),
                        List.of(new AiSpawnSpec(5, ground - 1))));
        List<ChunkTemplateConfig> hiddenPool = List.of(
                chunk("factory_secret_a", ChunkRole.HIDDEN, 12, h, 10, 0, 0,
                        List.of(new PlatformSpec(2, 15, 3, TileType.SOLID),
                                new PlatformSpec(7, 14, 3, TileType.SOLID)),
                        List.of(),
                        List.of(new LootAnchorSpec("loot-secret-a1", "safe", 8, ground - 1, "rare")),
                        List.of(new AiSpawnSpec(6, ground - 1))));
        List<ChunkTemplateConfig> endPool = List.of(
                chunk("factory_exit_a", ChunkRole.END, 14, h, 10, 0, 11.0,
                        List.of(new PlatformSpec(4, 14, 4, TileType.SOLID)),
                        List.of(),
                        List.of(new LootAnchorSpec("loot-exit-a", "crate", 7, ground - 1, "common")),
                        List.of(new AiSpawnSpec(6, ground - 1))),
                chunk("factory_exit_b", ChunkRole.END, 14, h, 10, 0, 11.0,
                        List.of(new PlatformSpec(3, 14, 4, TileType.SOLID)),
                        List.of(new LadderSpec(9, 12, 6)),
                        List.of(new LootAnchorSpec("loot-exit-b", "drawer", 5, ground - 1, "common")),
                        List.of(new AiSpawnSpec(8, ground - 1))));

        Map<ChunkRole, List<ChunkTemplateConfig>> pools = new LinkedHashMap<>();
        pools.put(ChunkRole.START, startPool);
        pools.put(ChunkRole.COMBAT, combatPool);
        pools.put(ChunkRole.HIGH_VALUE, highValuePool);
        pools.put(ChunkRole.CONNECTOR, connectorPool);
        pools.put(ChunkRole.HIDDEN, hiddenPool);
        pools.put(ChunkRole.END, endPool);
        Map<ChunkRole, Double> midWeights = new LinkedHashMap<>();
        midWeights.put(ChunkRole.COMBAT, 0.55);
        midWeights.put(ChunkRole.HIGH_VALUE, 0.15);
        midWeights.put(ChunkRole.CONNECTOR, 0.30);
        return new MapTemplateConfig("factory", 8, 14, h, ground, 0.2, 8, pools, midWeights);
    }

    private static ChunkTemplateConfig chunk(String code, ChunkRole role, int width, int height,
                                             int weight, double spawnOffset, double extractOffset,
                                             List<PlatformSpec> platforms, List<LadderSpec> ladders,
                                             List<LootAnchorSpec> loot, List<AiSpawnSpec> ai) {
        return new ChunkTemplateConfig(code, role, width, height, weight,
                Set.of(PortSide.WEST, PortSide.EAST), Set.of(PortSide.WEST, PortSide.EAST),
                platforms, ladders, loot, ai, spawnOffset, extractOffset);
    }
}
