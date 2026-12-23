package com.berry.backend.modules.game.simulation.map;

import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ChunkPlacement;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.world.TileMap;

import java.util.List;

/**
 * 服务端生成的地图结果（布局/锚点/导航图/合并后的 TileMap）。
 */
public record GeneratedMap(
        String mapTemplateCode,
        String mapSeed,
        MapGenerationMode mode,
        String layoutHash,
        List<PlacedChunk> chunks,
        List<ChunkPlacement> chunkPlacements,
        List<ExtractPointInfo> extractPoints,
        List<LootAnchor> lootAnchors,
        List<AiSpawnAnchor> aiSpawns,
        NavGraph navGraph,
        TileMap tileMap) {

    public record PlacedChunk(String chunkCode, ChunkRole role, int originTileX, int widthTiles) {
    }

    public record LootAnchor(String code, String containerType, String lootTableId,
                             double x, double y, String chunkCode) {
    }

    public record AiSpawnAnchor(double x, double y, String chunkCode, AiRank rank) {
    }

    public record NavNode(String code, double x, double y, String kind) {
    }

    public record NavEdge(String from, String to) {
    }

    public record NavGraph(List<NavNode> nodes, List<NavEdge> edges) {
    }
}
