package com.berry.backend.modules.chat.service;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.chat.convert.ChatMemberConvert;
import com.berry.backend.modules.chat.dispatch.MessageDispatcher;
import com.berry.backend.modules.chat.dto.AdminGrantDTO;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.service.impl.ChatMemberServiceImpl;
import com.berry.backend.modules.chat.websocket.WebSocketSessionManager;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.repository.SysUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 成员服务权限矩阵单测（code 版）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChatMemberServiceImplTest {

    @Mock
    private ChatConversationRepository conversationRepository;
    @Mock
    private ChatConversationMemberRepository memberRepository;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private ChatMemberConvert memberConvert;
    @Mock
    private ChatMessageService chatMessageService;
    @Mock
    private MessageDispatcher messageDispatcher;
    @Mock
    private WebSocketSessionManager webSocketSessionManager;

    private ChatMemberServiceImpl service;

    private static final long CONV = 100L;
    private static final String CODE = "conv-code";
    private static final long OWNER = 1L;
    private static final long ADMIN = 2L;
    private static final long MEMBER = 3L;

    @BeforeEach
    void setUp() {
        service = new ChatMemberServiceImpl(conversationRepository, memberRepository, sysUserRepository,
                memberConvert, chatMessageService, messageDispatcher, webSocketSessionManager);
        ChatConversation conv = new ChatConversation();
        conv.setId(CONV);
        conv.setCode(CODE);
        conv.setType(ConversationType.GROUP);
        conv.setOwnerId(OWNER);
        conv.setLastSeq(5L);
        when(conversationRepository.findByCode(CODE)).thenReturn(conv);
        when(memberRepository.find(CONV, OWNER)).thenReturn(member(OWNER, MemberRole.OWNER));
        when(memberRepository.find(CONV, ADMIN)).thenReturn(member(ADMIN, MemberRole.ADMIN));
        when(memberRepository.find(CONV, MEMBER)).thenReturn(member(MEMBER, MemberRole.MEMBER));
        when(sysUserRepository.findByCode("u1")).thenReturn(user(OWNER, "u1"));
        when(sysUserRepository.findByCode("u2")).thenReturn(user(ADMIN, "u2"));
        when(sysUserRepository.findByCode("u3")).thenReturn(user(MEMBER, "u3"));
        when(sysUserRepository.findById(OWNER)).thenReturn(user(OWNER, "u1"));
    }

    private ChatConversationMember member(long userId, MemberRole role) {
        ChatConversationMember m = new ChatConversationMember();
        m.setConversationId(CONV);
        m.setUserId(userId);
        m.setRole(role);
        return m;
    }

    private SysUser user(long id, String code) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setCode(code);
        u.setUsername(code);
        u.setStatus(SysStatus.ENABLED);
        return u;
    }

    @Test
    void kick_ownerTarget_forbidden() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.kick(CODE, "u1", ADMIN));
        assertEquals(403, ex.getCode());
    }

    @Test
    void kick_adminByAdmin_forbidden() {
        long otherAdmin = 4L;
        when(memberRepository.find(CONV, otherAdmin)).thenReturn(member(otherAdmin, MemberRole.ADMIN));
        when(sysUserRepository.findByCode("u4")).thenReturn(user(otherAdmin, "u4"));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.kick(CODE, "u4", ADMIN));
        assertEquals(403, ex.getCode());
    }

    @Test
    void kick_memberByAdmin_okAndNotifies() {
        service.kick(CODE, "u3", ADMIN);
        verify(memberRepository).remove(CONV, MEMBER);
        verify(messageDispatcher).dispatchToUser(eq(MEMBER), eq("conv.removed"), any());
    }

    @Test
    void kick_plainMember_forbidden() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.kick(CODE, "u2", MEMBER));
        assertEquals(403, ex.getCode());
    }

    @Test
    void setAdmin_byNonOwner_forbidden() {
        AdminGrantDTO dto = new AdminGrantDTO();
        dto.setUserCode("u3");
        dto.setGrant(true);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.setAdmin(CODE, dto, ADMIN));
        assertEquals(403, ex.getCode());
    }

    @Test
    void setAdmin_byOwner_grantsRole() {
        AdminGrantDTO dto = new AdminGrantDTO();
        dto.setUserCode("u3");
        dto.setGrant(true);
        service.setAdmin(CODE, dto, OWNER);
        verify(memberRepository).save(argThat(m -> m.getRole() == MemberRole.ADMIN));
    }

    @Test
    void addMembers_singleChat_forbidden() {
        ChatConversation single = new ChatConversation();
        single.setId(CONV);
        single.setCode(CODE);
        single.setType(ConversationType.SINGLE);
        when(conversationRepository.findByCode(CODE)).thenReturn(single);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.addMembers(CODE, java.util.Collections.singletonList("u3"), OWNER));
        assertEquals(403, ex.getCode());
    }
}