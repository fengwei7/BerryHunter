package com.berry.backend.modules.game.simulation.map;

import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.AiSpawnSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.LadderSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.LootAnchorSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.PlatformSpec;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.AiSpawnAnchor;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.LootAnchor;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.NavEdge;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.NavGraph;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.NavNode;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.PlacedChunk;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ChunkPlacement;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.random.RngStreams;
import com.berry.backend.modules.game.simulation.world.TileMap;
import com.berry.backend.modules.game.simulation.world.TileType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务端地图生成器：确定性区块拼接、锚点/导航图/合并 TileMap，支持标准与无尽模式。
 */
public final class MapGenerator {

    private static final double T = PhysicsConstants.TILE_SIZE;
    private static final int ENDLESS_CHECKPOINT_INTERVAL = 4;

    private final MapGenerationConfig config;

    public MapGenerator(MapGenerationConfig config) {
        this.config = config;
    }

    public static MapGenerator defaults() {
        return new MapGenerator(MapGenerationConfig.defaults());
    }

    public MapGenerationConfig config() {
        return config;
    }

    public GeneratedMap generate(String mapTemplateCode, String mapSeed, MapGenerationMode mode) {
        MapTemplateConfig template = config.template(mapTemplateCode);
        GeneratedMap map = mode == MapGenerationMode.ENDLESS
                ? generateEndless(template, mapSeed)
                : generateStandard(template, mapSeed);
        validate(map);
        return map;
    }

    private GeneratedMap generateStandard(MapTemplateConfig template, String mapSeed) {
        RngStreams rngStreams = new RngStreams(RngStreams.seedFromString(mapSeed));
        RngStream layout = rngStreams.stream("map.layout");
        int targetChunks = template.minChunks() + layout.nextInt(template.maxChunks() - template.minChunks() + 1);
        List<ChunkTemplateConfig> path = new ArrayList<>();
        path.add(weightedPick(template.pool(ChunkRole.START), layout));

        boolean includeHidden = layout.nextDouble() < template.hiddenBranchChance()
                && !template.pool(ChunkRole.HIDDEN).isEmpty()
                && targetChunks >= template.minChunks();
        int middleCount = targetChunks - 2 - (includeHidden ? 1 : 0);
        List<ChunkTemplateConfig> middle = new ArrayList<>();
        ChunkTemplateConfig previous = path.get(0);
        for (int i = 0; i < middleCount; i++) {
            ChunkRole role = pickMidRole(template, layout);
            ChunkTemplateConfig chunk = weightedPickDistinct(template.pool(role), layout, previous);
            middle.add(chunk);
            previous = chunk;
        }
        if (includeHidden) {
            ChunkTemplateConfig hidden = weightedPick(template.pool(ChunkRole.HIDDEN), layout);
            int insertAt = middle.isEmpty() ? 0 : layout.nextInt(middle.size() + 1);
            middle.add(insertAt, hidden);
        }
        path.addAll(middle);
        ChunkTemplateConfig end = weightedPick(template.pool(ChunkRole.END), layout);
        path.add(end);
        return build(template, MapGenerationMode.STANDARD, template.code(), mapSeed, path);
    }

