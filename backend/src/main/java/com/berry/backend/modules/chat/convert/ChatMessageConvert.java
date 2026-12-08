package com.berry.backend.modules.chat.convert;

import com.berry.backend.modules.chat.constant.ChatConstants;
import com.berry.backend.modules.chat.dto.ImageMessageContent;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.entity.ChatMessage;
import com.berry.backend.modules.chat.enums.MessageContentType;
import com.berry.backend.modules.chat.enums.MessageStatus;
import com.berry.backend.modules.chat.repository.ChatConversationRepository;
import com.berry.backend.modules.chat.vo.MessageVO;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysFileRepository;
import com.berry.backend.modules.system.repository.SysUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 消息 VO 组装：批量预取发送者/会话/文件避免 N+1；对外仅暴露 code。
 * 图片 content 只存 fileCode，组装时注入 url（存储迁移对历史消息透明）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessageConvert {

    private final SysUserRepository sysUserRepository;
    private final SysFileRepository sysFileRepository;
    private final ChatConversationRepository conversationRepository;
    private final ObjectMapper objectMapper;

    public MessageVO toVO(ChatMessage message) {
        if (message == null) {
            return null;
        }
        return toVOList(Collections.singletonList(message)).get(0);
    }

    public List<MessageVO> toVOList(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> senderIds = new HashSet<>();
        Set<Long> convIds = new HashSet<>();
        Set<String> fileCodes = new HashSet<>();
        for (ChatMessage message : messages) {
            if (message.getSenderId() != null && message.getSenderId() != ChatConstants.TIP_SENDER_ID) {
                senderIds.add(message.getSenderId());
            }
            convIds.add(message.getConversationId());
            String fileCode = extractFileCode(message);
            if (fileCode != null) {
                fileCodes.add(fileCode);
            }
        }
        Map<Long, SysUser> users = sysUserRepository.findByIds(new ArrayList<>(senderIds)).stream()
                .collect(Collectors.toMap(SysUser::getId, Function.identity()));
        Map<Long, String> convCodes = conversationRepository.findByIds(new ArrayList<>(convIds)).stream()
                .collect(Collectors.toMap(ChatConversation::getId, ChatConversation::getCode));
        Map<String, SysFile> files = sysFileRepository.findAllByCodes(new ArrayList<>(fileCodes)).stream()
                .collect(Collectors.toMap(SysFile::getCode, Function.identity()));

        List<MessageVO> result = new ArrayList<>(messages.size());
        for (ChatMessage message : messages) {
            result.add(buildVO(message, users, convCodes, files));
        }
        return result;
    }

    private MessageVO buildVO(ChatMessage message, Map<Long, SysUser> users,
                              Map<Long, String> convCodes, Map<String, SysFile> files) {
        MessageVO vo = new MessageVO();
        vo.setCode(message.getCode());
        vo.setConversationCode(convCodes.get(message.getConversationId()));
        vo.setSeq(message.getSeq());
        vo.setClientMsgId(message.getClientMsgId());
        vo.setContentType(message.getContentType() != null ? message.getContentType().getValue() : null);
        vo.setStatus(message.getStatus() != null ? message.getStatus().getValue() : null);
        vo.setRecallTime(message.getRecallTime());
        vo.setCreateTime(message.getCreateTime());

        SysUser sender = users.get(message.getSenderId());
        if (sender != null) {
            vo.setSenderCode(sender.getCode());
            vo.setSenderName(sender.getNickname() != null ? sender.getNickname() : sender.getUsername());
            vo.setSenderAvatar(sender.getAvatar());
        }

        // 已撤回消息不下发内容
        if (MessageStatus.RECALLED == message.getStatus()) {
            vo.setContent(null);
            return vo;
        }

        if (MessageContentType.IMAGE == message.getContentType()) {
            vo.setContent(injectFileUrl(message.getContent(), files));
        } else {
            vo.setContent(message.getContent());
        }
        return vo;
    }

    /** 图片 content 注入 url */
    private String injectFileUrl(String content, Map<String, SysFile> files) {
        try {
            ImageMessageContent parsed = objectMapper.readValue(content, ImageMessageContent.class);
            SysFile file = parsed.getFileCode() != null ? files.get(parsed.getFileCode()) : null;
            if (file != null) {
                parsed.setUrl(file.getUrl());
            }
            return objectMapper.writeValueAsString(parsed);
        } catch (Exception e) {
            log.warn("图片消息 content 解析失败: {}", content);
            return content;
        }
    }

    private String extractFileCode(ChatMessage message) {
        if (MessageContentType.IMAGE != message.getContentType() || message.getContent() == null) {
            return null;
        }
        try {
            return objectMapper.readValue(message.getContent(), ImageMessageContent.class).getFileCode();
        } catch (Exception e) {
            return null;
        }
    }
}