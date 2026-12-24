package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.PlayerSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEndPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidSnapshotPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidStartPayload;
import com.berry.backend.modules.game.simulation.protocol.InputKeys;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.PlayerState;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRoomSimulationTest {

    private static final String USER_CODE = "user-code-1";
    private static final SimulationSettings SETTINGS = new SimulationSettings(60, 3, 256);

    private GameRoom newRoom(String seed, int durationSeconds) {
        return new GameRoom("room-test-1", "raid-test-1", "test_arena",
                MapGenerationMode.STANDARD, seed, durationSeconds, TestGameConfig.snapshot(), SETTINGS);
    }

    private List<OutboundDelivery> drain(GameRoom room) {
        return room.drainOutbound();
    }

    private SimEntity playerEntity(GameRoom room) {
        PlayerSlot slot = room.findPlayer(USER_CODE);
        assertNotNull(slot);
        SimEntity entity = room.world().getById(slot.getEntityId());
        assertNotNull(entity);
        return entity;
    }

    @Test
    void join_emitsStartSnapshotAndRuns() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();

        assertEquals(RoomState.RUNNING, room.getState());
        assertEquals(1, room.players().size());
        List<OutboundDelivery> deliveries = drain(room);
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.ROOM_STATE.wire())));
        OutboundDelivery start = deliveries.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_START.wire()))
                .findFirst().orElseThrow();
        assertEquals(USER_CODE, start.userCode());
        RaidStartPayload startPayload = (RaidStartPayload) start.frame().data();
        assertEquals(60, startPayload.tickRate());
        assertEquals(3, startPayload.snapshotEveryTicks());
        assertEquals("test_arena", startPayload.mapTemplateCode());
        assertEquals(GameDefaults.PROTOCOL_VERSION, startPayload.protocolVersion());

        // tick 0 的快照在 join 同一 tick 内发出
        List<PlayerSnapshot> snapshots = snapshotPlayers(deliveries);
        assertEquals(1, snapshots.size());
        assertEquals(USER_CODE, snapshots.get(0).userCode());
    }

    private List<PlayerSnapshot> snapshotPlayers(List<OutboundDelivery> deliveries) {
        List<PlayerSnapshot> result = new ArrayList<>();
        for (OutboundDelivery delivery : deliveries) {
            if (delivery.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire())) {
                RaidSnapshotPayload payload = (RaidSnapshotPayload) delivery.frame().data();
                result.addAll(payload.players());
            }
        }
        return result;
    }

    @Test
    void snapshot_broadcastEveryThreeTicks() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        room.tick();
        room.tick();
        assertTrue(drain(room).stream().noneMatch(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire())));
        room.tick();
        assertTrue(drain(room).stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire())));
    }

    @Test
    void movement_right_acceleratesAndStaysGrounded() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        double startX = playerEntity(room).require(TransformComponent.class).getX();
        long seq = 1;
        for (int i = 0; i < 60; i++) {
            if (i == 0) {
                room.submit(new GameCommand.Input(USER_CODE, seq++, InputKeys.RIGHT, 0, 0, i));
            } else {
                room.submit(new GameCommand.Input(USER_CODE, seq++, InputKeys.RIGHT, 0, 0, i));
            }
            room.tick();
            drain(room);
        }
        TransformComponent transform = playerEntity(room).require(TransformComponent.class);
        VelocityComponent velocity = playerEntity(room).require(VelocityComponent.class);
        PlayerStateComponent state = playerEntity(room).require(PlayerStateComponent.class);
        assertTrue(transform.getX() > startX + 100, "player should move right");
        assertTrue(state.isOnGround());
        assertTrue(velocity.getVx() > 0);
        assertEquals(PhysicsConstants.WALK_SPEED, velocity.getVx(), 0.01);
    }

    @Test
    void movement_cannotPassSolidWall() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        SimEntity entity = playerEntity(room);
        double wallLeft = 35 * PhysicsConstants.TILE_SIZE;
        double maxX = wallLeft - PhysicsConstants.PLAYER_WIDTH;
        entity.require(TransformComponent.class).setX(maxX - 10);
        for (int i = 0; i < 60; i++) {
            room.submit(new GameCommand.Input(USER_CODE, i + 1L, InputKeys.RIGHT, 0, 0, i));
            room.tick();
            drain(room);
        }
        double x = entity.require(TransformComponent.class).getX();
        assertTrue(x <= maxX + 1e-4, "player must not cross wall, x=" + x);
        assertTrue(x >= maxX - 0.5, "player should reach wall edge, x=" + x);
    }

    @Test
    void jump_risesAndLands() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        SimEntity entity = playerEntity(room);
        double groundY = entity.require(TransformComponent.class).getY();
        room.submit(new GameCommand.Input(USER_CODE, 1, InputKeys.JUMP, 0, 0, 0));
        room.tick();
        drain(room);
        assertTrue(entity.require(TransformComponent.class).getY() < groundY);
        assertEquals(PlayerState.JUMP, entity.require(PlayerStateComponent.class).getState());
        for (int i = 0; i < 120; i++) {
            room.submit(new GameCommand.Input(USER_CODE, i + 2L, 0, 0, 0, i));
            room.tick();
            drain(room);
        }
        assertTrue(entity.require(PlayerStateComponent.class).isOnGround());
        assertEquals(groundY, entity.require(TransformComponent.class).getY(), 0.01);
    }

    @Test
    void oneWayPlatform_landsFromAbove() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        SimEntity entity = playerEntity(room);
        double platformTop = 15 * PhysicsConstants.TILE_SIZE;
        entity.require(TransformComponent.class).setX(5 * PhysicsConstants.TILE_SIZE + 4);
        entity.require(TransformComponent.class).setY(platformTop - PhysicsConstants.PLAYER_HEIGHT - 40);
        for (int i = 0; i < 120; i++) {
            room.tick();
            drain(room);
        }
        assertTrue(entity.require(PlayerStateComponent.class).isOnGround());
        assertEquals(platformTop - PhysicsConstants.PLAYER_HEIGHT,
                entity.require(TransformComponent.class).getY(), 0.01);
    }

    @Test
    void ladder_climbsUp() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        SimEntity entity = playerEntity(room);
        double ladderX = 4 * PhysicsConstants.TILE_SIZE + (PhysicsConstants.TILE_SIZE - PhysicsConstants.PLAYER_WIDTH) / 2;
        double startY = 16 * PhysicsConstants.TILE_SIZE - PhysicsConstants.PLAYER_HEIGHT;
        entity.require(TransformComponent.class).setX(ladderX);
        entity.require(TransformComponent.class).setY(startY);
        for (int i = 0; i < 30; i++) {
            room.submit(new GameCommand.Input(USER_CODE, i + 1L, InputKeys.UP, 0, 0, i));
            room.tick();
            drain(room);
        }
        assertEquals(PlayerState.LADDER, entity.require(PlayerStateComponent.class).getState());
        assertTrue(entity.require(TransformComponent.class).getY() < startY);
    }

    @Test
    void duplicateOrStaleSeq_isIgnored() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        room.submit(new GameCommand.Input(USER_CODE, 5, InputKeys.RIGHT, 0, 0, 0));
        room.tick();
        PlayerSlot slot = room.findPlayer(USER_CODE);
        assertEquals(5, slot.getLastProcessedSeq());
        room.submit(new GameCommand.Input(USER_CODE, 4, InputKeys.LEFT, 0, 0, 0));
        room.tick();
        assertEquals(5, slot.getLastProcessedSeq());
        assertEquals(InputKeys.RIGHT, playerEntity(room).require(com.berry.backend.modules.game.simulation.component.InputComponent.class).getKeys());
    }

    @Test
    void extract_endsRaidAndEmitsEndPayload() {
        GameRoom room = newRoom("seed-1", 60);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        room.submit(new GameCommand.Extract(USER_CODE, 1, "extract-default"));
        room.tick();
        assertEquals(RoomState.ENDED, room.getState());
        List<OutboundDelivery> deliveries = drain(room);
        OutboundDelivery end = deliveries.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_END.wire()))
                .findFirst().orElseThrow();
        RaidEndPayload payload = (RaidEndPayload) end.frame().data();
        assertEquals(RaidStatus.EXTRACTED.wire(), payload.status());
        assertEquals("raid-test-1", payload.raidCode());
        room.tick();
        assertTrue(room.drainOutbound().isEmpty());
    }

    @Test
    void timeout_endsRaidWithMissing() {
        GameRoom room = newRoom("seed-1", 1);
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        drain(room);
        for (int i = 0; i < 60; i++) {
            room.tick();
            drain(room);
        }
        assertEquals(RoomState.ENDED, room.getState());
    }

    @Test
    void deterministicReplay_producesSameStateHash() {
        GameRoom a = newRoom("same-seed", 60);
        GameRoom b = newRoom("same-seed", 60);
        List<GameRoom> rooms = List.of(a, b);
        for (GameRoom room : rooms) {
            room.submit(new GameCommand.JoinRoom(USER_CODE));
            room.tick();
            drain(room);
        }
        for (int i = 0; i < 120; i++) {
            int keys = i < 60 ? (InputKeys.RIGHT | (i % 2 == 0 ? InputKeys.SPRINT : 0) | (i == 10 ? InputKeys.JUMP : 0)) : InputKeys.LEFT;
            for (GameRoom room : rooms) {
                room.submit(new GameCommand.Input(USER_CODE, i + 1L, keys, 0.25, 1, i));
                room.tick();
                drain(room);
            }
        }
        assertEquals(a.stateHash(), b.stateHash());
        assertEquals(playerEntity(a).require(TransformComponent.class).getX(),
                playerEntity(b).require(TransformComponent.class).getX(), 0.0);
        assertFalse(a.stateHash().isBlank());
    }
}
