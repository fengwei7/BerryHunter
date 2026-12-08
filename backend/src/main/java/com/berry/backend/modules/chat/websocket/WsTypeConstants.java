package com.berry.backend.modules.chat.websocket;

/**
 * WS 协议帧类型常量（envelope: {type, data}）
 */
public final class WsTypeConstants {

    private WsTypeConstants() {
    }

    // 客户端 → 服务端
    public static final String PING = "ping";
    public static final String MSG_SEND = "msg.send";
    public static final String MSG_RECALL = "msg.recall";
    public static final String READ = "read";

    // 服务端 → 客户端
    public static final String PONG = "pong";
    public static final String MSG_ACK = "msg.ack";
    public static final String MSG_NEW = "msg.new";
    public static final String MSG_RECALLED = "msg.recalled";
    public static final String READ_UPDATE = "read.update";
    public static final String CONV_DISSOLVED = "conv.dissolved";
    /** 被踢出会话（与解散同样触发前端移除会话） */
    public static final String CONV_REMOVED = "conv.removed";
    public static final String ERROR = "error";
    public static final String KICK = "kick";
}