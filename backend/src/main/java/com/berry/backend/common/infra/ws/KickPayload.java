package com.berry.backend.common.infra.ws;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WS 账号会话回收通知（kick）
 * <p>
 * 通用 payload，所有 WebSocket 模块共用。
 */
@Data
@AllArgsConstructor
public class KickPayload {

    private String reason;
}
