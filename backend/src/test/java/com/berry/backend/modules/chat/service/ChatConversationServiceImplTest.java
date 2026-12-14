package com.berry.backend.modules.chat.service;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.TransactionUtils;
import com.berry.backend.modules.chat.constant.ChatConstants;
import com.berry.backend.modules.chat.convert.ChatConversationConvert;
import com.berry.backend.modules.chat.convert.ChatMessageConvert;
import com.berry.backend.modules.chat.dispatch.MessageDispatcher;
import com.berry.backend.modules.chat.dto.ConversationUpdateDTO;
import com.berry.backend.modules.chat.dto.GroupCreateDTO;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.ConversationVisibility;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.repository.ChatMessageRepository;
import com.berry.backend.modules.chat.service.impl.ChatConversationServiceImpl;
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
import org.springframework.dao.DuplicateKeyException;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 会话服务单测：单聊/群聊/频道创建、更新、退出、解散、订阅权限矩阵
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChatConversationServiceImplTest {

    @Mock
    private ChatConversationRepository conversationRepository;
    @Mock
    private ChatConversationMemberRepository memberRepository;
    @Mock
    private ChatMessageRepository messageRepository;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private ChatConversationConvert conversationConvert;
    @Mock
    private ChatMessageConvert messageConvert;
    @Mock
    private ChatMemberService chatMemberService;
    @Mock
    private ChatMessageService chatMessageService;
    @Mock
    private MessageDispatcher messageDispatcher;

    private ChatConversationServiceImpl service;

    private static final long ME = 1L;
    private static final long TARGET = 2L;
    private static final long CONV = 100L;
    private static final String CODE = "conv-code";

    @BeforeEach
    void setUp() {
        service = new ChatConversationServiceImpl(conversationRepository, memberRepository, messageRepository,
                sysUserRepository, conversationConvert, messageConvert, chatMemberService, chatMessageService,
                messageDispatcher, new CodeGenerator(), new TransactionUtils());
    }

    private SysUser user(long id, String code, boolean enabled) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setCode(code);
        u.setUsername(code);
        u.setStatus(enabled ? SysStatus.ENABLED : SysStatus.DISABLED);
        return u;
    }

    private ChatConversation conv(ConversationType type) {
        ChatConversation c = new ChatConversation();
        c.setId(CONV);
        c.setCode(CODE);
        c.setType(type);
        c.setLastSeq(5L);
        c.setVisibility(ConversationVisibility.PUBLIC);
        when(conversationRepository.findByCode(CODE)).thenReturn(c);
        return c;
    }

    // ---------- createSingle ----------

    @Test
    void createSingle_targetDisabled_rejected() {
        when(sysUserRepository.findByCode("u2")).thenReturn(user(TARGET, "u2", false));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.createSingle("u2", ME));
        assertEquals(400, ex.getCode());
    }

    @Test
    void createSingle_withSelf_rejected() {
        when(sysUserRepository.findByCode("u1")).thenReturn(user(ME, "u1", true));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.createSingle("u1", ME));
        assertEquals(400, ex.getCode());
    }

    @Test
    void createSingle_newConversation_joinsBoth() {
        when(sysUserRepository.findByCode("u2")).thenReturn(user(TARGET, "u2", true));
        when(conversationRepository.findBySingleKey("1:2")).thenReturn(null);
        doAnswer(inv -> {
            ChatConversation c = inv.getArgument(0);
            c.setId(CONV);
            return null;
        }).when(conversationRepository).save(any(ChatConversation.class));

        service.createSingle("u2", ME);

        verify(chatMemberService).join(eq(ME), any(), eq(MemberRole.MEMBER), any());
        verify(chatMemberService).join(eq(TARGET), any(), eq(MemberRole.MEMBER), any());
    }

    @Test
    void createSingle_duplicateKey_findsExisting() {
        when(sysUserRepository.findByCode("u2")).thenReturn(user(TARGET, "u2", true));
        when(conversationRepository.findBySingleKey("1:2"))
                .thenReturn(null)
                .thenAnswer(inv -> {
                    ChatConversation c = new ChatConversation();
                    c.setId(CONV);
                    c.setCode(CODE);
                    c.setType(ConversationType.SINGLE);
                    return c;
                });
        doThrow(new DuplicateKeyException("dup")).when(conversationRepository).save(any(ChatConversation.class));

        assertDoesNotThrow(() -> service.createSingle("u2", ME));
    }

    // ---------- createGroup ----------

    @Test
    void createGroup_memberLimitExceeded_rejected() {
        when(sysUserRepository.findById(ME)).thenReturn(user(ME, "u1", true));
        java.util.List<SysUser> tooMany = new java.util.ArrayList<>();
        java.util.List<String> codes = new java.util.ArrayList<>();
        for (int i = 0; i < ChatConstants.GROUP_MAX_MEMBERS; i++) {
            tooMany.add(user(100L + i, "m" + i, true));
            codes.add("m" + i);
        }
        when(sysUserRepository.findByCodes(any())).thenReturn(tooMany);

        GroupCreateDTO dto = new GroupCreateDTO();
        dto.setName("big");
        dto.setMemberCodes(codes);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.createGroup(dto, ME));
        assertEquals(400, ex.getCode());
    }

    @Test
    void createGroup_ok_createsGroupAndTip() {
        when(sysUserRepository.findById(ME)).thenReturn(user(ME, "u1", true));
        when(sysUserRepository.findByCodes(any())).thenReturn(Collections.emptyList());
        doAnswer(inv -> {
            ChatConversation c = inv.getArgument(0);
            c.setId(CONV);
            return null;
        }).when(conversationRepository).save(any(ChatConversation.class));

        GroupCreateDTO dto = new GroupCreateDTO();
        dto.setName("test-group");
        dto.setMemberCodes(Collections.emptyList());

        service.createGroup(dto, ME);

        verify(chatMemberService).join(eq(ME), any(), eq(MemberRole.OWNER), any());
        verify(chatMessageService).sendTip(eq(CONV), contains("创建了群聊"));
    }

    // ---------- update ----------

    @Test
    void update_singleChat_rejected() {
        conv(ConversationType.SINGLE);
        when(memberRepository.find(CONV, ME)).thenReturn(member(ME, MemberRole.MEMBER));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(CODE, new ConversationUpdateDTO(), ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void update_nonAdmin_rejected() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(member(ME, MemberRole.MEMBER));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(CODE, new ConversationUpdateDTO(), ME));
        assertEquals(403, ex.getCode());
    }

    // ---------- quit ----------

    @Test
    void quit_notMember_rejected() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.quit(CODE, ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void quit_owner_rejected() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(member(ME, MemberRole.OWNER));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.quit(CODE, ME));
        assertEquals(400, ex.getCode());
    }

    @Test
    void quit_member_ok() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(member(ME, MemberRole.MEMBER));

        service.quit(CODE, ME);

        verify(memberRepository).remove(CONV, ME);
    }

    // ---------- subscribe ----------

    @Test
    void subscribe_nonChannel_rejected() {
        conv(ConversationType.GROUP);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.subscribe(CODE, null, ME));
        assertEquals(400, ex.getCode());
    }

    @Test
    void subscribe_privateChannel_rejected() {
        ChatConversation c = conv(ConversationType.CHANNEL);
        c.setVisibility(ConversationVisibility.PRIVATE);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.subscribe(CODE, null, ME));
        assertEquals(403, ex.getCode());
    }

    // ---------- dissolve ----------

    @Test
    void dissolve_nonOwner_rejected() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(member(ME, MemberRole.ADMIN));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.dissolve(CODE, ME));
        assertEquals(403, ex.getCode());
    }

    @Test
    void dissolve_owner_ok() {
        conv(ConversationType.GROUP);
        when(memberRepository.find(CONV, ME)).thenReturn(member(ME, MemberRole.OWNER));
        when(memberRepository.listUserIdsByConversation(CONV)).thenReturn(Collections.singletonList(TARGET));

        service.dissolve(CODE, ME);

        verify(memberRepository).removeAllByConversation(CONV);
        verify(conversationRepository).deleteById(CONV);
    }

    // ---------- helpers ----------

    private ChatConversationMember member(long userId, MemberRole role) {
        ChatConversationMember m = new ChatConversationMember();
        m.setConversationId(CONV);
        m.setUserId(userId);
        m.setRole(role);
        return m;
    }
}
