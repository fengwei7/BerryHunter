package com.berry.backend.modules.chat.dispatch;

/**
 * 消息投递抽象：本期本地内存扇出，多实例时换 Redis pub/sub 实现，业务层零改动。
 * 所有跨节点会涉及的动作（新消息/撤回/已读/解散/踢人通知）必须走此接口。
 */
public interface MessageDispatcher {

    /** 投递给会话内所有成员的所有在线端 */
    void dispatchToConversation(Long conversationId, String type, Object data);

    /** 投递给指定用户的所有在线端 */
    void dispatchToUser(Long userId, String type, Object data);
}