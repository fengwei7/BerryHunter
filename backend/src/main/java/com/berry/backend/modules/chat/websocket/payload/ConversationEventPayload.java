package com.berry.backend.modules.chat.websocket.payload;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WS 会话事件通知载荷（conv.dissolved / conv.removed）
 */
@Data
@AllArgsConstructor
public class ConversationEventPayload {

    private String conversationCode;
}