package com.berry.backend.modules.chat.service.impl;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.chat.exception.ChatErrorCode;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.TransactionUtils;
import com.berry.backend.modules.chat.constant.ChatConstants;
import com.berry.backend.modules.chat.convert.ChatMessageConvert;
import com.berry.backend.modules.chat.dispatch.MessageDispatcher;
import com.berry.backend.modules.chat.dto.ImageMessageContent;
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
import com.berry.backend.modules.chat.service.ChatMessageService;
import com.berry.backend.modules.chat.util.ConversationKeyUtils;
import com.berry.backend.modules.chat.vo.MessageVO;
import com.berry.backend.modules.chat.websocket.WsTypeConstants;
import com.berry.backend.modules.chat.websocket.payload.MessageRecalledPayload;
import com.berry.backend.modules.chat.websocket.payload.ReadUpdatePayload;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import com.berry.backend.modules.system.service.SysFileService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 消息服务：发送/翻页/撤回/已读，WS 与 HTTP 共用同一套权限校验。
 * 对外一律以 code 标识会话/消息/用户，内部关联仍用 id。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMessageServiceImpl implements ChatMessageService {

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final ChatConversationMemberRepository memberRepository;
    private final SysFileService sysFileService;
    private final SysUserRepository sysUserRepository;
    private final ChatMessageConvert messageConvert;
    private final MessageDispatcher messageDispatcher;
    private final CodeGenerator codeGenerator;
    private final ObjectMapper objectMapper;
    private final TransactionUtils transactionUtils;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO send(SendMessageDTO dto, Long senderId) {
        ChatConversation conv = requireConversationByCode(dto.getConversationCode());
        ChatConversationMember member = requireMember(conv.getId(), senderId);
        checkSendPermission(conv, member);

        MessageContentType contentType = MessageContentType.of(dto.getContentType());
        if (contentType == null || MessageContentType.TIP == contentType) {
            throw new BusinessException(ChatErrorCode.MESSAGE_TYPE_NOT_SUPPORTED);
        }
        String content = normalizeContent(dto, contentType, senderId);

        // 幂等预检：重发同一 clientMsgId 直接返回已有消息
        ChatMessage existing = messageRepository.findByClientMsgId(conv.getId(), senderId, dto.getClientMsgId());
        if (existing != null) {
            return messageConvert.toVO(existing);
        }

        ChatMessage message;
        try {
            message = persistMessage(conv.getId(), senderId, dto.getClientMsgId(), contentType, content);
        } catch (DuplicateKeyException e) {
            // 并发重发撞唯一约束：查回已有消息（seq 可能出现空洞，seq 只保证单调不保证连续）
            ChatMessage duplicate = messageRepository.findByClientMsgId(conv.getId(), senderId, dto.getClientMsgId());
            if (duplicate == null) {
                throw e;
            }
            return messageConvert.toVO(duplicate);
        }

        MessageVO vo = messageConvert.toVO(message);
        transactionUtils.afterCommit(() -> messageDispatcher.dispatchToConversation(conv.getId(), WsTypeConstants.MSG_NEW, vo));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendTip(Long conversationId, String text) {
        ChatMessage message = persistMessage(conversationId, ChatConstants.TIP_SENDER_ID,
                ChatConstants.TIP_CLIENT_MSG_ID_PREFIX + UUID.randomUUID(), MessageContentType.TIP, text);
        MessageVO vo = messageConvert.toVO(message);
        transactionUtils.afterCommit(() -> messageDispatcher.dispatchToConversation(conversationId, WsTypeConstants.MSG_NEW, vo));
    }

    @Override
    public List<MessageVO> page(String conversationCode, Long beforeSeq, Long afterSeq, Integer limit, Long userId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireMember(conv.getId(), userId);
        if (beforeSeq != null && afterSeq != null) {
            throw new BusinessException(ChatErrorCode.SEQ_PARAM_CONFLICT);
        }
        int safeLimit = limit == null ? 20 : Math.min(Math.max(limit, 1), 100);
        List<ChatMessage> messages = afterSeq != null
                ? messageRepository.listAfter(conv.getId(), afterSeq, safeLimit)
                : messageRepository.pageBefore(conv.getId(), beforeSeq, safeLimit);
        return messageConvert.toVOList(messages);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recall(String conversationCode, String messageCode, Long operatorId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        ChatConversationMember operator = requireMember(conv.getId(), operatorId);

        ChatMessage message = messageRepository.findByCode(messageCode);
        if (message == null || !message.getConversationId().equals(conv.getId())) {
            throw new BusinessException(ChatErrorCode.MESSAGE_NOT_FOUND);
        }
        if (MessageStatus.RECALLED == message.getStatus()) {
            throw new BusinessException(ChatErrorCode.MESSAGE_ALREADY_RECALL);
        }
        if (MessageContentType.TIP == message.getContentType()) {
            throw new BusinessException(ChatErrorCode.SYSTEM_MESSAGE_CANNOT_RECALL);
        }

        boolean isSelf = message.getSenderId().equals(operatorId);
        boolean withinLimit = message.getCreateTime() != null
                && message.getCreateTime().plusMinutes(ChatConstants.RECALL_LIMIT_MINUTES).isAfter(LocalDateTime.now());
        boolean privileged;
        if (ConversationType.GROUP == conv.getType()) {
            privileged = operator.getRole().isAtLeast(MemberRole.ADMIN);
        } else if (ConversationType.CHANNEL == conv.getType()) {
            privileged = operator.getRole() == MemberRole.OWNER;
        } else {
            privileged = false;
        }
        if (!(isSelf && withinLimit) && !privileged) {
            throw new BusinessException(ChatErrorCode.RECALL_TIME_LIMIT, ChatConstants.RECALL_LIMIT_MINUTES);
        }

        message.setStatus(MessageStatus.RECALLED);
        message.setContent(null);
        message.setRecallTime(LocalDateTime.now());
        messageRepository.save(message);

        MessageRecalledPayload payload = new MessageRecalledPayload(conv.getCode(), message.getCode(),
                message.getSeq(), userCode(operatorId));
        transactionUtils.afterCommit(() -> messageDispatcher.dispatchToConversation(conv.getId(), WsTypeConstants.MSG_RECALLED, payload));
    }

    @Override
    public List<String> recalledSince(String conversationCode, LocalDateTime since, Long userId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireMember(conv.getId(), userId);
        return messageRepository.listRecalledSince(conv.getId(), since).stream()
                .map(ChatMessage::getCode)
                .collect(Collectors.toList());
    }

    @Override
    public void reportRead(String conversationCode, Long readSeq, Long userId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireMember(conv.getId(), userId);
        if (readSeq == null || readSeq < 0) {
            throw new BusinessException(ChatErrorCode.READ_SEQ_INVALID);
        }
        long clamped = Math.min(readSeq, conv.getLastSeq() != null ? conv.getLastSeq() : 0L);
        boolean raised = memberRepository.raiseReadSeq(conv.getId(), userId, clamped);

        // 单聊把已读水位推给对方（用于"已读"展示）
        if (raised && ConversationType.SINGLE == conv.getType()) {
            Long peerId = ConversationKeyUtils.parsePeerId(conv.getSingleKey(), userId);
            if (peerId != null) {
                ReadUpdatePayload payload = new ReadUpdatePayload(conv.getCode(), userCode(userId), clamped);
                messageDispatcher.dispatchToUser(peerId, WsTypeConstants.READ_UPDATE, payload);
            }
        }
    }

    @Override
    public List<MessageVO> search(String conversationCode, String keyword, Integer limit, Long userId) {
        ChatConversation conv = requireConversationByCode(conversationCode);
        requireMember(conv.getId(), userId);
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new BusinessException(ChatErrorCode.SEARCH_KEYWORD_EMPTY);
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > ChatConstants.TEXT_MAX_LENGTH) {
            throw new BusinessException(ChatErrorCode.MESSAGE_TOO_LONG, ChatConstants.TEXT_MAX_LENGTH);
        }
        int safeLimit = limit == null ? 50 : Math.min(Math.max(limit, 1), 100);
        List<ChatMessage> messages = messageRepository.search(conv.getId(), trimmed, safeLimit);
        return messageConvert.toVOList(messages);
    }

    /**
     * 落库：seq 递增 + INSERT + 冗余 last_message_id，必须处于同一事务
     * （SQLite pool=1 串行；MySQL 靠 UPDATE 行锁至提交）
     */
    private ChatMessage persistMessage(Long conversationId, Long senderId, String clientMsgId,
                                       MessageContentType contentType, String content) {
        long seq = conversationRepository.nextSeq(conversationId);
        ChatMessage message = new ChatMessage();
        message.setCode(codeGenerator.get());
        message.setConversationId(conversationId);
        message.setSeq(seq);
        message.setSenderId(senderId);
        message.setClientMsgId(clientMsgId);
        message.setContentType(contentType);
        message.setContent(content);
        message.setStatus(MessageStatus.NORMAL);
        messageRepository.save(message);
        conversationRepository.updateLastMessageId(conversationId, message.getId());
        return message;
    }

    /** 发言权限单点收口（禁言等将来在此追加判断） */
    private void checkSendPermission(ChatConversation conv, ChatConversationMember member) {
        if (ConversationType.CHANNEL == conv.getType() && !member.getRole().isAtLeast(MemberRole.ADMIN)) {
            throw new BusinessException(ChatErrorCode.CHANNEL_PUBLISH_DENIED);
        }
    }

    /** 内容校验与规范化：文本限长；图片校验 fileCode 归属并重存为服务端可信 JSON */
    private String normalizeContent(SendMessageDTO dto, MessageContentType contentType, Long senderId) {
        if (MessageContentType.TEXT == contentType) {
            String text = dto.getContent().trim();
            if (text.isEmpty()) {
                throw new BusinessException(ChatErrorCode.MESSAGE_CONTENT_EMPTY);
            }
            if (text.length() > ChatConstants.TEXT_MAX_LENGTH) {
                throw new BusinessException(ChatErrorCode.MESSAGE_TOO_LONG, ChatConstants.TEXT_MAX_LENGTH);
            }
            return text;
        }
        if (MessageContentType.IMAGE == contentType) {
            JsonNode node;
            try {
                node = objectMapper.readTree(dto.getContent());
            } catch (Exception e) {
                throw new BusinessException(ChatErrorCode.IMAGE_FORMAT_INVALID, e);
            }
            if (!node.hasNonNull("fileCode")) {
                throw new BusinessException(ChatErrorCode.IMAGE_MISSING_FILE_CODE);
            }
            SysFile file = sysFileService.requireOwnFile(node.get("fileCode").asText(), senderId);
            ImageMessageContent normalized = new ImageMessageContent(file.getCode(), null,
                    node.path("width").asInt(0), node.path("height").asInt(0), file.getSize());
            try {
                return objectMapper.writeValueAsString(normalized);
            } catch (Exception e) {
                throw new BusinessException(ChatErrorCode.IMAGE_FORMAT_INVALID, e);
            }
        }
        throw new BusinessException(ChatErrorCode.MESSAGE_TYPE_NOT_SUPPORTED);
    }

    private ChatConversation requireConversationByCode(String code) {
        ChatConversation conv = conversationRepository.findByCode(code);
        if (conv == null) {
            throw new BusinessException(ChatErrorCode.CONVERSATION_NOT_FOUND);
        }
        return conv;
    }

    private ChatConversationMember requireMember(Long conversationId, Long userId) {
        ChatConversationMember member = memberRepository.find(conversationId, userId);
        if (member == null) {
            throw new BusinessException(ChatErrorCode.NOT_CONVERSATION_MEMBER);
        }
        return member;
    }

    private String userCode(Long userId) {
        SysUser user = sysUserRepository.findById(userId);
        return user != null ? user.getCode() : null;
    }

}