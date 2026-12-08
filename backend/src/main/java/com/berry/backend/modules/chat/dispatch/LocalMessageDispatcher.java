package com.berry.backend.modules.chat.dispatch;

import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.websocket.WebSocketSessionManager;
import com.berry.backend.modules.chat.websocket.WsEnvelope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 单实例本地投递：查会话成员 → 逐用户扇出（百人级规模循环推送即可）
 */
@Component
@RequiredArgsConstructor
public class LocalMessageDispatcher implements MessageDispatcher {

    private final ChatConversationMemberRepository memberRepository;
    private final WebSocketSessionManager sessionManager;

    @Override
    public void dispatchToConversation(Long conversationId, String type, Object data) {
        List<Long> userIds = memberRepository.listUserIdsByConversation(conversationId);
        WsEnvelope envelope = new WsEnvelope(type, data);
        for (Long userId : userIds) {
            sessionManager.sendToUser(userId, envelope);
        }
    }

    @Override
    public void dispatchToUser(Long userId, String type, Object data) {
        sessionManager.sendToUser(userId, new WsEnvelope(type, data));
    }
}