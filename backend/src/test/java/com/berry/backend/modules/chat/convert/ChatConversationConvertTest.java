package com.berry.backend.modules.chat.convert;

import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.vo.ConversationVO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 未读数计算单测：unread = lastSeq - lastReadSeq，下限 0
 */
class ChatConversationConvertTest {

    private final ChatConversationConvert convert = new ChatConversationConvert();

    private ConversationVO vo(long lastSeq, long lastReadSeq) {
        ChatConversation conv = new ChatConversation();
        conv.setCode("conv-code");
        conv.setType(ConversationType.GROUP);
        conv.setName("g");
        conv.setLastSeq(lastSeq);
        ChatConversationMember member = new ChatConversationMember();
        member.setUserId(1L);
        member.setRole(MemberRole.MEMBER);
        member.setLastReadSeq(lastReadSeq);
        return convert.toVO(conv, member, null, null, null, 3L);
    }

    @Test
    void unread_isSeqDifference() {
        assertEquals(7L, vo(10, 3).getUnreadCount());
    }

    @Test
    void unread_neverNegative() {
        assertEquals(0L, vo(3, 10).getUnreadCount());
    }

    @Test
    void unread_zeroWhenFullyRead() {
        assertEquals(0L, vo(10, 10).getUnreadCount());
    }
}