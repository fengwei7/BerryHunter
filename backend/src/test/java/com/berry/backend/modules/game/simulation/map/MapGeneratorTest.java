package com.berry.backend.modules.game.simulation.map;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapGeneratorTest {

    private final MapGenerator generator = TestGameConfig.mapGenerator();

    @Test
    void standardMap_sameSeedDeterministic() {
        GeneratedMap a = generator.generate("factory", "seed-1", MapGenerationMode.STANDARD);
        GeneratedMap b = generator.generate("factory", "seed-1", MapGenerationMode.STANDARD);
        assertEquals(a.layoutHash(), b.layoutHash());
        assertEquals(a.chunkPlacements(), b.chunkPlacements());
        assertEquals(a.extractPoints(), b.extractPoints());
        assertEquals(a.lootAnchors(), b.lootAnchors());
        assertEquals(a.tileMap().layoutHash(), b.tileMap().layoutHash());
        assertEquals(a.tileMap().spawnX(), b.tileMap().spawnX());
        assertEquals(a.tileMap().spawnY(), b.tileMap().spawnY());
    }

    @Test
    void standardMap_differentSeedDiffers() {
        GeneratedMap a = generator.generate("factory", "seed-1", MapGenerationMode.STANDARD);
        GeneratedMap b = generator.generate("factory", "seed-2", MapGenerationMode.STANDARD);
        assertNotEquals(a.layoutHash(), b.layoutHash());
    }

    @Test
    void standardMap_validateAcrossManySeeds() {
        MapTemplateConfig template = generator.config().template("factory");
        for (int i = 0; i < 1000; i++) {
            GeneratedMap map = generator.generate("factory", "seed-" + i, MapGenerationMode.STANDARD);
            generator.validate(map);
            assertTrue(map.chunks().size() >= template.minChunks() && map.chunks().size() <= template.maxChunks());
            assertEquals(ChunkRole.START, map.chunks().get(0).role());
            assertEquals(ChunkRole.END, map.chunks().get(map.chunks().size() - 1).role());
            assertFalse(map.extractPoints().isEmpty());
            assertFalse(map.chunkPlacements().isEmpty());
            assertFalse(map.tileMap().layoutHash().isBlank());
        }
    }

    @Test
    void standardMap_portsAndGroundContinuity() {
        GeneratedMap map = generator.generate("factory", "port-check", MapGenerationMode.STANDARD);
        int offset = 0;
        for (GeneratedMap.PlacedChunk chunk : map.chunks()) {
            assertEquals(offset, chunk.originTileX());
            assertTrue(chunk.widthTiles() > 0);
            for (int x = chunk.originTileX(); x < chunk.originTileX() + chunk.widthTiles(); x++) {
                assertTrue(map.tileMap().isSolid(x, 18), "ground must be continuous at tile " + x);
            }
            offset += chunk.widthTiles();
        }
        assertEquals(offset, map.tileMap().width());
        assertFalse(map.navGraph().nodes().isEmpty());
        assertFalse(map.navGraph().edges().isEmpty());
    }

    @Test
    void hiddenBranchCanAppearDeterministically() {
        Set<String> layouts = new HashSet<>();
        boolean foundHidden = false;
        for (int i = 0; i < 100; i++) {
            GeneratedMap map = generator.generate("factory", "hidden-seed-" + i, MapGenerationMode.STANDARD);
            layouts.add(map.layoutHash());
            if (map.chunks().stream().anyMatch(c -> c.role() == ChunkRole.HIDDEN)) {
                foundHidden = true;
            }
        }
        assertTrue(layouts.size() > 10);
        assertTrue(foundHidden, "hidden chunk should appear across many seeds");
    }

    @Test
    void endlessMap_deterministicAndCheckpoints() {
        GeneratedMap a = generator.generate("factory", "endless-seed", MapGenerationMode.ENDLESS);
        GeneratedMap b = generator.generate("factory", "endless-seed", MapGenerationMode.ENDLESS);
        assertEquals(a.layoutHash(), b.layoutHash());
        assertEquals(a.chunks(), b.chunks());
        assertEquals(a.extractPoints(), b.extractPoints());
        assertTrue(a.chunks().size() >= 8);
        assertTrue(a.extractPoints().stream().anyMatch(e -> "checkpoint".equals(e.type())));

        MapTemplateConfig template = generator.config().template("factory");
        ChunkTemplateConfig c0a = generator.selectEndlessChunk(template, "endless-seed", 0);
        ChunkTemplateConfig c0b = generator.selectEndlessChunk(template, "endless-seed", 0);
        ChunkTemplateConfig c7 = generator.selectEndlessChunk(template, "endless-seed", 7);
        assertEquals(c0a.code(), c0b.code());
        assertEquals(ChunkRole.START, c0a.role());
        assertEquals(c7.code(), generator.selectEndlessChunk(template, "endless-seed", 7).code());
    }

    @Test
    void extractPointsHaveCheckpointCodes() {
        GeneratedMap map = generator.generate("factory", "extract-seed", MapGenerationMode.ENDLESS);
        Set<String> codes = new HashSet<>();
        for (ExtractPointInfo extract : map.extractPoints()) {
            assertTrue(codes.add(extract.code()), "extract codes must be unique");
            assertTrue(extract.code().startsWith("extract-ck-"));
        }
    }
}
