package com.berry.backend.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.modules.chat.enums.MemberRole;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 会话成员实体：role 权限 + last_read_seq 已读水位
 * <p>
 * 注意：退出/被踢为逻辑删除，重新加入时须"复活"旧行（唯一键不含 deleted），
 * 见 ChatConversationMemberRepository.joinOrRevive
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_chat_conversation_member")
public class ChatConversationMember extends BaseEntity {

    private static final long serialVersionUID = 1L;

    private Long conversationId;

    private Long userId;

    /** 0普通成员/订阅者 / 1管理员 / 2拥有者 */
    private MemberRole role;

    /** 已读水位，只增不减 */
    private Long lastReadSeq;

    /** 预留：禁言截止时间 */
    private LocalDateTime mutedUntil;
}