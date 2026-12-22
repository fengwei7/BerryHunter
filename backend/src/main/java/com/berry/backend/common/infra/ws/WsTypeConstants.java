package com.berry.backend.common.infra.ws;

/**
 * 通用 WS 协议帧类型常量（envelope: {type, data}）
 * <p>
 * 所有 WebSocket 模块共用的基础类型。业务模块在各自常量类中扩展。
 */
public final class WsTypeConstants {

    private WsTypeConstants() {
    }

    // 客户端 → 服务端
    public static final String PING = "ping";

    // 服务端 → 客户端
    public static final String PONG = "pong";
    public static final String ERROR = "error";
    public static final String KICK = "kick";
}
