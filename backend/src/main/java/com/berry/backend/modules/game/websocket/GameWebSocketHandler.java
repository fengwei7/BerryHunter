package com.berry.backend.modules.game.websocket;

import com.berry.backend.common.infra.ws.WebSocketSessionManager;
import com.berry.backend.common.infra.ws.WsEnvelope;
import com.berry.backend.common.infra.ws.WsHandshakeInterceptor;
import com.berry.backend.common.infra.ws.WsTypeConstants;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.service.GameRaidService;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ErrorPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.PongPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * 游戏战局 WS 入口：只做鉴权上下文读取、帧解码、转发给 GameRaidService 与通用 ping/pong。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionManager sessionManager;
    private final GameCodec codec;
    private final GameRaidService gameRaidService;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = (Long) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_ID);
        String userCode = (String) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_CODE);
        if (userId == null || userCode == null) {
            closeQuietly(session);
            return;
        }
        sessionManager.register(userId, userCode, session);
        gameRaidService.handleSessionConnected(userId, userCode, session.getId());
        log.debug("Game WS connected: userCode={}, session={}", userCode, session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long userId = (Long) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_ID);
        String userCode = (String) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_CODE);
        if (userId == null || userCode == null) {
            closeQuietly(session);
            return;
        }
        sessionManager.touch(session);
        GameFrame frame;
        try {
            frame = codec.decode(message.getPayload());
        } catch (Exception e) {
            log.debug("Invalid game WS frame: userCode={}, reason={}", userCode, e.getMessage());
            sendError(session, GameErrorCode.WS_INVALID_INPUT);
            return;
        }
        if (WsTypeConstants.PING.equals(frame.type())) {
            sessionManager.sendToSession(session,
                    new WsEnvelope(WsTypeConstants.PONG, new PongPayload(System.currentTimeMillis())));
            return;
        }
        gameRaidService.handleFrame(userId, userCode, session.getId(), frame);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = (Long) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_ID);
        String userCode = (String) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_CODE);
        sessionManager.unregister(session);
        if (userId != null && userCode != null) {
            gameRaidService.handleDisconnect(userId, userCode, session.getId());
        }
        log.debug("Game WS closed: session={}, status={}", session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Game WS transport error: session={}, err={}", session.getId(), exception.getMessage());
        closeQuietly(session);
    }

    private void sendError(WebSocketSession session, GameErrorCode errorCode) {
        sessionManager.sendToSession(session, new WsEnvelope(
                WsTypeConstants.ERROR, new ErrorPayload(errorCode.getCode(), errorCode.getMessage())));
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
}
