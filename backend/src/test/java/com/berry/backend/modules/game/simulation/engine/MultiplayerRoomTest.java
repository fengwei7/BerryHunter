package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.component.ContainerComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.event.EntityKilledEvent;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.RoomEndedEvent;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiplayerRoomTest {

    private static final class ManualScheduler implements RoomScheduler {
        final Map<String, Runnable> tasks = new ConcurrentHashMap<>();
        @Override
        public void schedule(String roomCode, Runnable task, long initialDelayNanos, long periodNanos) {
            tasks.put(roomCode, task);
        }
        @Override
        public void cancel(String roomCode) {
            tasks.remove(roomCode);
        }
        @Override
        public void shutdown() {
            tasks.clear();
        }
        void runAll() {
            new ArrayList<>(tasks.values()).forEach(Runnable::run);
        }
    }

    @Test
    void lobbyJoinReadyStartsRaidForAllPlayers() {
        ManualScheduler scheduler = new ManualScheduler();
        List<OutboundDelivery> deliveries = new ArrayList<>();
        GameSimulationEngine engine = new GameSimulationEngine(scheduler, SimulationSettings.defaults(),
                deliveries::add, TestGameConfig.mapGenerator());
        GameRoom room = engine.createRoom("host", "factory", MapGenerationMode.STANDARD,
                "mp-seed", 600, TestGameConfig.snapshot(), 2);
        scheduler.runAll();
        assertEquals(RoomState.WAITING, room.getState());
        assertEquals(1, room.playerCount());
        assertTrue(deliveries.stream().anyMatch(d -> d.userCode().equals("host")
                && d.frame().type().equals(GameMessageType.ROOM_STATE.wire())));

        engine.joinLobby("guest", room.roomCode());
        scheduler.runAll();
        assertEquals(2, room.playerCount());
        assertTrue(deliveries.stream().anyMatch(d -> d.userCode().equals("guest")
                && d.frame().type().equals(GameMessageType.ROOM_STATE.wire())));

        GameException full = assertThrows(GameException.class, () -> engine.joinLobby("third", room.roomCode()));
        assertEquals(GameErrorCode.ROOM_FULL.getCode(), full.getCode());

        deliveries.clear();
        assertTrue(engine.submit("host", new GameCommand.ReadyRoom("host", true)));
        scheduler.runAll();
        assertEquals(RoomState.WAITING, room.getState());
        assertTrue(engine.submit("guest", new GameCommand.ReadyRoom("guest", true)));
        scheduler.runAll();
        assertEquals(RoomState.RUNNING, room.getState());
        assertEquals(2, room.world().entities().stream()
                .filter(e -> e.getType() == com.berry.backend.modules.game.simulation.world.EntityType.PLAYER)
                .count());
        assertTrue(deliveries.stream().filter(d -> d.frame().type().equals(GameMessageType.RAID_START.wire()))
                .anyMatch(d -> d.userCode().equals("host")));
        assertTrue(deliveries.stream().filter(d -> d.frame().type().equals(GameMessageType.RAID_START.wire()))
                .anyMatch(d -> d.userCode().equals("guest")));
        assertTrue(deliveries.stream().filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .anyMatch(d -> d.userCode().equals("guest")));
    }

    @Test
    void hostCanStartEarly() {
        ManualScheduler scheduler = new ManualScheduler();
        List<OutboundDelivery> deliveries = new ArrayList<>();
        GameSimulationEngine engine = new GameSimulationEngine(scheduler, SimulationSettings.defaults(),
                deliveries::add, TestGameConfig.mapGenerator());
        GameRoom room = engine.createRoom("host", "factory", MapGenerationMode.STANDARD,
                "mp-seed-2", 600, TestGameConfig.snapshot(), 3);
        scheduler.runAll();
        engine.joinLobby("guest", room.roomCode());
        scheduler.runAll();
        assertEquals(RoomState.WAITING, room.getState());
        assertTrue(engine.submit("host", new GameCommand.StartRaid("host")));
        scheduler.runAll();
        assertEquals(RoomState.RUNNING, room.getState());
        assertTrue(deliveries.stream().filter(d -> d.frame().type().equals(GameMessageType.RAID_START.wire()))
                .anyMatch(d -> d.userCode().equals("guest")));
    }

    @Test
    void matchmakingPairsPlayersIntoSameRoomAndCreatesNextWhenFull() {
        ManualScheduler scheduler = new ManualScheduler();
        List<OutboundDelivery> deliveries = new ArrayList<>();
        GameSimulationEngine engine = new GameSimulationEngine(scheduler, SimulationSettings.defaults(),
                deliveries::add, TestGameConfig.mapGenerator());
        GameRoom roomA = engine.matchOrCreateRoom("u1", "factory", MapGenerationMode.STANDARD,
                "match-seed", 600, TestGameConfig.snapshot(), 2);
        scheduler.runAll();
        GameRoom roomA2 = engine.matchOrCreateRoom("u2", "factory", MapGenerationMode.STANDARD,
                "match-seed-2", 600, TestGameConfig.snapshot(), 2);
        scheduler.runAll();
        assertEquals(roomA.roomCode(), roomA2.roomCode());
        assertEquals(2, roomA.playerCount());
        GameRoom roomB = engine.matchOrCreateRoom("u3", "factory", MapGenerationMode.STANDARD,
                "match-seed-3", 600, TestGameConfig.snapshot(), 2);
        scheduler.runAll();
        assertNotNull(roomB);
        assertTrue(!roomB.roomCode().equals(roomA.roomCode()));
        assertEquals(1, roomB.playerCount());
        assertEquals(2, engine.roomCount());
    }

    @Test
    void playerDeathSoloSettlesLeavesCorpseAndRoomContinuesForTeammate() {
        ManualScheduler scheduler = new ManualScheduler();
        List<OutboundDelivery> deliveries = new ArrayList<>();
        List<RoomEndedEvent> endedEvents = new ArrayList<>();
        GameSimulationEngine engine = new GameSimulationEngine(scheduler, SimulationSettings.defaults(),
                deliveries::add, TestGameConfig.mapGenerator(), endedEvents::add);
        GameRoom room = engine.createRoom("host", "factory", MapGenerationMode.STANDARD,
                "mp-death-seed", 600, TestGameConfig.snapshot(), 2);
        engine.joinLobby("guest", room.roomCode());
        scheduler.runAll();
        engine.submit("host", new GameCommand.ReadyRoom("host", true));
        engine.submit("guest", new GameCommand.ReadyRoom("guest", true));
        scheduler.runAll();
        assertEquals(RoomState.RUNNING, room.getState());

        SimEntity hostEntity = room.world().getById(room.findPlayer("host").getEntityId());
        hostEntity.require(HealthComponent.class).setCurrent(0);
        // 模拟战斗系统在击杀时发布死亡事件（尸体搜刮系统订阅该事件）
        room.events().publish(new EntityKilledEvent(null, hostEntity, "test"));
        scheduler.runAll();

        assertEquals(RoomState.RUNNING, room.getState());
        assertEquals(1, endedEvents.size());
        assertEquals("host", endedEvents.get(0).userCode());
        assertEquals("died", endedEvents.get(0).result().status());
        assertEquals(0, endedEvents.get(0).result().extractedItems().size());
        assertFalse(endedEvents.get(0).result().lostItems().isEmpty());
        assertTrue(deliveries.stream().anyMatch(d -> d.userCode().equals("host")
                && d.frame().type().equals(GameMessageType.RAID_END.wire())));
        ContainerComponent corpse = hostEntity.get(ContainerComponent.class);
        assertNotNull(corpse, "dead player should leave a corpse container");
        assertEquals("corpse", corpse.getContainerType());
        assertFalse(corpse.getItems().isEmpty());

        // 阵亡玩家离开房间后，尸体仍保留，且用户-房间映射释放
        engine.submit("host", new GameCommand.LeaveRoom("host"));
        scheduler.runAll();
        assertTrue(engine.findRoomByUser("host").isEmpty());
        assertNotNull(room.world().getById(hostEntity.getId()), "corpse must remain in world");
        assertNotNull(room.world().getById(hostEntity.getId()).get(ContainerComponent.class));

        // 队友撤离：只结算存活玩家，不再重复结算阵亡玩家
        engine.submit("guest", new GameCommand.Extract("guest", 1, "extract-default"));
        scheduler.runAll();
        assertEquals(RoomState.ENDED, room.getState());
        assertEquals(2, endedEvents.size());
        assertEquals("guest", endedEvents.get(1).userCode());
        assertEquals("extracted", endedEvents.get(1).result().status());
        assertEquals(0, engine.roomCount());
    }
}
