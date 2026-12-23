package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.map.GeneratedMap;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.RoomEndedEvent;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 模拟引擎：房间注册表 + 调度编排，纯 Java 不依赖 Spring Web/MyBatis/Jackson。
 */
@Slf4j
public final class GameSimulationEngine implements AutoCloseable {

    private final RoomScheduler scheduler;
    private final SimulationSettings settings;
    private final Consumer<OutboundDelivery> outboundSink;
    private final MapGenerator mapGenerator;
    private final Consumer<RoomEndedEvent> roomEndedHandler;
    private final Map<String, GameRoom> roomsByCode = new ConcurrentHashMap<>();
    private final Map<String, String> roomCodeByUser = new ConcurrentHashMap<>();

    public GameSimulationEngine(RoomScheduler scheduler, SimulationSettings settings,
                                Consumer<OutboundDelivery> outboundSink) {
        this(scheduler, settings, outboundSink, MapGenerator.defaults(), event -> {
        });
    }

    public GameSimulationEngine(RoomScheduler scheduler, SimulationSettings settings,
                                Consumer<OutboundDelivery> outboundSink, MapGenerator mapGenerator) {
        this(scheduler, settings, outboundSink, mapGenerator, event -> {
        });
    }

    public GameSimulationEngine(RoomScheduler scheduler, SimulationSettings settings,
                                Consumer<OutboundDelivery> outboundSink, MapGenerator mapGenerator,
                                Consumer<RoomEndedEvent> roomEndedHandler) {
        this.scheduler = scheduler;
        this.settings = settings;
        this.outboundSink = outboundSink;
        this.mapGenerator = mapGenerator;
        this.roomEndedHandler = roomEndedHandler == null ? event -> {
        } : roomEndedHandler;
    }

    public GameRoom createSoloRoom(String userCode, String mapTemplateCode, MapGenerationMode mapMode,
                                   String mapSeed, int durationSeconds, ConfigSnapshot config) {
        String existingRoomCode = roomCodeByUser.get(userCode);
        if (existingRoomCode != null && roomsByCode.containsKey(existingRoomCode)) {
            throw new GameException(GameErrorCode.RAID_IN_PROGRESS);
        }
        String roomCode = "room-" + UUID.randomUUID();
        String raidCode = "raid-" + UUID.randomUUID();
        GeneratedMap generatedMap = mapGenerator.generate(mapTemplateCode, mapSeed, mapMode);
        GameRoom room = new GameRoom(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed,
                durationSeconds, config, settings, generatedMap);
        roomsByCode.put(roomCode, room);
        roomCodeByUser.put(userCode, roomCode);
        room.submit(new GameCommand.JoinRoom(userCode));
        scheduleRoom(room);
        return room;
    }

    public boolean submit(String userCode, GameCommand command) {
        String roomCode = roomCodeByUser.get(userCode);
        if (roomCode == null) {
            return false;
        }
        GameRoom room = roomsByCode.get(roomCode);
        if (room == null) {
            return false;
        }
        return room.submit(command);
    }

    public Optional<GameRoom> findRoomByUser(String userCode) {
        String roomCode = roomCodeByUser.get(userCode);
        if (roomCode == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(roomsByCode.get(roomCode));
    }

    public Optional<GameRoom> findRoomByCode(String roomCode) {
        return Optional.ofNullable(roomsByCode.get(roomCode));
    }

    public int roomCount() {
        return roomsByCode.size();
    }

    private void scheduleRoom(GameRoom room) {
        Runnable task = () -> {
            try {
                if (roomsByCode.get(room.roomCode()) != room) {
                    return;
                }
                room.tick();
                List<OutboundDelivery> deliveries = room.drainOutbound();
                for (OutboundDelivery delivery : deliveries) {
                    try {
                        outboundSink.accept(delivery);
                    } catch (Exception e) {
                        log.warn("Outbound delivery failed: room={}, user={}, type={}",
                                room.roomCode(), delivery.userCode(), delivery.frame().type(), e);
                    }
                }
                if (room.getState().isTerminal()) {
                    notifyEnded(room);
                    cleanup(room);
                }
            } catch (Exception e) {
                log.error("Simulation tick failed, isolating room={}", room.roomCode(), e);
                try {
                    room.endRaid(RaidStatus.ABORTED);
                    for (OutboundDelivery delivery : room.drainOutbound()) {
                        outboundSink.accept(delivery);
                    }
                } catch (Exception ignored) {
                    log.debug("Abort delivery failed: room={}", room.roomCode());
                } finally {
                    notifyEnded(room);
                    cleanup(room);
                }
            }
        };
        scheduler.schedule(room.roomCode(), task, 0L, settings.tickPeriodNanos());
    }

    private void notifyEnded(GameRoom room) {
        if (room.lastRoomEndedEvent() == null) {
            return;
        }
        try {
            roomEndedHandler.accept(room.lastRoomEndedEvent());
        } catch (Exception e) {
            log.error("Room ended handler failed: room={}, raidCode={}",
                    room.roomCode(), room.raidCode(), e);
        }
    }

    private void cleanup(GameRoom room) {
        scheduler.cancel(room.roomCode());
        roomsByCode.remove(room.roomCode(), room);
        for (PlayerSlot slot : room.players()) {
            roomCodeByUser.remove(slot.getUserCode(), room.roomCode());
        }
    }

    @Override
    public void close() {
        shutdown();
    }

    public void shutdown() {
        scheduler.shutdown();
        roomsByCode.clear();
        roomCodeByUser.clear();
    }
}
