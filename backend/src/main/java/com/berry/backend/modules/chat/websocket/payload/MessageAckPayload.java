package com.berry.backend.modules.chat.websocket.payload;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * WS 发送成功回执（msg.ack）
 */
@Data
@AllArgsConstructor
public class MessageAckPayload {

    private String clientMsgId;

    private String messageCode;

    private String conversationCode;

    private Long seq;

    private LocalDateTime createTime;
}