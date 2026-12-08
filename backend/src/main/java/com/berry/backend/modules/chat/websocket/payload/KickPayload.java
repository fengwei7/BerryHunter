package com.berry.backend.modules.chat.websocket.payload;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WS 账号会话回收通知（kick）
 */
@Data
@AllArgsConstructor
public class KickPayload {

    private String reason;
}