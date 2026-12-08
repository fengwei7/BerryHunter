package com.berry.backend.modules.chat.enums;

/**
 * 用户进入会话的来源（不持久化）：邀请链接/审批入群等新入口在此扩展
 */
public enum JoinSource {

    /** 创建会话时的初始成员 */
    CREATE,
    /** 被邀请加入 */
    INVITE,
    /** 订阅频道 */
    SUBSCRIBE
}