package com.berry.backend.modules.chat.convert;

import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.vo.ChatUserVO;
import com.berry.backend.modules.chat.vo.ConversationVO;
import com.berry.backend.modules.chat.vo.MessageVO;
import com.berry.backend.modules.system.entity.SysUser;
import org.springframework.stereotype.Component;

/**
 * 会话 VO 组装（纯映射，数据由 Service 预取；对外仅暴露 code）
 */
@Component
public class ChatConversationConvert {

    public ConversationVO toVO(ChatConversation conv, ChatConversationMember myMember,
                               SysUser peer, String ownerCode, MessageVO lastMessage, Long memberCount) {
        ConversationVO vo = new ConversationVO();
        vo.setCode(conv.getCode());
        vo.setType(conv.getType() != null ? conv.getType().getValue() : null);
        vo.setDescription(conv.getDescription());
        vo.setOwnerCode(ownerCode);
        vo.setLastSeq(conv.getLastSeq());
        vo.setLastMessage(lastMessage);
        vo.setMemberCount(memberCount);
        vo.setUpdateTime(conv.getUpdateTime());
        vo.setMyRole(myMember != null && myMember.getRole() != null
                ? myMember.getRole().getValue() : MemberRole.MEMBER.getValue());

        long lastReadSeq = myMember != null && myMember.getLastReadSeq() != null ? myMember.getLastReadSeq() : 0L;
        long lastSeq = conv.getLastSeq() != null ? conv.getLastSeq() : 0L;
        vo.setUnreadCount(Math.max(0L, lastSeq - lastReadSeq));

        if (ConversationType.SINGLE == conv.getType()) {
            if (peer != null) {
                vo.setPeer(toUserVO(peer));
                vo.setName(peer.getNickname() != null ? peer.getNickname() : peer.getUsername());
                vo.setAvatar(peer.getAvatar());
            }
        } else {
            vo.setName(conv.getName());
        }
        return vo;
    }

    public ChatUserVO toUserVO(SysUser user) {
        ChatUserVO vo = new ChatUserVO();
        vo.setCode(user.getCode());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        return vo;
    }
}