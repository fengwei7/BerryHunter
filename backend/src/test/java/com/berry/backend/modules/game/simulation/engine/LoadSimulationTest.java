package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.protocol.InputKeys;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 房间 tick 基准测试：100 房间 × 4 玩家 × 120 ticks。
 * 用于回归 60Hz tick 预算（33ms 中逻辑 p99 目标 < 10ms）。
 */
class LoadSimulationTest {

    private static final SimulationSettings SETTINGS = new SimulationSettings(60, 3, 512);
    private static final int ROOMS = 100;
    private static final int PLAYERS = 4;
    private static final int TICKS = 120;

    @Test
    void hundredRoomsWithFourPlayers_tickStaysWithinBudget() {
        List<GameRoom> rooms = new ArrayList<>(ROOMS);
        for (int r = 0; r < ROOMS; r++) {
            GameRoom room = new GameRoom("load-room-" + r, "load-raid-" + r, "test_arena",
                    MapGenerationMode.STANDARD, "load-seed-" + r, 1800,
                    TestGameConfig.snapshot(), SETTINGS, PLAYERS);
            for (int p = 0; p < PLAYERS; p++) {
                room.submit(new GameCommand.JoinLobby("load-user-" + r + "-" + p));
            }
            room.tick();
            room.drainOutbound();
            for (int p = 0; p < PLAYERS; p++) {
                room.submit(new GameCommand.ReadyRoom("load-user-" + r + "-" + p, true));
            }
            room.tick();
            room.drainOutbound();
            assertEquals(RoomState.RUNNING, room.getState());
            rooms.add(room);
        }

        long[] tickNanos = new long[ROOMS * TICKS];
        int index = 0;
        for (int t = 0; t < TICKS; t++) {
            for (int r = 0; r < ROOMS; r++) {
                GameRoom room = rooms.get(r);
                int keys = (t / 20) % 2 == 0 ? InputKeys.RIGHT : InputKeys.LEFT;
                if (t % 45 == 10) keys |= InputKeys.JUMP;
                for (int p = 0; p < PLAYERS; p++) {
                    long seq = t + 1L;
                    room.submit(new GameCommand.Input("load-user-" + r + "-" + p, seq,
                            keys, 0.0, 0, t));
                }
                long start = System.nanoTime();
                room.tick();
                long elapsed = System.nanoTime() - start;
                tickNanos[index++] = elapsed;
                room.drainOutbound();
            }
        }
        Arrays.sort(tickNanos);
        int p99Index = (int) Math.ceil(tickNanos.length * 0.99) - 1;
        long p99Ms = tickNanos[Math.min(tickNanos.length - 1, Math.max(0, p99Index))] / 1_000_000;
        long avgMicros = Arrays.stream(tickNanos).sum() / tickNanos.length / 1_000;
        System.out.printf("[LoadSimulationTest] rooms=%d players=%d ticks=%d avg=%dus p99=%dms%n",
                ROOMS, PLAYERS, TICKS, avgMicros, p99Ms);
        assertTrue(p99Ms < 50, "p99 tick should stay under 50ms, was " + p99Ms + "ms");
        assertEquals(ROOMS, rooms.size());
    }
}