    private GeneratedMap generateEndless(MapTemplateConfig template, String mapSeed) {
        int total = template.endlessInitialChunks();
        List<ChunkTemplateConfig> path = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            path.add(selectEndlessChunk(template, mapSeed, i));
        }
        return build(template, MapGenerationMode.ENDLESS, template.code(), mapSeed, path);
    }

    public ChunkTemplateConfig selectEndlessChunk(MapTemplateConfig template, String mapSeed, int chunkIndex) {
        RngStream stream = new RngStreams(RngStreams.seedFromString(mapSeed))
                .stream("map.endless." + chunkIndex);
        if (chunkIndex == 0) {
            return weightedPick(template.pool(ChunkRole.START), stream);
        }
        ChunkRole role = pickMidRole(template, stream);
        return weightedPick(template.pool(role), stream);
    }

    private ChunkRole pickMidRole(MapTemplateConfig template, RngStream rng) {
        Map<ChunkRole, Double> weights = template.midRoleWeights();
        double total = 0.0;
        for (Map.Entry<ChunkRole, Double> entry : weights.entrySet()) {
            if (!template.pool(entry.getKey()).isEmpty()) {
                total += entry.getValue();
            }
        }
        if (total <= 0.0) {
            throw new IllegalStateException("No middle chunk pools configured");
        }
        double roll = rng.nextDouble() * total;
        double cumulative = 0.0;
        ChunkRole last = null;
        for (Map.Entry<ChunkRole, Double> entry : weights.entrySet()) {
            if (template.pool(entry.getKey()).isEmpty()) {
                continue;
            }
            last = entry.getKey();
            cumulative += entry.getValue();
            if (roll < cumulative) {
                return entry.getKey();
            }
        }
        return last;
    }

    private ChunkTemplateConfig weightedPick(List<ChunkTemplateConfig> pool, RngStream rng) {
        if (pool == null || pool.isEmpty()) {
            throw new IllegalStateException("Empty chunk pool");
        }
        int totalWeight = pool.stream().mapToInt(ChunkTemplateConfig::weight).sum();
        int roll = rng.nextInt(Math.max(1, totalWeight));
        int cumulative = 0;
        for (ChunkTemplateConfig chunk : pool) {
            cumulative += chunk.weight();
            if (roll < cumulative) {
                return chunk;
            }
        }
        return pool.get(pool.size() - 1);
    }

    private ChunkTemplateConfig weightedPickDistinct(List<ChunkTemplateConfig> pool, RngStream rng,
                                                     ChunkTemplateConfig previous) {
        ChunkTemplateConfig picked = weightedPick(pool, rng);
        if (previous != null && picked.code().equals(previous.code()) && pool.size() > 1) {
            picked = weightedPick(pool, rng);
            if (picked.code().equals(previous.code())) {
                for (ChunkTemplateConfig candidate : pool) {
                    if (!candidate.code().equals(previous.code())) {
                        return candidate;
                    }
                }
            }
        }
        return picked;
    }

    private GeneratedMap build(MapTemplateConfig template, MapGenerationMode mode,
                               String templateCode, String mapSeed, List<ChunkTemplateConfig> path) {
        int totalWidthTiles = path.stream().mapToInt(ChunkTemplateConfig::widthTiles).sum();
        TileMap tileMap = new TileMap(totalWidthTiles, template.heightTiles());
        int groundRow = template.groundRow();
        for (int y = groundRow; y < template.heightTiles(); y++) {
            for (int x = 0; x < totalWidthTiles; x++) {
                tileMap.setTile(x, y, TileType.SOLID);
            }
        }

        List<PlacedChunk> placedChunks = new ArrayList<>();
        List<ChunkPlacement> chunkPlacements = new ArrayList<>();
        List<ExtractPointInfo> extractPoints = new ArrayList<>();
        List<LootAnchor> lootAnchors = new ArrayList<>();
        List<AiSpawnAnchor> aiSpawns = new ArrayList<>();
        List<NavNode> navNodes = new ArrayList<>();
        List<NavEdge> navEdges = new ArrayList<>();

        int offsetTiles = 0;
        int chunkIndex = 0;
        String previousExitNode = null;
        double groundY = groundRow * T - PhysicsConstants.PLAYER_HEIGHT * 0.5;
        for (ChunkTemplateConfig chunk : path) {
            int chunkOriginPx = (int) (offsetTiles * T);
            placedChunks.add(new PlacedChunk(chunk.code(), chunk.role(), offsetTiles, chunk.widthTiles()));
            chunkPlacements.add(new ChunkPlacement(chunk.code(), chunkOriginPx, 0));
            stampChunk(tileMap, chunk, offsetTiles, groundRow);

            for (LootAnchorSpec spec : chunk.lootAnchors()) {
                lootAnchors.add(new LootAnchor(
                        "loot-" + chunkIndex + "-" + spec.id(),
                        spec.containerType(),
                        spec.lootTableId(),
                        (offsetTiles + spec.xTiles()) * T,
                        spec.yTiles() * T,
                        chunk.code()));
            }
            for (AiSpawnSpec spec : chunk.aiSpawns()) {
                AiRank rank = (chunk.role() == ChunkRole.HIGH_VALUE || chunk.role() == ChunkRole.HIDDEN)
                        ? AiRank.RAIDER : AiRank.SCAV;
                aiSpawns.add(new AiSpawnAnchor(
                        (offsetTiles + spec.xTiles()) * T,
                        (spec.yTiles() + 1) * T - PhysicsConstants.PLAYER_HEIGHT,
                        chunk.code(),
                        rank));
            }

            String westNode = "chunk-" + chunkIndex + "-west";
            String eastNode = "chunk-" + chunkIndex + "-east";
            navNodes.add(new NavNode(westNode, offsetTiles * T + 8, groundY, "ground"));
            navNodes.add(new NavNode(eastNode, (offsetTiles + chunk.widthTiles()) * T - 8, groundY, "ground"));
            navEdges.add(new NavEdge(westNode, eastNode));
            if (previousExitNode != null) {
                navEdges.add(new NavEdge(previousExitNode, westNode));
            }
            previousExitNode = eastNode;

            int chunkStartTile = offsetTiles;
            int chunkEndTile = offsetTiles + chunk.widthTiles() - 1;
            boolean checkpoint = mode == MapGenerationMode.ENDLESS
                    && (chunkIndex > 0 && chunkIndex % ENDLESS_CHECKPOINT_INTERVAL == 0
                    || chunkIndex == path.size() - 1);
            if (mode == MapGenerationMode.STANDARD && chunk == path.get(path.size() - 1)) {
                double extractOffset = chunk.extractOffsetTiles() > 0
                        ? chunk.extractOffsetTiles() : chunk.widthTiles() - 3.0;
                int extractX = (int) ((offsetTiles + extractOffset) * T);
                int extractY = (int) (groundRow * T - PhysicsConstants.PLAYER_HEIGHT);
                tileMap.setExtractPoint(extractX, extractY);
                extractPoints.add(new ExtractPointInfo(GameDefaults.DEFAULT_EXTRACT_POINT_CODE,
                        extractX, extractY, "fixed"));
                addNavExtract(navNodes, navEdges, eastNode, "extract-main", extractX, extractY);
            } else if (checkpoint) {
                int extractX = (int) ((chunkEndTile - 1.5) * T);
                int extractY = (int) (groundRow * T - PhysicsConstants.PLAYER_HEIGHT);
                String code = "extract-ck-" + chunkIndex;
                extractPoints.add(new ExtractPointInfo(code, extractX, extractY, "checkpoint"));
                addNavExtract(navNodes, navEdges, eastNode, code, extractX, extractY);
                if (tileMap.extractPointX() == 0 && tileMap.extractPointY() == 0) {
                    tileMap.setExtractPoint(extractX, extractY);
                }
            }
            if (chunkIndex == 0 && !path.isEmpty()) {
                double spawnOffset = chunk.spawnOffsetTiles() > 0 ? chunk.spawnOffsetTiles() : 2.0;
                double spawnX = (offsetTiles + spawnOffset) * T;
                double spawnY = groundRow * T - PhysicsConstants.PLAYER_HEIGHT;
                tileMap.setSpawnPoint(spawnX, spawnY);
                String spawnNode = "spawn";
                navNodes.add(new NavNode(spawnNode, spawnX, groundY, "spawn"));
                navEdges.add(new NavEdge(spawnNode, "chunk-0-west"));
            }
            offsetTiles += chunk.widthTiles();
            chunkIndex++;
        }

        String layoutHash = computeLayoutHash(templateCode, mode, path, tileMap, extractPoints);
        return new GeneratedMap(templateCode, mapSeed, mode, layoutHash, List.copyOf(placedChunks),
                List.copyOf(chunkPlacements), List.copyOf(extractPoints), List.copyOf(lootAnchors),
                List.copyOf(aiSpawns), new NavGraph(List.copyOf(navNodes), List.copyOf(navEdges)), tileMap);
    }

    private void addNavExtract(List<NavNode> nodes, List<NavEdge> edges, String fromNode,
                               String code, double x, double y) {
        String nodeCode = "extract-" + code;
        nodes.add(new NavNode(nodeCode, x, y + PhysicsConstants.PLAYER_HEIGHT * 0.5, "extract"));
        edges.add(new NavEdge(fromNode, nodeCode));
    }

    private void stampChunk(TileMap tileMap, ChunkTemplateConfig chunk, int offsetTiles, int groundRow) {
        for (PlatformSpec platform : chunk.platforms()) {
            int startX = offsetTiles + platform.xTiles();
            int endX = Math.min(offsetTiles + chunk.widthTiles(), startX + platform.widthTiles());
            int y = platform.yTiles();
            for (int x = startX; x < endX; x++) {
                if (y >= 0 && y < groundRow) {
                    tileMap.setTile(x, y, platform.type());
                }
            }
        }
        for (LadderSpec ladder : chunk.ladders()) {
            int x = offsetTiles + ladder.xTiles();
            for (int y = ladder.yTiles(); y < ladder.yTiles() + ladder.heightTiles() && y < groundRow; y++) {
                if (x >= offsetTiles && x < offsetTiles + chunk.widthTiles() && y >= 0) {
                    tileMap.setTile(x, y, TileType.LADDER);
                }
            }
        }
    }

    private String computeLayoutHash(String templateCode, MapGenerationMode mode,
                                     List<ChunkTemplateConfig> path, TileMap tileMap,
                                     List<ExtractPointInfo> extractPoints) {
        long hash = 0xcbf29ce484222325L;
        hash = mixString(hash, templateCode);
        hash = mixString(hash, mode.wire());
        for (ChunkTemplateConfig chunk : path) {
            hash = mixString(hash, chunk.code());
        }
        hash = mixString(hash, tileMap.layoutHash());
        hash = mixLong(hash, Double.doubleToLongBits(tileMap.spawnX()));
        hash = mixLong(hash, Double.doubleToLongBits(tileMap.spawnY()));
        for (ExtractPointInfo extract : extractPoints) {
            hash = mixString(hash, extract.code());
            hash = mixLong(hash, extract.x());
            hash = mixLong(hash, extract.y());
        }
        return Long.toHexString(hash);
    }

    /**
     * 无尽模式追加一个区块到已有 TileMap 右侧。
     */
    public AppendedChunk appendEndlessChunk(TileMap tileMap, String templateCode, String mapSeed, int chunkIndex) {
        MapTemplateConfig template = config.template(templateCode);
        ChunkTemplateConfig chunk = selectEndlessChunk(template, mapSeed, chunkIndex);
        int offsetTiles = tileMap.width();
        int groundRow = template.groundRow();
        tileMap.extendWidth(chunk.widthTiles());
        for (int y = groundRow; y < tileMap.height(); y++) {
            for (int x = offsetTiles; x < offsetTiles + chunk.widthTiles(); x++) {
                tileMap.setTile(x, y, TileType.SOLID);
            }
        }
        stampChunk(tileMap, chunk, offsetTiles, groundRow);

        List<LootAnchor> loot = new ArrayList<>();
        List<AiSpawnAnchor> ai = new ArrayList<>();
        for (LootAnchorSpec spec : chunk.lootAnchors()) {
            loot.add(new LootAnchor("loot-" + chunkIndex + "-" + spec.id(), spec.containerType(),
                    spec.lootTableId(), (offsetTiles + spec.xTiles()) * T, spec.yTiles() * T, chunk.code()));
        }
        for (AiSpawnSpec spec : chunk.aiSpawns()) {
            AiRank rank = (chunk.role() == ChunkRole.HIGH_VALUE || chunk.role() == ChunkRole.HIDDEN)
                    ? AiRank.RAIDER : AiRank.SCAV;
            ai.add(new AiSpawnAnchor((offsetTiles + spec.xTiles()) * T,
                    (spec.yTiles() + 1) * T - PhysicsConstants.PLAYER_HEIGHT, chunk.code(), rank));
        }
        List<ExtractPointInfo> extracts = new ArrayList<>();
        boolean checkpoint = chunkIndex > 0 && chunkIndex % ENDLESS_CHECKPOINT_INTERVAL == 0;
        if (checkpoint) {
            int extractX = (int) ((offsetTiles + chunk.widthTiles() - 1.5) * T);
            int extractY = (int) (groundRow * T - PhysicsConstants.PLAYER_HEIGHT);
            extracts.add(new ExtractPointInfo("extract-ck-" + chunkIndex, extractX, extractY, "checkpoint"));
        }
        List<String> rows = new ArrayList<>(tileMap.height());
        for (int y = 0; y < tileMap.height(); y++) {
            StringBuilder row = new StringBuilder(chunk.widthTiles());
            for (int x = offsetTiles; x < offsetTiles + chunk.widthTiles(); x++) {
                row.append(tileMap.tileAt(x, y).code());
            }
            rows.add(row.toString());
        }
        return new AppendedChunk(new ChunkPlacement(chunk.code(), (int) (offsetTiles * T), 0),
                chunk.role(), offsetTiles, chunk.widthTiles(),
                List.copyOf(loot), List.copyOf(ai), List.copyOf(extracts), List.copyOf(rows));
    }

    public record AppendedChunk(ChunkPlacement placement, ChunkRole role, int originTileX, int widthTiles,
                                List<LootAnchor> lootAnchors, List<AiSpawnAnchor> aiSpawns,
                                List<ExtractPointInfo> extractPoints, List<String> rows) {
    }

    public void validate(GeneratedMap map) {
        MapTemplateConfig template = config.template(map.mapTemplateCode());
        if (map.chunks() == null || map.chunks().isEmpty()) {
            throw new IllegalStateException("Generated map has no chunks");
        }
        if (map.mode() == MapGenerationMode.STANDARD) {
            if (map.chunks().size() < template.minChunks() || map.chunks().size() > template.maxChunks()) {
                throw new IllegalStateException("Chunk count out of range: " + map.chunks().size());
            }
            if (map.chunks().get(0).role() != ChunkRole.START) {
                throw new IllegalStateException("Map must start with START chunk");
            }
            if (map.chunks().get(map.chunks().size() - 1).role() != ChunkRole.END) {
                throw new IllegalStateException("Map must end with END chunk");
            }
        } else {
            if (map.chunks().size() != template.endlessInitialChunks()) {
                throw new IllegalStateException("Unexpected endless initial chunk count");
            }
            if (map.chunks().get(0).role() != ChunkRole.START) {
                throw new IllegalStateException("Endless map must start with START chunk");
            }
        }

        int expectedWidth = 0;
        ChunkTemplateConfig previous = null;
        for (PlacedChunk placed : map.chunks()) {
            ChunkTemplateConfig chunk = findChunk(template, placed.chunkCode());
            if (chunk == null) {
                throw new IllegalStateException("Unknown chunk in map: " + placed.chunkCode());
            }
            if (placed.originTileX() != expectedWidth) {
                throw new IllegalStateException("Chunk origin mismatch");
            }
            if (previous != null && !(previous.exits().contains(PortSide.EAST)
                    && chunk.entries().contains(PortSide.WEST))) {
                throw new IllegalStateException("Chunk ports mismatch: " + previous.code() + " -> " + chunk.code());
            }
            expectedWidth += chunk.widthTiles();
            previous = chunk;
        }
        if (map.tileMap().width() != expectedWidth) {
            throw new IllegalStateException("TileMap width mismatch");
        }
        TileMap tileMap = map.tileMap();
        int spawnTileX = (int) Math.floor(tileMap.spawnX() / T);
        int spawnTileY = (int) Math.floor((tileMap.spawnY() + PhysicsConstants.PLAYER_HEIGHT + 1) / T);
        if (!tileMap.isSolid(spawnTileX, spawnTileY)) {
            throw new IllegalStateException("Spawn point not on solid ground");
        }
        if (map.extractPoints().isEmpty()) {
            throw new IllegalStateException("Map has no extract points");
        }
        for (ExtractPointInfo extract : map.extractPoints()) {
            int ex = (int) Math.floor(extract.x() / T);
            int ey = (int) Math.floor((extract.y() + PhysicsConstants.PLAYER_HEIGHT + 1) / T);
            if (!tileMap.isSolid(ex, ey)) {
                throw new IllegalStateException("Extract point not on solid ground: " + extract.code());
            }
        }
    }

    private ChunkTemplateConfig findChunk(MapTemplateConfig template, String code) {
        for (List<ChunkTemplateConfig> pool : template.pools().values()) {
            for (ChunkTemplateConfig chunk : pool) {
                if (chunk.code().equals(code)) {
                    return chunk;
                }
            }
        }
        return null;
    }

    private long mixString(long hash, String value) {
        if (value == null) {
            return mixLong(hash, 0);
        }
        for (int i = 0; i < value.length(); i++) {
            hash ^= value.charAt(i);
            hash *= 0x100000001b3L;
        }
        hash ^= value.length();
        hash *= 0x100000001b3L;
        return hash;
    }

    private long mixLong(long hash, long value) {
        for (int i = 0; i < 8; i++) {
            hash ^= (value >>> (i * 8)) & 0xffL;
            hash *= 0x100000001b3L;
        }
        return hash;
    }
}
