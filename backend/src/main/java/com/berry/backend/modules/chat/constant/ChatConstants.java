package com.berry.backend.modules.chat.constant;

/**
 * Chat 模块非枚举常量
 * <p>
 * 类型/状态/角色等离散值语义见 {@code modules.chat.enums}（ConversationType、MessageContentType、MessageStatus、MemberRole）
 */
public final class ChatConstants {

    private ChatConstants() {
    }

    /** tip 消息的发送者占位 id */
    public static final long TIP_SENDER_ID = 0L;

    /** tip 消息服务端生成的 clientMsgId 前缀 */
    public static final String TIP_CLIENT_MSG_ID_PREFIX = "tip-";

    /** 文本消息最大长度 */
    public static final int TEXT_MAX_LENGTH = 2000;

    /** 本人撤回时限（分钟） */
    public static final int RECALL_LIMIT_MINUTES = 2;

    /** 群初始成员上限（含创建者） */
    public static final int GROUP_MAX_MEMBERS = 500;
}