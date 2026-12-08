package com.berry.backend.modules.chat.websocket.payload;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WS 单聊已读水位变更通知（read.update）
 */
@Data
@AllArgsConstructor
public class ReadUpdatePayload {

    private String conversationCode;

    private String userCode;

    private Long readSeq;
}