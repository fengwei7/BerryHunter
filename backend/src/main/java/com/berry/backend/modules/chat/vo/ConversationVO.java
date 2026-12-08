package com.berry.backend.modules.chat.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表项（以 code 对外）
 */
@Data
public class ConversationVO {

    private String code;

    /** 1单聊 / 2群聊 / 3频道 */
    private Integer type;

    /** 展示名：单聊=对方昵称，群/频道=名称 */
    private String name;

    private String description;

    private String ownerCode;

    /** 单聊对方信息 */
    private ChatUserVO peer;

    private String avatar;

    private Long lastSeq;

    private MessageVO lastMessage;

    private Long unreadCount;

    /** 我在该会话中的角色 */
    private Integer myRole;

    private Long memberCount;

    private LocalDateTime updateTime;
}