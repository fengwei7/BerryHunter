package com.berry.backend.modules.game.service.impl;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.infra.ws.WebSocketSessionManager;
import com.berry.backend.common.infra.ws.WsEnvelope;
import com.berry.backend.common.infra.ws.WsTypeConstants;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.service.GameConfigService;
import com.berry.backend.modules.game.service.GameRaidService;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.engine.GameSimulationEngine;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GameFields;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ErrorPayload;
import com.berry.backend.modules.game.simulation.protocol.InteractAction;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.websocket.GameFrame;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * 游戏战局服务实现：解析客户端帧为模拟命令，转发到纯 Java 模拟引擎，并统一发送错误帧。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameRaidServiceImpl implements GameRaidService {

    /** 断线后保留原房间等待重连的宽限期（秒） */
    private static final long RECONNECT_GRACE_SECONDS = 30L;

    private final WebSocketSessionManager sessionManager;
    private final GameSimulationEngine simulationEngine;
    private final GameConfigService gameConfigService;
    private final GameSaveService gameSaveService;

    private final ScheduledExecutorService disconnectScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "berry-raid-disconnect-grace");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, ScheduledFuture<?>> pendingLeaves = new ConcurrentHashMap<>();

    @PreDestroy
    public void shutdownDisconnectScheduler() {
        disconnectScheduler.shutdownNow();
    }

    @Override
    public void handleFrame(Long userId, String userCode, String sessionId, GameFrame frame) {
        Optional<GameMessageType> optionalType = GameMessageType.fromWire(frame.type());
        if (optionalType.isEmpty()) {
            sendError(userCode, GameErrorCode.WS_UNKNOWN_MESSAGE);
            return;
        }
        try {
            GameMessageType type = optionalType.get();
            JsonNode data = frame.data();
            switch (type) {
                case ROOM_JOIN -> handleJoin(userId, userCode, data);
                case ROOM_MATCH -> handleMatch(userId, userCode, data);
                case ROOM_START -> submitOrError(userCode, new GameCommand.StartRaid(userCode));
                case ROOM_LEAVE -> submitOrError(userCode, new GameCommand.LeaveRoom(userCode));
                case ROOM_READY -> submitOrError(userCode,
                        new GameCommand.ReadyRoom(userCode, readBoolean(data, GameFields.READY, false)));
                case RAID_INPUT -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    int keys = readInt(data, GameFields.KEYS, 0);
                    double mouseAngle = readDoubleRequired(data, GameFields.MOUSE_ANGLE);
                    int mouseButtons = readInt(data, GameFields.MOUSE_BUTTONS, 0);
                    int clientTick = readInt(data, GameFields.CLIENT_TICK, 0);
                    submitOrError(userCode, new GameCommand.Input(userCode, seq, keys, mouseAngle, mouseButtons, clientTick));
                }
                case RAID_FIRE -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    int weaponSlot = readInt(data, GameFields.WEAPON_SLOT, 0);
                    double aimAngle = readDoubleRequired(data, GameFields.AIM_ANGLE);
                    submitOrError(userCode, new GameCommand.Fire(userCode, seq, weaponSlot, aimAngle));
                }
                case RAID_RELOAD -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    int weaponSlot = readInt(data, GameFields.WEAPON_SLOT, 0);
                    submitOrError(userCode, new GameCommand.Reload(userCode, seq, weaponSlot));
                }
                case RAID_INTERACT -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    String actionWire = readTextRequired(data, GameFields.ACTION);
                    InteractAction action = InteractAction.fromWire(actionWire)
                            .orElseThrow(() -> new IllegalArgumentException("invalid interact action"));
                    String targetCode = readText(data, GameFields.TARGET_CODE);
                    submitOrError(userCode, new GameCommand.Interact(userCode, seq, targetCode, action));
                }
                case RAID_EXTRACT -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    String extractCode = readTextOrDefault(data, GameFields.EXTRACT_POINT_CODE,
                            GameDefaults.DEFAULT_EXTRACT_POINT_CODE);
                    submitOrError(userCode, new GameCommand.Extract(userCode, seq, extractCode));
                }
                case RAID_SWITCH -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    int slot = readInt(data, GameFields.SLOT, 0);
                    submitOrError(userCode, new GameCommand.SwitchSlot(userCode, seq, slot));
                }
                case RAID_SELECT_AMMO -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    int weaponSlot = readInt(data, GameFields.WEAPON_SLOT, 0);
                    String ammoId = readTextRequired(data, GameFields.AMMO_ID);
                    submitOrError(userCode, new GameCommand.SelectAmmo(userCode, seq, weaponSlot, ammoId));
                }
                case RAID_USE_ITEM -> {
                    long seq = readLongRequired(data, GameFields.SEQ);
                    int slot = readInt(data, GameFields.SLOT, 0);
                    String targetCode = readText(data, GameFields.TARGET_CODE);
                    submitOrError(userCode, new GameCommand.UseItem(userCode, seq, slot, targetCode));
                }
                case RAID_ACK -> submitOrError(userCode,
                        new GameCommand.Ack(userCode, readLong(data, GameFields.LAST_EVENT_CODE, 0L)));
                default -> throw new IllegalArgumentException("unsupported client message type");
            }
        } catch (BusinessException e) {
            sendError(userCode, e.getCode(), e.getMessage());
        } catch (IllegalArgumentException e) {
            log.debug("Invalid game frame: userCode={}, type={}, reason={}", userCode, frame.type(), e.getMessage());
            sendError(userCode, GameErrorCode.WS_INVALID_INPUT);
        } catch (Exception e) {
            log.error("Game frame handling failed: userCode={}, type={}", userCode, frame.type(), e);
            sendError(userCode, GameErrorCode.WS_SIMULATION_ERROR);
        }
    }

    @Override
    public void handleDisconnect(Long userId, String userCode, String sessionId) {
        if (sessionManager.getSessionCount(userId) > 0) {
            return;
        }
        // 不立即销毁房间：给网络重连/刷新留宽限时间，期间重连可回到同一战局
        cancelPendingLeave(userCode);
        ScheduledFuture<?> future = disconnectScheduler.schedule(() -> {
            pendingLeaves.remove(userCode);
            simulationEngine.findRoomByUser(userCode).ifPresent(room ->
                    simulationEngine.submit(userCode, new GameCommand.LeaveRoom(userCode)));
        }, RECONNECT_GRACE_SECONDS, TimeUnit.SECONDS);
        pendingLeaves.put(userCode, future);
    }

    @Override
    public void handleSessionConnected(Long userId, String userCode, String sessionId) {
        cancelPendingLeave(userCode);
    }

    private void cancelPendingLeave(String userCode) {
        ScheduledFuture<?> pending = pendingLeaves.remove(userCode);
        if (pending != null) {
            pending.cancel(false);
        }
    }

    private void handleJoin(Long userId, String userCode, JsonNode data) {
        cancelPendingLeave(userCode);
        if (simulationEngine.reconnect(userCode)) {
            return;
        }
        PlayerLoadout loadout = requireDeploymentLoadout(userId);
        String roomCode = readText(data, GameFields.ROOM_CODE);
        if (roomCode != null && !roomCode.isBlank()) {
            try {
                simulationEngine.joinLobby(userCode, roomCode, loadout);
            } catch (GameException e) {
                leaveStaleRoomOnConflict(userCode, e);
                throw e;
            }
            return;
        }
        String templateCode = readTextOrDefault(data, GameFields.MAP_TEMPLATE_CODE,
                GameDefaults.DEFAULT_MAP_TEMPLATE_CODE);
        String mode = readTextOrDefault(data, GameFields.MODE, GameDefaults.DEFAULT_ROOM_MODE);
        boolean multiplayer = GameDefaults.MULTIPLAYER_ROOM_MODE.equalsIgnoreCase(mode);
        if (!multiplayer && !GameDefaults.DEFAULT_ROOM_MODE.equalsIgnoreCase(mode)) {
            throw new IllegalArgumentException("unsupported room mode");
        }
        MapGenerationMode mapMode = readMapMode(data);
        String mapSeed = readMapSeed(data);
        int durationSeconds = readDuration(data);
        ConfigSnapshot snapshot = gameConfigService.loadSnapshot();
        if (multiplayer) {
            int maxPlayers = readInt(data, GameFields.MAX_PLAYERS,
                    GameDefaults.DEFAULT_MULTIPLAYER_MAX_PLAYERS);
            if (maxPlayers <= 0) {
                throw new IllegalArgumentException("maxPlayers must be positive");
            }
            try {
                simulationEngine.createRoom(userCode, templateCode, mapMode, mapSeed, durationSeconds,
                        snapshot, maxPlayers, loadout);
            } catch (GameException e) {
                leaveStaleRoomOnConflict(userCode, e);
                throw e;
            }
        } else {
            try {
                simulationEngine.createSoloRoom(userCode, templateCode, mapMode, mapSeed, durationSeconds,
                        snapshot, loadout);
            } catch (GameException e) {
                leaveStaleRoomOnConflict(userCode, e);
                throw e;
            }
        }
    }

    private void handleMatch(Long userId, String userCode, JsonNode data) {
        cancelPendingLeave(userCode);
        if (simulationEngine.reconnect(userCode)) {
            return;
        }
        PlayerLoadout loadout = requireDeploymentLoadout(userId);
        String templateCode = readTextOrDefault(data, GameFields.MAP_TEMPLATE_CODE,
                GameDefaults.DEFAULT_MAP_TEMPLATE_CODE);
        MapGenerationMode mapMode = readMapMode(data);
        String mapSeed = readMapSeed(data);
        int durationSeconds = readDuration(data);
        int maxPlayers = readInt(data, GameFields.MAX_PLAYERS,
                GameDefaults.DEFAULT_MULTIPLAYER_MAX_PLAYERS);
        if (maxPlayers <= 0) {
            throw new IllegalArgumentException("maxPlayers must be positive");
        }
        ConfigSnapshot snapshot = gameConfigService.loadSnapshot();
        try {
            simulationEngine.matchOrCreateRoom(userCode, templateCode, mapMode, mapSeed,
                    durationSeconds, snapshot, maxPlayers, loadout);
        } catch (GameException e) {
            leaveStaleRoomOnConflict(userCode, e);
            throw e;
        }
    }

    /**
     * 新连接尝试加入时如果旧房间还没清理（例如刷新/快速重连导致的会话竞态），
     * 主动向旧房间投递离开命令，让下一次重试可以成功创建/匹配新房间。
     */
    private void leaveStaleRoomOnConflict(String userCode, GameException e) {
        if (e.getCode() != GameErrorCode.RAID_IN_PROGRESS.getCode()) {
            return;
        }
        simulationEngine.findRoomByUser(userCode).ifPresent(room ->
                simulationEngine.submit(userCode, new GameCommand.LeaveRoom(userCode)));
    }

    private PlayerLoadout requireDeploymentLoadout(Long userId) {
        PlayerLoadout loadout = gameSaveService.loadDeploymentLoadout(userId);
        if (loadout == null || loadout.weapons().isEmpty()) {
            throw new GameException(GameErrorCode.NO_WEAPON);
        }
        return loadout;
    }

    private MapGenerationMode readMapMode(JsonNode data) {
        String wire = readText(data, GameFields.MAP_MODE);
        if (wire == null || wire.isBlank()) {
            return MapGenerationMode.STANDARD;
        }
        return MapGenerationMode.fromWire(wire)
                .orElseThrow(() -> new IllegalArgumentException("invalid map mode"));
    }

    private String readMapSeed(JsonNode data) {
        String mapSeed = readText(data, GameFields.MAP_SEED);
        if (mapSeed == null || mapSeed.isBlank()) {
            mapSeed = Long.toUnsignedString(ThreadLocalRandom.current().nextLong());
        }
        return mapSeed;
    }

    private int readDuration(JsonNode data) {
        int durationSeconds = readInt(data, GameFields.DURATION_SECONDS,
                GameDefaults.DEFAULT_RAID_DURATION_SECONDS);
        if (durationSeconds <= 0) {
            throw new IllegalArgumentException("durationSeconds must be positive");
        }
        return durationSeconds;
    }

    private void submitOrError(String userCode, GameCommand command) {
        if (!simulationEngine.submit(userCode, command)) {
            sendError(userCode, GameErrorCode.WS_NOT_IN_ROOM);
        }
    }

    private void sendError(String userCode, GameErrorCode errorCode) {
        sendError(userCode, errorCode.getCode(), errorCode.getMessage());
    }

    private void sendError(String userCode, int code, String message) {
        sessionManager.sendToUserCode(userCode,
                new WsEnvelope(WsTypeConstants.ERROR, new ErrorPayload(code, message)));
    }

    private String readText(JsonNode data, String field) {
        JsonNode node = data.path(field);
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        return node.asText();
    }

    private String readTextRequired(JsonNode data, String field) {
        String text = readText(data, field);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("missing field: " + field);
        }
        return text;
    }

    private String readTextOrDefault(JsonNode data, String field, String defaultValue) {
        String text = readText(data, field);
        return text == null || text.isBlank() ? defaultValue : text;
    }

    private long readLong(JsonNode data, String field, long defaultValue) {
        JsonNode node = data.path(field);
        if (node.isMissingNode() || node.isNull()) {
            return defaultValue;
        }
        if (!node.isNumber()) {
            throw new IllegalArgumentException("field must be number: " + field);
        }
        return node.asLong();
    }

    private long readLongRequired(JsonNode data, String field) {
        JsonNode node = data.path(field);
        if (node.isMissingNode() || node.isNull() || !node.isNumber()) {
            throw new IllegalArgumentException("missing or invalid number field: " + field);
        }
        return node.asLong();
    }

    private int readInt(JsonNode data, String field, int defaultValue) {
        return (int) readLong(data, field, defaultValue);
    }

    private double readDoubleRequired(JsonNode data, String field) {
        JsonNode node = data.path(field);
        if (node.isMissingNode() || node.isNull() || !node.isNumber()) {
            throw new IllegalArgumentException("missing or invalid number field: " + field);
        }
        double value = node.asDouble();
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("non-finite number field: " + field);
        }
        return value;
    }

    private boolean readBoolean(JsonNode data, String field, boolean defaultValue) {
        JsonNode node = data.path(field);
        if (node.isMissingNode() || node.isNull()) {
            return defaultValue;
        }
        if (!node.isBoolean()) {
            throw new IllegalArgumentException("field must be boolean: " + field);
        }
        return node.asBoolean();
    }
}
