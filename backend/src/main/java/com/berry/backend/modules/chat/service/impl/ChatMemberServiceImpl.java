package com.berry.backend.modules.chat.service.impl;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.chat.constant.ChatConstants;
import com.berry.backend.modules.chat.convert.ChatMemberConvert;
import com.berry.backend.modules.chat.dispatch.MessageDispatcher;
import com.berry.backend.modules.chat.dto.AdminGrantDTO;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.JoinSource;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.exception.ChatErrorCode;
import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.service.ChatMemberService;
import com.berry.backend.modules.chat.service.ChatMessageService;
import com.berry.backend.modules.chat.vo.MemberVO;
import com.berry.backend.modules.chat.vo.OnlineMemberListVO;
import com.berry.backend.modules.chat.websocket.WsTypeConstants;
import com.berry.backend.modules.chat.websocket.WebSocketSessionManager;
import com.berry.backend.modules.chat.websocket.payload.ConversationEventPayload;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMemberServiceImpl implements ChatMemberService {

    private final ChatConversationRepository conversationRepository;
    private final ChatConversationMemberRepository memberRepository;
    private final SysUserRepository sysUserRepository;
    private final ChatMemberConvert memberConvert;
    private final ChatMessageService chatMessageService;
    private final MessageDispatcher messageDispatcher;
    private final WebSocketSessionManager sessionManager;

    @Override
    public void join(Long userId, ChatConversation conv, MemberRole role, JoinSource source) {
        // 新加入/复活均把已读水位置为当前 lastSeq（历史不计未读）
        long currentSeq = conv.getLastSeq() != null ? conv.getLastSeq() : 0L;
        memberRepository.joinOrRevive(conv.getId(), userId, role, currentSeq);
    }

    @Override
    public List<MemberVO> listMembers(String conversationCode, Long userId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireMember(conv.getId(), userId);
        return memberConvert.toVOList(memberRepository.listByConversation(conv.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addMembers(String conversationCode, List<String> userCodes, Long operatorId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireRole(conv, operatorId, MemberRole.ADMIN);
        if (ConversationType.SINGLE == conv.getType()) {
            throw new BusinessException(ChatErrorCode.SINGLE_CHAT_CANNOT_INVITE);
        }
        SysUser operator = sysUserRepository.findById(operatorId);
        List<SysUser> users = validateUsers(userCodes, operator != null ? operator.getCode() : null);

        if (ConversationType.GROUP == conv.getType()) {
            long current = memberRepository.countByConversation(conv.getId());
            if (current + users.size() > ChatConstants.GROUP_MAX_MEMBERS) {
                throw new BusinessException(ChatErrorCode.GROUP_MEMBER_LIMIT, ChatConstants.GROUP_MAX_MEMBERS);
            }
        }
        for (SysUser user : users) {
            join(user.getId(), conv, MemberRole.MEMBER, JoinSource.INVITE);
        }
        if (ConversationType.GROUP == conv.getType() && !users.isEmpty()) {
            String names = users.stream()
                    .map(u -> u.getNickname() != null ? u.getNickname() : u.getUsername())
                    .collect(Collectors.joining("、"));
            chatMessageService.sendTip(conv.getId(), names + " 加入了群聊");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void kick(String conversationCode, String targetUserCode, Long operatorId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        ChatConversationMember operator = requireRole(conv, operatorId, MemberRole.ADMIN);
        SysUser targetUser = sysUserRepository.findByCode(targetUserCode);
        if (targetUser == null) {
            throw new BusinessException(ChatErrorCode.TARGET_USER_NOT_FOUND);
        }
        Long targetUserId = targetUser.getId();
        if (targetUserId.equals(operatorId)) {
            throw new BusinessException(ChatErrorCode.CANNOT_KICK_SELF);
        }
        ChatConversationMember target = memberRepository.find(conv.getId(), targetUserId);
        if (target == null) {
            throw new BusinessException(ChatErrorCode.MEMBER_NOT_FOUND);
        }
        if (target.getRole() == MemberRole.OWNER) {
            throw new BusinessException(ChatErrorCode.CANNOT_REMOVE_OWNER);
        }
        if (target.getRole().isAtLeast(MemberRole.ADMIN) && !operator.getRole().isAtLeast(MemberRole.OWNER)) {
            throw new BusinessException(ChatErrorCode.ONLY_OWNER_CAN_REMOVE_ADMIN);
        }

        memberRepository.remove(conv.getId(), targetUserId);

        if (ConversationType.GROUP == conv.getType()) {
            String name = targetUser.getNickname() != null ? targetUser.getNickname() : targetUser.getUsername();
            chatMessageService.sendTip(conv.getId(), name + " 被移出群聊");
        }
        messageDispatcher.dispatchToUser(targetUserId, WsTypeConstants.CONV_REMOVED,
                new ConversationEventPayload(conv.getCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setAdmin(String conversationCode, AdminGrantDTO dto, Long operatorId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireRole(conv, operatorId, MemberRole.OWNER);
        SysUser targetUser = sysUserRepository.findByCode(dto.getUserCode());
        if (targetUser == null) {
            throw new BusinessException(ChatErrorCode.TARGET_USER_NOT_FOUND);
        }
        ChatConversationMember target = memberRepository.find(conv.getId(), targetUser.getId());
        if (target == null) {
            throw new BusinessException(ChatErrorCode.MEMBER_NOT_FOUND);
        }
        if (target.getRole() == MemberRole.OWNER) {
            throw new BusinessException(ChatErrorCode.CANNOT_CHANGE_OWNER_ROLE);
        }
        target.setRole(Boolean.TRUE.equals(dto.getGrant()) ? MemberRole.ADMIN : MemberRole.MEMBER);
        memberRepository.save(target);
    }

    /** 校验用户存在且启用，去重并排除操作者（按 code） */
    private List<SysUser> validateUsers(List<String> userCodes, String excludeUserCode) {
        if (userCodes == null || userCodes.isEmpty()) {
            throw new BusinessException(ChatErrorCode.MEMBER_LIST_EMPTY);
        }
        Set<String> distinct = new LinkedHashSet<>(userCodes);
        distinct.remove(excludeUserCode);
        if (distinct.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, SysUser> users = sysUserRepository.findByCodes(new ArrayList<>(distinct)).stream()
                .collect(Collectors.toMap(SysUser::getCode, Function.identity()));
        List<SysUser> result = new ArrayList<>();
        for (String code : distinct) {
            SysUser user = users.get(code);
            if (user == null || !user.isEnabled()) {
                throw new BusinessException(ChatErrorCode.TARGET_USER_DISABLED, code);
            }
            result.add(user);
        }
        return result;
    }

    private ChatConversation requireConversationByCode(String code) {
        ChatConversation conv = conversationRepository.findByCode(code);
        if (conv == null) {
            throw new BusinessException(ChatErrorCode.CONVERSATION_NOT_FOUND);
        }
        return conv;
    }

    @Override
    public OnlineMemberListVO listOnlineMembers(String conversationCode, Long userId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireMember(conv.getId(), userId);

        List<ChatConversationMember> members = memberRepository.listByConversation(conv.getId());
        if (members.isEmpty()) {
            OnlineMemberListVO empty = new OnlineMemberListVO();
            empty.setMembers(Collections.emptyList());
            empty.setTotal(0);
            empty.setOnlineCount(0);
            return empty;
        }

        Set<Long> onlineUserIds = sessionManager.getOnlineUserIds();
        List<Long> userIds = members.stream()
                .map(ChatConversationMember::getUserId)
                .collect(Collectors.toList());
        Map<Long, SysUser> userMap = sysUserRepository.findByIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity()));

        List<MemberVO> result = new ArrayList<>(members.size());
        int onlineCount = 0;
        for (ChatConversationMember m : members) {
            SysUser u = userMap.get(m.getUserId());
            if (u == null) continue;
            MemberVO vo = new MemberVO();
            vo.setUserCode(u.getCode());
            vo.setUsername(u.getUsername());
            vo.setNickname(u.getNickname());
            vo.setAvatar(u.getAvatar());
            vo.setRole(m.getRole().getValue());
            vo.setLastReadSeq(m.getLastReadSeq());
            boolean online = onlineUserIds.contains(u.getId());
            vo.setOnline(online);
            if (online) {
                onlineCount++;
            }
            result.add(vo);
        }

        OnlineMemberListVO vo = new OnlineMemberListVO();
        vo.setMembers(result);
        vo.setTotal(result.size());
        vo.setOnlineCount(onlineCount);
        return vo;
    }

    private ChatConversationMember requireMember(Long conversationId, Long userId) {
        ChatConversationMember member = memberRepository.find(conversationId, userId);
        if (member == null) {
            throw new BusinessException(ChatErrorCode.NOT_CONVERSATION_MEMBER);
        }
        return member;
    }

    /** 角色门槛校验：单聊无管理角色，一律拒绝 */
    private ChatConversationMember requireRole(ChatConversation conv, Long userId, MemberRole minRole) {
        ChatConversationMember member = requireMember(conv.getId(), userId);
        if (ConversationType.SINGLE == conv.getType() || !member.getRole().isAtLeast(minRole)) {
            throw new BusinessException(ChatErrorCode.OPERATION_DENIED);
        }
        return member;
    }
}