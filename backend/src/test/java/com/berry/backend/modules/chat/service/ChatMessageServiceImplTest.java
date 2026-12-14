package com.berry.backend.modules.chat.service;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.TransactionUtils;
import com.berry.backend.modules.chat.util.ConversationKeyUtils;
import com.berry.backend.modules.chat.constant.ChatConstants;
import com.berry.backend.modules.chat.convert.ChatMessageConvert;
import com.berry.backend.modules.chat.dispatch.MessageDispatcher;
import com.berry.backend.modules.chat.dto.SendMessageDTO;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.entity.ChatMessage;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.enums.MessageContentType;
import com.berry.backend.modules.chat.enums.MessageStatus;
import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.repository.ChatMessageRepository;
import com.berry.backend.modules.chat.service.impl.ChatMessageServiceImpl;
import com.berry.backend.modules.chat.vo.MessageVO;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import com.berry.backend.modules.system.service.SysFileService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 消息服务单测：seq 递增 / clientMsgId 幂等 / 频道发布权限 / 撤回时限与越权 / 已读水位（code 版）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChatMessageServiceImplTest {

    @Mock
    private ChatConversationRepository conversationRepository;
    @Mock
    private ChatMessageRepository messageRepository;
    @Mock
    private ChatConversationMemberRepository memberRepository;
    @Mock
    private SysFileService sysFileService;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private ChatMessageConvert messageConvert;
    @Mock
    private MessageDispatcher messageDispatcher;

    private ChatMessageServiceImpl service;

    private static final long ME = 1L;
    private static final long CONV = 100L;
    private static final String CODE = "conv-code";
    private static final String MSG_CODE = "msg-code";

    @BeforeEach
    void setUp() {
        service = new ChatMessageServiceImpl(conversationRepository, messageRepository, memberRepository,
                sysFileService, sysUserRepository, messageConvert, messageDispatcher, new CodeGenerator(), new ObjectMapper(), new TransactionUtils());
        when(messageConvert.toVO(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            MessageVO vo = new MessageVO();
            vo.setCode(m.getCode() != null ? m.getCode() : "gen-code");
            vo.setConversationCode(CODE);
            vo.setSeq(m.getSeq());
            return vo;
        });
        SysUser me = new SysUser();
        me.setId(ME);
        me.setCode("user-code-1");
        when(sysUserRepository.findById(ME)).thenReturn(me);
    }

    private ChatConversation conv(ConversationType type) {
        ChatConversation conv = new ChatConversation();
        conv.setId(CONV);
        conv.setCode(CODE);
        conv.setType(type);
        conv.setLastSeq(5L);
        conv.setSingleKey("1:2");
        when(conversationRepository.findByCode(CODE)).thenReturn(conv);
        return conv;
    }

    private ChatConversationMember member(MemberRole role) {
        ChatConversationMember member = new ChatConversationMember();
        member.setConversationId(CONV);
        member.setUserId(ME);
        member.setRole(role);
        member.setLastReadSeq(0L);
        when(memberRepository.find(CONV, ME)).thenReturn(member);
        return member;
    }

    private SendMessageDTO textDto(String clientMsgId, String content) {
        SendMessageDTO dto = new SendMessageDTO();
        dto.setConversationCode(CODE);
        dto.setClientMsgId(clientMsgId);
        dto.setContentType(MessageContentType.TEXT.getValue());
        dto.setContent(content);
        return dto;
    }

    @Test
    void send_text_incrementsSeqAndDispatches() {
        conv(ConversationType.SINGLE);
        member(MemberRole.MEMBER);
        when(conversationRepository.nextSeq(CONV)).thenReturn(6L);

        service.send(textDto("c-1", "hello"), ME);

        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messageRepository).save(captor.capture());
        assertEquals(6L, captor.getValue().getSeq());
        assertEquals("hello", captor.getValue().getContent());
        assertNotNull(captor.getValue().getCode());
        verify(conversationRepository).updateLastMessageId(eq(CONV), any());
        verify(messageDispatcher).dispatchToConversation(eq(CONV), eq("msg.new"), any());
    }

    @Test
    void send_duplicateClientMsgId_returnsExistingWithoutInsert() {
        conv(ConversationType.SINGLE);
        member(MemberRole.MEMBER);
        ChatMessage existing = new ChatMessage();
        existing.setCode(MSG_CODE);
        existing.setConversationId(CONV);
        existing.setSeq(3L);
        when(messageRepository.findByClientMsgId(CONV, ME, "c-dup")).thenReturn(existing);

        MessageVO vo = service.send(textDto("c-dup", "hello"), ME);

        assertEquals(MSG_CODE, vo.getCode());
        verify(messageRepository, never()).save(any());
        verify(conversationRepository, never()).nextSeq(any());
        verify(messageDispatcher, never()).dispatchToConversation(any(), any(), any());
    }

    @Test
    void send_channelSubscriber_forbidden() {
        conv(ConversationType.CHANNEL);
        member(MemberRole.MEMBER);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.send(textDto("c-2", "hi"), ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void send_channelAdmin_allowed() {
        conv(ConversationType.CHANNEL);
        member(MemberRole.ADMIN);
        when(conversationRepository.nextSeq(CONV)).thenReturn(6L);

        assertDoesNotThrow(() -> service.send(textDto("c-3", "broadcast"), ME));
    }

    @Test
    void send_nonMember_forbidden() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.send(textDto("c-4", "hi"), ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void send_textTooLong_rejected() {
        conv(ConversationType.SINGLE);
        member(MemberRole.MEMBER);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2001; i++) {
            sb.append('a');
        }

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.send(textDto("c-5", sb.toString()), ME));
        assertEquals(400, ex.getCode());
    }

    private ChatMessage normalMessage(long senderId, LocalDateTime createTime) {
        ChatMessage message = new ChatMessage();
        message.setCode(MSG_CODE);
        message.setConversationId(CONV);
        message.setSeq(5L);
        message.setSenderId(senderId);
        message.setContentType(MessageContentType.TEXT);
        message.setContent("secret");
        message.setStatus(MessageStatus.NORMAL);
        message.setCreateTime(createTime);
        when(messageRepository.findByCode(MSG_CODE)).thenReturn(message);
        return message;
    }

    @Test
    void recall_selfWithinLimit_clearsContent() {
        conv(ConversationType.SINGLE);
        member(MemberRole.MEMBER);
        ChatMessage message = normalMessage(ME, LocalDateTime.now().minusSeconds(30));

        service.recall(CODE, MSG_CODE, ME);

        assertEquals(MessageStatus.RECALLED, message.getStatus());
        assertNull(message.getContent());
        assertNotNull(message.getRecallTime());
        verify(messageDispatcher).dispatchToConversation(eq(CONV), eq("msg.recalled"), any());
    }

    @Test
    void recall_selfExpired_forbidden() {
        conv(ConversationType.SINGLE);
        member(MemberRole.MEMBER);
        normalMessage(ME, LocalDateTime.now().minusMinutes(3));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.recall(CODE, MSG_CODE, ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void recall_groupAdmin_overridesTimeLimit() {
        conv(ConversationType.GROUP);
        member(MemberRole.ADMIN);
        normalMessage(2L, LocalDateTime.now().minusHours(1));

        assertDoesNotThrow(() -> service.recall(CODE, MSG_CODE, ME));
    }

    @Test
    void recall_otherUserMessage_forbidden() {
        conv(ConversationType.GROUP);
        member(MemberRole.MEMBER);
        normalMessage(2L, LocalDateTime.now());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.recall(CODE, MSG_CODE, ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void recall_tipMessage_forbidden() {
        conv(ConversationType.GROUP);
        member(MemberRole.OWNER);
        ChatMessage tip = normalMessage(ChatConstants.TIP_SENDER_ID, LocalDateTime.now());
        tip.setContentType(MessageContentType.TIP);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.recall(CODE, MSG_CODE, ME));
        assertEquals(400, ex.getCode());
    }

    @Test
    void reportRead_clampsToConversationLastSeq() {
        conv(ConversationType.SINGLE);
        member(MemberRole.MEMBER);

        service.reportRead(CODE, 99L, ME);

        verify(memberRepository).raiseReadSeq(CONV, ME, 5L);
    }

    @Test
    void parsePeerId_returnsTheOtherSide() {
        assertEquals(2L, ConversationKeyUtils.parsePeerId("1:2", 1L));
        assertEquals(1L, ConversationKeyUtils.parsePeerId("1:2", 2L));
        assertNull(ConversationKeyUtils.parsePeerId(null, 1L));
    }
}