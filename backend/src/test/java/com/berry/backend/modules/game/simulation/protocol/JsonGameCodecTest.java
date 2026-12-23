package com.berry.backend.modules.game.simulation.protocol;

import com.berry.backend.modules.game.websocket.GameFrame;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.websocket.JsonGameCodec;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonGameCodecTest {

    private final JsonGameCodec codec = new JsonGameCodec(JsonMapper.builder().build());

    @Test
    void decodeValidFrame() {
        GameFrame frame = codec.decode("{\"type\":\"raid.input\",\"data\":{\"seq\":1,\"keys\":2,\"mouseAngle\":0.5}}");
        assertEquals(GameMessageType.RAID_INPUT.wire(), frame.type());
        assertEquals(1L, frame.data().path(GameFields.SEQ).asLong());
    }

    @Test
    void decodeRejectsMalformedInput() {
        assertThrows(IllegalArgumentException.class, () -> codec.decode("not-json"));
        assertThrows(IllegalArgumentException.class, () -> codec.decode("[]"));
        assertThrows(IllegalArgumentException.class, () -> codec.decode("{\"data\":{}}"));
        assertThrows(IllegalArgumentException.class, () -> codec.decode(""));
    }
}
