package com.berry.backend.common.infra.ws;

import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 通用在线会话注册表：userId -> sessions（多端在线）
 * <p>
 * 所有 WebSocket 模块共用，不耦合任何业务逻辑。
 * 只存连接，不缓存任何业务状态（一切以 DB 为准，保证多实例升级路径）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketSessionManager {

    /** 空闲超时（毫秒）：客户端 30s 心跳，90s 无任何帧则关闭 */
    private static final long IDLE_TIMEOUT_MS = 90_000L;

    private final ObjectMapper objectMapper;

    private final Map<Long, Set<WebSocketSession>> userSessions = new ConcurrentHashMap<>();
    private final Map<String, Long> sessionUser = new ConcurrentHashMap<>();
    private final Map<String, String> sessionUserCode = new ConcurrentHashMap<>();
    private final Map<String, Long> userIdByUserCode = new ConcurrentHashMap<>();
    private final Map<String, Long> lastActive = new ConcurrentHashMap<>();

    public void register(Long userId, WebSocketSession rawSession) {
        register(userId, null, rawSession);
    }

    public void register(Long userId, String userCode, WebSocketSession rawSession) {
        // 发送缓冲上限 512KB / 超时 5s，保证并发发送线程安全
        WebSocketSession session = new ConcurrentWebSocketSessionDecorator(rawSession, 5_000, 512 * 1024);
        userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(session);
        sessionUser.put(session.getId(), userId);
        if (userCode != null && !userCode.isBlank()) {
            sessionUserCode.put(session.getId(), userCode);
            userIdByUserCode.put(userCode, userId);
        }
        touch(session);
        log.debug("WS registered: user={}, session={}", userId, session.getId());
    }

    public void unregister(WebSocketSession session) {
        Long userId = sessionUser.remove(session.getId());
        String userCode = sessionUserCode.remove(session.getId());
        lastActive.remove(session.getId());
        if (userId != null) {
            Set<WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                    if (userCode != null) {
                        userIdByUserCode.remove(userCode, userId);
                    }
                }
            }
        }
    }

    public void touch(WebSocketSession session) {
        lastActive.put(session.getId(), System.currentTimeMillis());
    }

    /** 只读：获取所有在线用户 ID */
    public Set<Long> getOnlineUserIds() {
        return new HashSet<>(userSessions.keySet());
    }

    /** 只读：获取指定用户的会话数 */
    public int getSessionCount(Long userId) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        return sessions == null ? 0 : sessions.size();
    }

    public void sendToSession(WebSocketSession session, WsEnvelope envelope) {
        if (!session.isOpen()) {
            return;
        }
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(envelope)));
        } catch (Exception e) {
            log.warn("WS send failed, closing: session={}, err={}", session.getId(), e.getMessage());
            closeQuietly(session);
        }
    }

    public void sendToUserCode(String userCode, WsEnvelope envelope) {
        if (userCode == null) {
            return;
        }
        Long userId = userIdByUserCode.get(userCode);
        if (userId != null) {
            sendToUser(userId, envelope);
        }
    }

    public void sendToUser(Long userId, WsEnvelope envelope) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null) {
            return;
        }
        String payload;
        try {
            payload = objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            log.error("WS envelope serialize failed: type={}", envelope.getType(), e);
            return;
        }
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                continue;
            }
            try {
                session.sendMessage(new TextMessage(payload));
            } catch (IOException | IllegalStateException e) {
                log.warn("WS send failed, closing: user={}, session={}", userId, session.getId());
                closeQuietly(session);
            }
        }
    }

    /** 账号被禁用/删除/改密/登出时联动关闭 WS */
    public void closeUser(Long userId, String reason) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null) {
            return;
        }
        WsEnvelope kick = new WsEnvelope(WsTypeConstants.KICK, new KickPayload(reason));
        for (WebSocketSession session : sessions) {
            sendToSession(session, kick);
            closeQuietly(session);
        }
    }

    /** 空闲连接清理 */
    @Scheduled(fixedRate = 30_000L)
    public void evictIdle() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Long> entry : lastActive.entrySet()) {
            if (now - entry.getValue() > IDLE_TIMEOUT_MS) {
                Long userId = sessionUser.get(entry.getKey());
                if (userId == null) {
                    continue;
                }
                Set<WebSocketSession> sessions = userSessions.get(userId);
                if (sessions == null) {
                    continue;
                }
                for (WebSocketSession session : sessions) {
                    if (session.getId().equals(entry.getKey())) {
                        log.debug("WS idle evict: user={}, session={}", userId, session.getId());
                        closeQuietly(session);
                    }
                }
            }
        }
    }

    private void closeQuietly(WebSocketSession session) {
        try {
            session.close(CloseStatus.NORMAL);
        } catch (IOException e) {
            log.debug("WS close failed: {}", e.getMessage());
        } finally {
            unregister(session);
        }
    }
}
