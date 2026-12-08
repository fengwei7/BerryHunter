package com.berry.backend.modules.chat.websocket;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WS 出站帧 envelope：{type, data}
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WsEnvelope {

    private String type;

    private Object data;
}