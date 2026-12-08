package com.berry.backend.modules.chat.websocket;

import com.berry.backend.common.event.UserSessionRevokedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 账号会话回收（禁用/删除/改密/登出）联动关闭 WS
 */
@Component
@RequiredArgsConstructor
public class ChatSessionRevokedListener {

    private final WebSocketSessionManager sessionManager;

    @EventListener
    public void onSessionRevoked(UserSessionRevokedEvent event) {
        sessionManager.closeUser(event.getUserId(), event.getReason());
    }
}