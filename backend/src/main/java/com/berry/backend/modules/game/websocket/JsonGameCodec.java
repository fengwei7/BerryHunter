package com.berry.backend.modules.game.websocket;

import com.berry.backend.common.infra.ws.WsEnvelope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Jackson 3 JSON 游戏帧编解码实现。
 */
@Component
@RequiredArgsConstructor
public class JsonGameCodec implements GameCodec {

    private final ObjectMapper objectMapper;

    @Override
    public GameFrame decode(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("empty frame");
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("frame must be an object");
            }
            String type = root.path(WsEnvelope.FIELD_TYPE).asText(null);
            if (type == null || type.isBlank()) {
                throw new IllegalArgumentException("missing frame type");
            }
            JsonNode data = root.path(WsEnvelope.FIELD_DATA);
            return new GameFrame(type, data);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid frame json", e);
        }
    }

    @Override
    public String encode(WsEnvelope envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            throw new IllegalStateException("failed to encode frame", e);
        }
    }
}
