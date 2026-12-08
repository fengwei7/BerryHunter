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
import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.service.ChatMemberService;
import com.berry.backend.modules.chat.service.ChatMessageService;
import com.berry.backend.modules.chat.vo.MemberVO;
import com.berry.backend.modules.chat.websocket.WsTypeConstants;
import com.berry.backend.modules.chat.websocket.payload.ConversationEventPayload;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
            throw new BusinessException(400, "单聊不支持邀请成员");
        }
        SysUser operator = sysUserRepository.findById(operatorId);
        List<SysUser> users = validateUsers(userCodes, operator != null ? operator.getCode() : null);

        if (ConversationType.GROUP == conv.getType()) {
            long current = memberRepository.countByConversation(conv.getId());
            if (current + users.size() > ChatConstants.GROUP_MAX_MEMBERS) {
                throw new BusinessException(400, "群成员不能超过 " + ChatConstants.GROUP_MAX_MEMBERS + " 人");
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
            throw new BusinessException(404, "目标用户不存在");
        }
        Long targetUserId = targetUser.getId();
        if (targetUserId.equals(operatorId)) {
            throw new BusinessException(400, "踢出自己请使用退出");
        }
        ChatConversationMember target = memberRepository.find(conv.getId(), targetUserId);
        if (target == null) {
            throw new BusinessException(404, "目标不是会话成员");
        }
        if (target.getRole() == MemberRole.OWNER) {
            throw new BusinessException(403, "不能移除拥有者");
        }
        if (target.getRole().isAtLeast(MemberRole.ADMIN) && !operator.getRole().isAtLeast(MemberRole.OWNER)) {
            throw new BusinessException(403, "只有拥有者可以移除管理员");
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
            throw new BusinessException(404, "目标用户不存在");
        }
        ChatConversationMember target = memberRepository.find(conv.getId(), targetUser.getId());
        if (target == null) {
            throw new BusinessException(404, "目标不是会话成员");
        }
        if (target.getRole() == MemberRole.OWNER) {
            throw new BusinessException(400, "不能变更拥有者角色");
        }
        target.setRole(Boolean.TRUE.equals(dto.getGrant()) ? MemberRole.ADMIN : MemberRole.MEMBER);
        memberRepository.save(target);
    }

    /** 校验用户存在且启用，去重并排除操作者（按 code） */
    private List<SysUser> validateUsers(List<String> userCodes, String excludeUserCode) {
        if (userCodes == null || userCodes.isEmpty()) {
            throw new BusinessException(400, "成员列表不能为空");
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
                throw new BusinessException(400, "用户不存在或已禁用: " + code);
            }
            result.add(user);
        }
        return result;
    }

    private ChatConversation requireConversationByCode(String code) {
        ChatConversation conv = conversationRepository.findByCode(code);
        if (conv == null) {
            throw new BusinessException(404, "会话不存在");
        }
        return conv;
    }

    private ChatConversationMember requireMember(Long conversationId, Long userId) {
        ChatConversationMember member = memberRepository.find(conversationId, userId);
        if (member == null) {
            throw new BusinessException(403, "不是会话成员");
        }
        return member;
    }

    /** 角色门槛校验：单聊无管理角色，一律拒绝 */
    private ChatConversationMember requireRole(ChatConversation conv, Long userId, MemberRole minRole) {
        ChatConversationMember member = requireMember(conv.getId(), userId);
        if (ConversationType.SINGLE == conv.getType() || !member.getRole().isAtLeast(minRole)) {
            throw new BusinessException(403, "无权执行该操作");
        }
        return member;
    }
}