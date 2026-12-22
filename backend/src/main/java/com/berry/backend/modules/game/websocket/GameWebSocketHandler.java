package com.berry.backend.modules.game.websocket;

import com.berry.backend.common.infra.ws.WebSocketSessionManager;
import com.berry.backend.common.infra.ws.WsEnvelope;
import com.berry.backend.common.infra.ws.WsHandshakeInterceptor;
import com.berry.backend.common.infra.ws.WsTypeConstants;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Collections;

/**
 * 游戏战局 WS 入口：分发 ping / room.join / raid.input / raid.fire 等帧
 * <p>
 * MVP1 阶段仅支持单人模式，战局逻辑在服务端驱动，客户端上报输入后服务端广播状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionManager sessionManager;
    private final ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = (Long) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_ID);
        if (userId == null) {
            closeQuietly(session);
            return;
        }
        sessionManager.register(userId, session);
        log.debug("Game WS connected: user={}, session={}", userId, session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long userId = (Long) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_ID);
        if (userId == null) {
            closeQuietly(session);
            return;
        }
        sessionManager.touch(session);

        try {
            JsonNode root = objectMapper.readTree(message.getPayload());
            String type = root.path(WsEnvelope.FIELD_TYPE).asText("");
            JsonNode data = root.path(WsEnvelope.FIELD_DATA);

            switch (type) {
                case WsTypeConstants.PING:
                    sessionManager.sendToSession(session,
                            new WsEnvelope(WsTypeConstants.PONG, Collections.singletonMap("serverTime", System.currentTimeMillis())));
                    break;
                case GameTypeConstants.ROOM_JOIN:
                    handleRoomJoin(session, userId, data);
                    break;
                case GameTypeConstants.ROOM_READY:
                    handleRoomReady(session, userId, data);
                    break;
                case GameTypeConstants.ROOM_LEAVE:
                    handleRoomLeave(session, userId, data);
                    break;
                case GameTypeConstants.RAID_INPUT:
                    handleRaidInput(session, userId, data);
                    break;
                case GameTypeConstants.RAID_FIRE:
                    handleRaidFire(session, userId, data);
                    break;
                case GameTypeConstants.RAID_INTERACT:
                    handleRaidInteract(session, userId, data);
                    break;
                case GameTypeConstants.RAID_RELOAD:
                    handleRaidReload(session, userId, data);
                    break;
                case GameTypeConstants.RAID_EXTRACT:
                    handleRaidExtract(session, userId, data);
                    break;
                default:
                    log.warn("Unknown game WS frame type: {}", type);
            }
        } catch (Exception e) {
            log.warn("Game WS frame handle failed: user={}, payload={}", userId, message.getPayload(), e);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionManager.unregister(session);
        log.debug("Game WS closed: session={}", session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Game WS transport error: session={}, err={}", session.getId(), exception.getMessage());
        closeQuietly(session);
    }

    private void handleRoomJoin(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 创建单人房间，直接广播 room.state
        String roomId = GameTypeConstants.ROOM_ID_PREFIX_SOLO + userId;
        String mapId = data.path(GameTypeConstants.FIELD_MAP_ID).asText(GameTypeConstants.DEFAULT_MAP_ID);
        String mapSeed = data.path(GameTypeConstants.FIELD_MAP_SEED).asText(GameTypeConstants.DEFAULT_MAP_SEED);

        sessionManager.sendToSession(session, new WsEnvelope(GameTypeConstants.ROOM_STATE,
                Collections.singletonMap("roomId", roomId)));
        sessionManager.sendToSession(session, new WsEnvelope(GameTypeConstants.RAID_START,
                new RaidStartPayload(roomId, mapId, mapSeed, System.currentTimeMillis(), 1800)));
    }

    private void handleRoomReady(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 单人房间无需准备逻辑
    }

    private void handleRoomLeave(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 离开房间，直接关闭
        closeQuietly(session);
    }

    private void handleRaidInput(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 记录玩家输入，由服务端驱动物理和AI后广播状态
        // 暂不实现完整物理，仅回显确认
    }

    private void handleRaidFire(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 记录开火事件，服务端校验后广播命中结果
        // 暂不实现完整射线检测
    }

    private void handleRaidInteract(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 交互事件处理
    }

    private void handleRaidReload(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 换弹事件处理
    }

    private void handleRaidExtract(WebSocketSession session, Long userId, JsonNode data) {
        // MVP1: 撤离请求，广播战局结束
        String roomId = data.path(GameTypeConstants.FIELD_ROOM_ID).asText("");
        sessionManager.sendToSession(session, new WsEnvelope(GameTypeConstants.RAID_END,
                new RaidEndPayload(roomId, GameTypeConstants.RAID_STATUS_EXTRACTED, null)));
    }

    private void closeQuietly(WebSocketSession session) {
        try {
            session.close(CloseStatus.NORMAL);
        } catch (Exception e) {
            log.debug("Game WS close failed: {}", e.getMessage());
        } finally {
            sessionManager.unregister(session);
        }
    }

    /**
     * 战局开始 payload
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    public static class RaidStartPayload {
        private String roomId;
        private String mapId;
        private String mapSeed;
        private long startTime;
        private int duration;
    }

    /**
     * 战局结束 payload
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    public static class RaidEndPayload {
        private String roomId;
        private String status;
        private Object result;
    }
}
