package com.berry.backend.modules.chat.websocket.payload;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WS 业务错误帧（error），clientMsgId 仅发送帧可对应时携带
 */
@Data
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorPayload {

    private Integer code;

    private String message;

    private String clientMsgId;
}