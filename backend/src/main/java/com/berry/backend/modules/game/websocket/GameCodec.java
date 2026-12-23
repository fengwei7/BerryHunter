package com.berry.backend.modules.game.websocket;

import com.berry.backend.common.infra.ws.WsEnvelope;

/**
 * 游戏帧编解码接口（首版 JSON，后续可替换二进制协议）。
 */
public interface GameCodec {

    GameFrame decode(String payload);

    String encode(WsEnvelope envelope);
}
