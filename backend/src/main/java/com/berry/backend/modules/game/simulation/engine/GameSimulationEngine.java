package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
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
        return createSoloRoom(userCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config,
                PlayerLoadout.defaultTest());
    }

    public GameRoom createSoloRoom(String userCode, String mapTemplateCode, MapGenerationMode mapMode,
                                   String mapSeed, int durationSeconds, ConfigSnapshot config,
                                   PlayerLoadout loadout) {
        return createRoomInternal(userCode, mapTemplateCode, mapMode, mapSeed, durationSeconds,
                config, 1, true, loadout);
    }

    /**
     * 创建多人房间（WAITING 状态，等待其他玩家加入/准备；房主可 room.start 或全员 ready 开始）。
     */
    public GameRoom createRoom(String hostUserCode, String mapTemplateCode, MapGenerationMode mapMode,
                               String mapSeed, int durationSeconds, ConfigSnapshot config, int maxPlayers) {
        return createRoom(hostUserCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config,
                maxPlayers, PlayerLoadout.defaultTest());
    }

    public GameRoom createRoom(String hostUserCode, String mapTemplateCode, MapGenerationMode mapMode,
                               String mapSeed, int durationSeconds, ConfigSnapshot config, int maxPlayers,
                               PlayerLoadout loadout) {
        return createRoomInternal(hostUserCode, mapTemplateCode, mapMode, mapSeed, durationSeconds,
                config, Math.max(1, maxPlayers), false, loadout);
    }

    private synchronized GameRoom createRoomInternal(String hostUserCode, String mapTemplateCode,
                                        MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                                        ConfigSnapshot config, int maxPlayers, boolean autoStart,
                                        PlayerLoadout loadout) {
        PlayerLoadout actualLoadout = loadout == null ? PlayerLoadout.defaultTest() : loadout;
        String existingRoomCode = roomCodeByUser.get(hostUserCode);
        if (existingRoomCode != null && roomsByCode.containsKey(existingRoomCode)) {
            throw new GameException(GameErrorCode.RAID_IN_PROGRESS);
        }
        String roomCode = "room-" + UUID.randomUUID();
        String raidCode = "raid-" + UUID.randomUUID();
        GeneratedMap generatedMap = mapGenerator.generate(mapTemplateCode, mapSeed, mapMode);
        GameRoom room = new GameRoom(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed,
                durationSeconds, config, settings, generatedMap, maxPlayers);
        roomsByCode.put(roomCode, room);
        roomCodeByUser.put(hostUserCode, roomCode);
        room.submit(autoStart ? new GameCommand.JoinRoom(hostUserCode, actualLoadout)
                : new GameCommand.JoinLobby(hostUserCode, actualLoadout));
        scheduleRoom(room);
        return room;
    }

    /**
     * 重连已有房间：不创建新房间，向原房间投递 Reconnect，沿用原实体与战局进度。
     * 房间不存在或已结束时返回 false（调用方可走正常建房流程）。
     */
    public boolean reconnect(String userCode) {
        Optional<GameRoom> roomOptional = findRoomByUser(userCode);
        if (roomOptional.isEmpty()) {
            return false;
        }
        GameRoom room = roomOptional.get();
        if (room.getState().isTerminal()) {
            return false;
        }
        PlayerSlot slot = room.findPlayer(userCode);
        // 已阵亡/已结算玩家不再重连回原房间（让其走离开旧房间/新开一局的流程）
        if (slot != null && (slot.isDead() || slot.isSettled())) {
            return false;
        }
        return room.submit(new GameCommand.Reconnect(userCode));
    }

    public synchronized boolean joinLobby(String userCode, String roomCode) {
        return joinLobby(userCode, roomCode, PlayerLoadout.defaultTest());
    }

    public synchronized boolean joinLobby(String userCode, String roomCode, PlayerLoadout loadout) {
        GameRoom room = roomsByCode.get(roomCode);
        if (room == null) {
            throw new GameException(GameErrorCode.ROOM_NOT_FOUND);
        }
        if (room.getState() != RoomState.WAITING) {
            throw new GameException(GameErrorCode.ROOM_NOT_WAITING);
        }
        if (room.playerCount() >= room.maxPlayers()) {
            throw new GameException(GameErrorCode.ROOM_FULL);
        }
        String existing = roomCodeByUser.get(userCode);
        if (existing != null && roomsByCode.containsKey(existing) && !existing.equals(roomCode)) {
            throw new GameException(GameErrorCode.RAID_IN_PROGRESS);
        }
        roomCodeByUser.put(userCode, roomCode);
        room.submit(new GameCommand.JoinLobby(userCode,
                loadout == null ? PlayerLoadout.defaultTest() : loadout));
        return true;
    }

    /**
     * 匹配：加入已有未满的 WAITING 同模板房间，否则创建新房间并作为房主。
     */
    public synchronized GameRoom matchOrCreateRoom(String userCode, String mapTemplateCode, MapGenerationMode mapMode,
                                      String mapSeed, int durationSeconds, ConfigSnapshot config,
                                      int maxPlayers) {
        return matchOrCreateRoom(userCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config,
                maxPlayers, PlayerLoadout.defaultTest());
    }

    public synchronized GameRoom matchOrCreateRoom(String userCode, String mapTemplateCode, MapGenerationMode mapMode,
                                      String mapSeed, int durationSeconds, ConfigSnapshot config,
                                      int maxPlayers, PlayerLoadout loadout) {
        int capacity = Math.max(1, maxPlayers);
        String existingRoomCode = roomCodeByUser.get(userCode);
        if (existingRoomCode != null && roomsByCode.containsKey(existingRoomCode)) {
            throw new GameException(GameErrorCode.RAID_IN_PROGRESS);
        }
        List<GameRoom> candidates = roomsByCode.values().stream()
                .filter(r -> r.getState() == RoomState.WAITING
                        && r.mapTemplateCode().equals(mapTemplateCode)
                        && r.maxPlayers() == capacity
                        && r.playerCount() < r.maxPlayers())
                .sorted(java.util.Comparator.comparing(GameRoom::roomCode))
                .toList();
        if (!candidates.isEmpty()) {
            GameRoom room = candidates.get(0);
            joinLobby(userCode, room.roomCode(), loadout);
            return room;
        }
        return createRoom(userCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config,
                capacity, loadout);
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
                for (String released : room.drainReleasedUsers()) {
                    roomCodeByUser.remove(released, room.roomCode());
                }
                List<OutboundDelivery> deliveries = room.drainOutbound();
                for (OutboundDelivery delivery : deliveries) {
                    try {
                        outboundSink.accept(delivery);
                    } catch (Exception e) {
                        log.warn("Outbound delivery failed: room={}, user={}, type={}",
                                room.roomCode(), delivery.userCode(), delivery.frame().type(), e);
                    }
                }
                for (RoomEndedEvent endedEvent : room.drainEndedEvents()) {
                    notifyEnded(endedEvent);
                }
                if (room.getState().isTerminal()) {
                    cleanup(room);
                }
            } catch (Exception e) {
                log.error("Simulation tick failed, isolating room={}", room.roomCode(), e);
                try {
                    room.endRaid(RaidStatus.ABORTED);
                    for (OutboundDelivery delivery : room.drainOutbound()) {
                        outboundSink.accept(delivery);
                    }
                    for (RoomEndedEvent endedEvent : room.drainEndedEvents()) {
                        notifyEnded(endedEvent);
                    }
                } catch (Exception ignored) {
                    log.debug("Abort delivery failed: room={}", room.roomCode());
                } finally {
                    cleanup(room);
                }
            }
        };
        scheduler.schedule(room.roomCode(), task, 0L, settings.tickPeriodNanos());
    }

    private void notifyEnded(RoomEndedEvent event) {
        if (event == null) {
            return;
        }
        try {
            roomEndedHandler.accept(event);
        } catch (Exception e) {
            log.error("Room ended handler failed: room={}, raidCode={}, userCode={}",
                    event.roomCode(), event.raidCode(), event.userCode(), e);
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
