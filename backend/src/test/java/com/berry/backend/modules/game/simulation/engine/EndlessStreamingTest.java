package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.map.GeneratedMap;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidChunkPayload;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndlessStreamingTest {

    private static final String USER_CODE = "user-endless-1";
    private static final SimulationSettings SETTINGS = new SimulationSettings(60, 3, 256);

    private GameRoom newEndlessRoom(String seed) {
        GeneratedMap map = TestGameConfig.mapGenerator().generate("factory", seed, MapGenerationMode.ENDLESS);
        return new GameRoom("room-endless", "raid-endless", "factory", MapGenerationMode.ENDLESS,
                seed, 600, TestGameConfig.snapshot(), SETTINGS, map);
    }

    @Test
    void playerNearRightEdge_extendsMapAndBroadcastsChunk() {
        GameRoom room = newEndlessRoom("endless-stream-seed");
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();

        int initialWidth = room.tileMap().width();
        int initialChunks = room.chunkPlacements().size();

        var player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        player.require(TransformComponent.class).setX(initialWidth * PhysicsConstants.TILE_SIZE - 100);

        room.tick();
        List<OutboundDelivery> deliveries = room.drainOutbound();
        assertTrue(room.tileMap().width() > initialWidth, "map width should extend");
        assertEquals(initialChunks + 1, room.chunkPlacements().size());
        OutboundDelivery chunkDelivery = deliveries.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_CHUNK.wire()))
                .findFirst().orElseThrow();
        RaidChunkPayload chunk = (RaidChunkPayload) chunkDelivery.frame().data();
        assertEquals(initialWidth, chunk.originTileX());
        assertTrue(chunk.widthTiles() > 0);
        assertFalse(chunk.rows().isEmpty());
        assertTrue(chunk.rows().get(0).length() == chunk.widthTiles());
        assertEquals(room.tileMap().width(), chunk.originTileX() + chunk.widthTiles());
    }

    @Test
    void endlessExtension_isDeterministicForSameSeed() {
        GameRoom a = newEndlessRoom("det-seed");
        GameRoom b = newEndlessRoom("det-seed");
        for (GameRoom room : List.of(a, b)) {
            room.submit(new GameCommand.JoinRoom(USER_CODE));
            room.tick();
            room.drainOutbound();
            var player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
            player.require(TransformComponent.class).setX(room.tileMap().width() * PhysicsConstants.TILE_SIZE - 100);
            room.tick();
            room.drainOutbound();
        }
        assertEquals(a.tileMap().width(), b.tileMap().width());
        assertEquals(a.chunkPlacements(), b.chunkPlacements());
        assertEquals(a.tileMap().layoutHash(), b.tileMap().layoutHash());
    }

    @Test
    void standardModeDoesNotExtend() {
        GeneratedMap map = TestGameConfig.mapGenerator().generate("factory", "standard-seed", MapGenerationMode.STANDARD);
        GameRoom room = new GameRoom("room-std", "raid-std", "factory", MapGenerationMode.STANDARD,
                "standard-seed", 600, TestGameConfig.snapshot(), SETTINGS, map);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();
        int initialWidth = room.tileMap().width();
        int initialChunks = room.chunkPlacements().size();
        var player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        player.require(TransformComponent.class).setX(initialWidth * PhysicsConstants.TILE_SIZE - 100);
        room.tick();
        assertEquals(initialWidth, room.tileMap().width());
        assertEquals(initialChunks, room.chunkPlacements().size());
    }
}
