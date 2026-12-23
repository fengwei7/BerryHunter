package com.berry.backend.modules.game.simulation.map;

import java.util.List;
import java.util.Map;

/**
 * 地图模板配置：区块池、数量范围与角色权重。
 */
public record MapTemplateConfig(
        String code,
        int minChunks,
        int maxChunks,
        int heightTiles,
        int groundRow,
        double hiddenBranchChance,
        int endlessInitialChunks,
        Map<ChunkRole, List<ChunkTemplateConfig>> pools,
        Map<ChunkRole, Double> midRoleWeights) {

    public MapTemplateConfig {
        if (code == null || minChunks <= 0 || maxChunks < minChunks || heightTiles <= 0
                || groundRow <= 0 || groundRow >= heightTiles) {
            throw new IllegalArgumentException("Invalid map template");
        }
        if (pools == null || !pools.containsKey(ChunkRole.START) || !pools.containsKey(ChunkRole.END)) {
            throw new IllegalArgumentException("Map template requires start/end pools");
        }
        pools = Map.copyOf(pools);
        midRoleWeights = Map.copyOf(midRoleWeights);
    }

    public List<ChunkTemplateConfig> pool(ChunkRole role) {
        return pools.getOrDefault(role, List.of());
    }
}
