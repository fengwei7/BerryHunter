package com.berry.backend.modules.chat.service.impl;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.TransactionUtils;
import com.berry.backend.modules.chat.constant.ChatConstants;
import com.berry.backend.modules.chat.convert.ChatConversationConvert;
import com.berry.backend.modules.chat.convert.ChatMessageConvert;
import com.berry.backend.modules.chat.dispatch.MessageDispatcher;
import com.berry.backend.modules.chat.dto.ChannelCreateDTO;
import com.berry.backend.modules.chat.dto.ConversationUpdateDTO;
import com.berry.backend.modules.chat.dto.GroupCreateDTO;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.ConversationVisibility;
import com.berry.backend.modules.chat.enums.JoinSource;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.exception.ChatErrorCode;
import com.berry.backend.modules.chat.repository.ChatConversationMemberRepository;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.repository.ChatMessageRepository;
import com.berry.backend.modules.chat.service.ChatConversationService;
import com.berry.backend.modules.chat.service.ChatMemberService;
import com.berry.backend.modules.chat.service.ChatMessageService;
import com.berry.backend.modules.chat.util.ConversationKeyUtils;
import com.berry.backend.modules.chat.vo.ChannelSearchVO;
import com.berry.backend.modules.chat.vo.ConversationVO;
import com.berry.backend.modules.chat.vo.MessageVO;
import com.berry.backend.modules.chat.websocket.WsTypeConstants;
import com.berry.backend.modules.chat.websocket.payload.ConversationEventPayload;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatConversationServiceImpl implements ChatConversationService {

    private final ChatConversationRepository conversationRepository;
    private final ChatConversationMemberRepository memberRepository;
    private final ChatMessageRepository messageRepository;
    private final SysUserRepository sysUserRepository;
    private final ChatConversationConvert conversationConvert;
    private final ChatMessageConvert messageConvert;
    private final ChatMemberService chatMemberService;
    private final ChatMessageService chatMessageService;
    private final MessageDispatcher messageDispatcher;
    private final CodeGenerator codeGenerator;
    private final TransactionUtils transactionUtils;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO createSingle(String targetUserCode, Long me) {
        SysUser target = sysUserRepository.findByCode(targetUserCode);
        if (target == null || !target.isEnabled()) {
            throw new BusinessException(ChatErrorCode.TARGET_USER_NOT_ENABLED);
        }
        if (target.getId().equals(me)) {
            throw new BusinessException(ChatErrorCode.SINGLE_CHAT_WITH_SELF);
        }

        String singleKey = ConversationKeyUtils.buildSingleKey(me, target.getId());
        ChatConversation conv = conversationRepository.findBySingleKey(singleKey);
        if (conv == null) {
            conv = new ChatConversation();
            conv.setCode(codeGenerator.get());
            conv.setType(ConversationType.SINGLE);
            conv.setSingleKey(singleKey);
            conv.setLastSeq(0L);
            conv.setVisibility(ConversationVisibility.PUBLIC);
            try {
                conversationRepository.save(conv);
            } catch (DuplicateKeyException e) {
                // 并发创建撞唯一键：查回已有会话
                conv = conversationRepository.findBySingleKey(singleKey);
                if (conv == null) {
                    throw e;
                }
            }
        }
        chatMemberService.join(me, conv, MemberRole.MEMBER, JoinSource.CREATE);
        chatMemberService.join(target.getId(), conv, MemberRole.MEMBER, JoinSource.CREATE);
        return buildVO(conv, memberRepository.find(conv.getId(), me));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO createGroup(GroupCreateDTO dto, Long me) {
        SysUser creator = requireEnabledUser(me);
        List<SysUser> members = validateMemberCodes(dto.getMemberCodes(), creator.getCode());
        if (members.size() + 1 > ChatConstants.GROUP_MAX_MEMBERS) {
            throw new BusinessException(ChatErrorCode.GROUP_MEMBER_LIMIT, ChatConstants.GROUP_MAX_MEMBERS);
        }

        ChatConversation conv = new ChatConversation();
        conv.setCode(codeGenerator.get());
        conv.setType(ConversationType.GROUP);
        conv.setName(dto.getName().trim());
        conv.setOwnerId(me);
        conv.setLastSeq(0L);
        conv.setVisibility(ConversationVisibility.PUBLIC);
        conversationRepository.save(conv);

        chatMemberService.join(me, conv, MemberRole.OWNER, JoinSource.CREATE);
        for (SysUser user : members) {
            chatMemberService.join(user.getId(), conv, MemberRole.MEMBER, JoinSource.CREATE);
        }
        String creatorName = creator.getNickname() != null ? creator.getNickname() : creator.getUsername();
        chatMessageService.sendTip(conv.getId(), creatorName + " 创建了群聊");
        return buildVO(conv, memberRepository.find(conv.getId(), me));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO createChannel(ChannelCreateDTO dto, Long me) {
        requireEnabledUser(me);
        ChatConversation conv = new ChatConversation();
        conv.setCode(codeGenerator.get());
        conv.setType(ConversationType.CHANNEL);
        conv.setName(dto.getName().trim());
        conv.setDescription(dto.getDescription());
        conv.setOwnerId(me);
        conv.setLastSeq(0L);
        conv.setVisibility(ConversationVisibility.PUBLIC);
        conversationRepository.save(conv);

        chatMemberService.join(me, conv, MemberRole.OWNER, JoinSource.CREATE);
        return buildVO(conv, memberRepository.find(conv.getId(), me));
    }

    @Override
    public List<ConversationVO> listMy(Long me) {
        List<ChatConversationMember> myMembers = memberRepository.listByUser(me);
        if (myMembers.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, ChatConversationMember> memberByConv = myMembers.stream()
                .collect(Collectors.toMap(ChatConversationMember::getConversationId, Function.identity()));
        List<ChatConversation> convs = conversationRepository.findByIds(new ArrayList<>(memberByConv.keySet()));
        if (convs.isEmpty()) {
            return Collections.emptyList();
        }

        // 批量预取最后消息（VO 与实体同序，zip 成 id->VO 映射，id 仅内部使用）
        List<Long> lastMessageIds = convs.stream()
                .map(ChatConversation::getLastMessageId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        List<com.berry.backend.modules.chat.entity.ChatMessage> lastMsgEntities = messageRepository.findByIds(lastMessageIds);
        List<MessageVO> lastMsgVOs = messageConvert.toVOList(lastMsgEntities);
        Map<Long, MessageVO> lastMessages = new java.util.HashMap<>();
        for (int i = 0; i < lastMsgEntities.size(); i++) {
            lastMessages.put(lastMsgEntities.get(i).getId(), lastMsgVOs.get(i));
        }

        // 批量预取单聊对方 + 群/频道拥有者
        Set<Long> userIds = new HashSet<>();
        for (ChatConversation conv : convs) {
            if (ConversationType.SINGLE == conv.getType()) {
                Long peerId = ConversationKeyUtils.parsePeerId(conv.getSingleKey(), me);
                if (peerId != null) {
                    userIds.add(peerId);
                }
            } else if (conv.getOwnerId() != null) {
                userIds.add(conv.getOwnerId());
            }
        }
        Map<Long, SysUser> users = sysUserRepository.findByIds(new ArrayList<>(userIds)).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity()));

        // 批量统计成员数（单聊固定为2，群/频道批量查）
        List<Long> groupConvIds = convs.stream()
                .filter(c -> ConversationType.SINGLE != c.getType())
                .map(ChatConversation::getId)
                .collect(Collectors.toList());
        Map<Long, Long> memberCounts = memberRepository.countByConversationIds(groupConvIds);

        List<ConversationVO> result = new ArrayList<>(convs.size());
        for (ChatConversation conv : convs) {
            ChatConversationMember myMember = memberByConv.get(conv.getId());
            SysUser peer = null;
            String ownerCode = null;
            if (ConversationType.SINGLE == conv.getType()) {
                peer = users.get(ConversationKeyUtils.parsePeerId(conv.getSingleKey(), me));
            } else if (conv.getOwnerId() != null) {
                SysUser owner = users.get(conv.getOwnerId());
                ownerCode = owner != null ? owner.getCode() : null;
            }
            MessageVO lastMessage = conv.getLastMessageId() != null
                    ? lastMessages.get(conv.getLastMessageId()) : null;
            Long memberCount = memberCounts.getOrDefault(conv.getId(),
                    ConversationType.SINGLE == conv.getType() ? 2L : 0L);
            result.add(conversationConvert.toVO(conv, myMember, peer, ownerCode, lastMessage, memberCount));
        }
        result.sort(Comparator.comparing(
                (ConversationVO vo) -> vo.getLastMessage() != null ? vo.getLastMessage().getCreateTime() : vo.getUpdateTime(),
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO update(String conversationCode, ConversationUpdateDTO dto, Long me) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireManageRole(conv, me, MemberRole.ADMIN);
        if (ConversationType.SINGLE == conv.getType()) {
            throw new BusinessException(ChatErrorCode.CONVERSATION_TYPE_NOT_SUPPORTED);
        }
        boolean renamed = false;
        if (StringUtils.hasText(dto.getName()) && !dto.getName().trim().equals(conv.getName())) {
            conv.setName(dto.getName().trim());
            renamed = true;
        }
        if (dto.getDescription() != null) {
            conv.setDescription(dto.getDescription());
        }
        conversationRepository.save(conv);
        if (renamed && ConversationType.GROUP == conv.getType()) {
            chatMessageService.sendTip(conv.getId(), "群名称已变更为「" + conv.getName() + "」");
        }
        return buildVO(conv, memberRepository.find(conv.getId(), me));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dissolve(String conversationCode, Long me) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireManageRole(conv, me, MemberRole.OWNER);
        // 先捕获成员列表：提交后成员行已删，dispatcher 查不到收件人
        List<Long> userIds = memberRepository.listUserIdsByConversation(conv.getId());
        memberRepository.removeAllByConversation(conv.getId());
        conversationRepository.deleteById(conv.getId());
        String code = conv.getCode();
        ConversationEventPayload payload = new ConversationEventPayload(code);
        transactionUtils.afterCommit(() -> {
            for (Long userId : userIds) {
                messageDispatcher.dispatchToUser(userId, WsTypeConstants.CONV_DISSOLVED, payload);
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void quit(String conversationCode, Long me) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        ChatConversationMember member = memberRepository.find(conv.getId(), me);
        if (member == null) {
            throw new BusinessException(ChatErrorCode.NOT_CONVERSATION_MEMBER);
        }
        if (member.getRole() == MemberRole.OWNER) {
            throw new BusinessException(ChatErrorCode.OWNER_CANNOT_QUIT);
        }
        memberRepository.remove(conv.getId(), me);
        if (ConversationType.GROUP == conv.getType()) {
            SysUser user = sysUserRepository.findById(me);
            String name = user != null && user.getNickname() != null ? user.getNickname()
                    : (user != null ? user.getUsername() : String.valueOf(me));
            chatMessageService.sendTip(conv.getId(), name + " 退出了群聊");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO subscribe(String conversationCode, String inviteCode, Long me) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        if (ConversationType.CHANNEL != conv.getType()) {
            throw new BusinessException(ChatErrorCode.ONLY_CHANNEL_CAN_SUBSCRIBE);
        }
        if (ConversationVisibility.PUBLIC != conv.getVisibility()) {
            // 预留：将来私密频道凭 inviteCode 走 chat_invite 校验
            throw new BusinessException(ChatErrorCode.CHANNEL_SUBSCRIBE_DENIED);
        }
        requireEnabledUser(me);
        chatMemberService.join(me, conv, MemberRole.MEMBER, JoinSource.SUBSCRIBE);
        return buildVO(conv, memberRepository.find(conv.getId(), me));
    }

    @Override
    public List<ChannelSearchVO> searchChannels(String keyword, Long me) {
        List<ChatConversation> channels = conversationRepository.searchPublicChannels(keyword, 20);
        if (channels.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> channelIds = channels.stream()
                .map(ChatConversation::getId)
                .collect(Collectors.toList());
        Map<Long, Long> memberCounts = memberRepository.countByConversationIds(channelIds);
        Map<Long, ChatConversationMember> myMemberships = memberRepository.listByUser(me).stream()
                .filter(m -> channelIds.contains(m.getConversationId()))
                .collect(Collectors.toMap(ChatConversationMember::getConversationId, Function.identity(), (a, b) -> a));

        List<ChannelSearchVO> result = new ArrayList<>(channels.size());
        for (ChatConversation channel : channels) {
            ChannelSearchVO vo = new ChannelSearchVO();
            vo.setCode(channel.getCode());
            vo.setName(channel.getName());
            vo.setDescription(channel.getDescription());
            vo.setMemberCount(memberCounts.getOrDefault(channel.getId(), 0L));
            vo.setSubscribed(myMemberships.containsKey(channel.getId()));
            result.add(vo);
        }
        return result;
    }

    private ConversationVO buildVO(ChatConversation conv, ChatConversationMember myMember) {
        SysUser peer = null;
        String ownerCode = null;
        if (ConversationType.SINGLE == conv.getType() && myMember != null) {
            Long peerId = ConversationKeyUtils.parsePeerId(conv.getSingleKey(), myMember.getUserId());
            peer = peerId != null ? sysUserRepository.findById(peerId) : null;
        } else if (conv.getOwnerId() != null) {
            SysUser owner = sysUserRepository.findById(conv.getOwnerId());
            ownerCode = owner != null ? owner.getCode() : null;
        }
        MessageVO lastMessage = conv.getLastMessageId() != null
                ? messageConvert.toVO(messageRepository.findById(conv.getLastMessageId())) : null;
        Long memberCount = ConversationType.SINGLE == conv.getType()
                ? 2L : memberRepository.countByConversation(conv.getId());
        return conversationConvert.toVO(conv, myMember, peer, ownerCode, lastMessage, memberCount);
    }

    private List<SysUser> validateMemberCodes(List<String> memberCodes, String excludeUserCode) {
        if (memberCodes == null || memberCodes.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> distinct = new LinkedHashSet<>(memberCodes);
        distinct.remove(excludeUserCode);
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

    private SysUser requireEnabledUser(Long userId) {
        SysUser user = sysUserRepository.findById(userId);
        if (user == null || !user.isEnabled()) {
            throw new BusinessException(ChatErrorCode.TARGET_USER_NOT_ENABLED);
        }
        return user;
    }

    private ChatConversation requireConversationByCode(String code) {
        ChatConversation conv = conversationRepository.findByCode(code);
        if (conv == null) {
            throw new BusinessException(ChatErrorCode.CONVERSATION_NOT_FOUND);
        }
        return conv;
    }

    private void requireManageRole(ChatConversation conv, Long userId, MemberRole minRole) {
        ChatConversationMember member = memberRepository.find(conv.getId(), userId);
        if (member == null) {
            throw new BusinessException(ChatErrorCode.NOT_CONVERSATION_MEMBER);
        }
        if (ConversationType.SINGLE == conv.getType() || !member.getRole().isAtLeast(minRole)) {
            throw new BusinessException(ChatErrorCode.OPERATION_DENIED);
        }
    }

}