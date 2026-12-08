package com.berry.backend.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.ConversationVisibility;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 会话实体：单聊/群聊/频道
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_chat_conversation")
public class ChatConversation extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 对外唯一编码（UUID），不暴露自增 id */
    private String code;

    /** 1单聊 / 2群聊 / 3频道 */
    private ConversationType type;

    /** 单聊唯一键 min(userId):max(userId)，其余类型 NULL */
    private String singleKey;

    /** 群/频道名；单聊 NULL */
    private String name;

    /** 频道简介 */
    private String description;

    /** 群主/频道拥有者；单聊 NULL */
    private Long ownerId;

    /** 会话消息序号水位 */
    private Long lastSeq;

    /** 冗余最后一条消息 id */
    private Long lastMessageId;

    /** 0公开 / 1私密 */
    private ConversationVisibility visibility;

    /** 预留：群公告 */
    private String announcement;
}