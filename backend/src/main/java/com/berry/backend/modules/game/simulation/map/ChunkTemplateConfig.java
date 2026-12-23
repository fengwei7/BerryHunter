package com.berry.backend.modules.game.simulation.map;

import com.berry.backend.modules.game.simulation.world.TileType;

import java.util.List;
import java.util.Set;

/**
 * 单个地图区块模板配置。
 */
public record ChunkTemplateConfig(
        String code,
        ChunkRole role,
        int widthTiles,
        int heightTiles,
        int weight,
        Set<PortSide> entries,
        Set<PortSide> exits,
        List<PlatformSpec> platforms,
        List<LadderSpec> ladders,
        List<LootAnchorSpec> lootAnchors,
        List<AiSpawnSpec> aiSpawns,
        double spawnOffsetTiles,
        double extractOffsetTiles) {

    public record PlatformSpec(int xTiles, int yTiles, int widthTiles, TileType type) {
    }

    public record LadderSpec(int xTiles, int yTiles, int heightTiles) {
    }

    public record LootAnchorSpec(String id, String containerType, double xTiles, double yTiles,
                                 String lootTableId) {
    }

    public record AiSpawnSpec(double xTiles, double yTiles) {
    }

    public ChunkTemplateConfig {
        entries = Set.copyOf(entries);
        exits = Set.copyOf(exits);
        platforms = List.copyOf(platforms);
        ladders = List.copyOf(ladders);
        lootAnchors = List.copyOf(lootAnchors);
        aiSpawns = List.copyOf(aiSpawns);
        if (code == null || role == null || widthTiles <= 0 || heightTiles <= 0 || weight <= 0) {
            throw new IllegalArgumentException("Invalid chunk template");
        }
    }
}
