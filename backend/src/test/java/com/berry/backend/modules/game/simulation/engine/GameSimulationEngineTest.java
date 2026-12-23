package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameSimulationEngineTest {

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
    void soloRoomLifecycle_deliversToOutboundSinkAndCleansUp() {
        ManualScheduler scheduler = new ManualScheduler();
        List<OutboundDelivery> deliveries = new ArrayList<>();
        SimulationSettings settings = SimulationSettings.defaults();
        GameSimulationEngine engine = new GameSimulationEngine(scheduler, settings, deliveries::add);

        GameRoom room = engine.createSoloRoom("user-code-1", "factory",
                MapGenerationMode.STANDARD, "seed-1", 60, ConfigSnapshot.empty());
        assertEquals(1, engine.roomCount());
        scheduler.runAll();

        assertTrue(deliveries.stream().anyMatch(d -> d.userCode().equals("user-code-1")
                && d.frame().type().equals(GameMessageType.RAID_START.wire())));
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire())));

        // 重连已有房间：沿用原房间，重新下发 room.state / raid.start
        assertTrue(engine.reconnect("user-code-1"));
        scheduler.runAll();
        long startCount = deliveries.stream()
                .filter(d -> d.userCode().equals("user-code-1")
                        && d.frame().type().equals(GameMessageType.RAID_START.wire()))
                .count();
        assertEquals(2, startCount);
        assertTrue(deliveries.stream().anyMatch(d -> d.userCode().equals("user-code-1")
                && d.frame().type().equals(GameMessageType.ROOM_STATE.wire())));

        GameException duplicate = assertThrows(GameException.class, () ->
                engine.createSoloRoom("user-code-1", "factory", MapGenerationMode.STANDARD,
                        "seed-2", 60, ConfigSnapshot.empty()));
        assertEquals(GameErrorCode.RAID_IN_PROGRESS.getCode(), duplicate.getCode());

        assertTrue(engine.submit("user-code-1", new GameCommand.Extract("user-code-1", 1, "extract-default")));
        scheduler.runAll();
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_END.wire())));
        assertEquals(0, engine.roomCount());
        assertFalse(engine.submit("user-code-1", new GameCommand.Ack("user-code-1", 1)));
        assertFalse(engine.findRoomByUser("user-code-1").isPresent());
    }
}
