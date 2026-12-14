package com.berry.backend.modules.chat.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.chat.entity.ChatMessage;
import com.berry.backend.modules.chat.enums.MessageStatus;
import com.berry.backend.modules.chat.mapper.ChatMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息仓储
 */
@Repository
@RequiredArgsConstructor
public class ChatMessageRepository {

    private final ChatMessageMapper mapper;

    public ChatMessage findById(Long id) {
        return mapper.selectById(id);
    }

    public ChatMessage findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getCode, code)
        );
    }

    public List<ChatMessage> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return mapper.selectBatchIds(ids);
    }

    public ChatMessage findByClientMsgId(Long conversationId, Long senderId, String clientMsgId) {
        return mapper.selectOne(
                Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .eq(ChatMessage::getSenderId, senderId)
                        .eq(ChatMessage::getClientMsgId, clientMsgId)
        );
    }

    public void save(ChatMessage entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    /** 向上翻页：seq < beforeSeq，取最近 limit 条后按 seq 升序返回 */
    public List<ChatMessage> pageBefore(Long conversationId, Long beforeSeq, int limit) {
        List<ChatMessage> list = mapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .lt(beforeSeq != null, ChatMessage::getSeq, beforeSeq)
                        .orderByDesc(ChatMessage::getSeq)
                        .last("LIMIT " + limit)
        );
        java.util.Collections.reverse(list);
        return list;
    }

    /** 增量补拉：seq > afterSeq，seq 升序 */
    public List<ChatMessage> listAfter(Long conversationId, Long afterSeq, int limit) {
        return mapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .gt(afterSeq != null, ChatMessage::getSeq, afterSeq)
                        .orderByAsc(ChatMessage::getSeq)
                        .last("LIMIT " + limit)
        );
    }

    /** 撤回增量补偿：指定时间之后被撤回的消息 code */
    public List<ChatMessage> listRecalledSince(Long conversationId, LocalDateTime since) {
        return mapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                        .select(ChatMessage::getCode)
                        .eq(ChatMessage::getConversationId, conversationId)
                        .eq(ChatMessage::getStatus, MessageStatus.RECALLED)
                        .gt(since != null, ChatMessage::getRecallTime, since)
        );
    }

    /**
     * 关键词搜索历史消息（SQLite LIKE / MySQL 扩展可替换为全文检索）
     */
    public List<ChatMessage> search(Long conversationId, String keyword, int limit) {
        return mapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .eq(ChatMessage::getStatus, MessageStatus.NORMAL)
                        .like(ChatMessage::getContent, keyword)
                        .orderByDesc(ChatMessage::getSeq)
                        .last("LIMIT " + limit)
        );
    }
}