package com.berry.backend.modules.chat.websocket.payload;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WS 消息撤回通知（msg.recalled）
 */
@Data
@AllArgsConstructor
public class MessageRecalledPayload {

    private String conversationCode;

    private String messageCode;

    private Long seq;

    private String operatorCode;
}