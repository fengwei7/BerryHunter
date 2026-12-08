package com.berry.backend.modules.chat.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.enums.ConversationType;
import com.berry.backend.modules.chat.enums.ConversationVisibility;
import com.berry.backend.modules.chat.mapper.ChatConversationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

/**
 * 会话仓储
 */
@Repository
@RequiredArgsConstructor
public class ChatConversationRepository {

    private final ChatConversationMapper mapper;

    public ChatConversation findById(Long id) {
        return mapper.selectById(id);
    }

    public ChatConversation findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<ChatConversation>lambdaQuery()
                        .eq(ChatConversation::getCode, code)
        );
    }

    public ChatConversation findBySingleKey(String singleKey) {
        return mapper.selectOne(
                Wrappers.<ChatConversation>lambdaQuery()
                        .eq(ChatConversation::getSingleKey, singleKey)
        );
    }

    public List<ChatConversation> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectBatchIds(ids);
    }

    public void save(ChatConversation entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    /** 逻辑删除（解散） */
    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    /**
     * 取下一个 seq：递增 + 读回，调用方必须保证处于同一事务
     * （SQLite pool=1 串行；MySQL 靠 UPDATE 行锁）
     */
    public long nextSeq(Long conversationId) {
        mapper.incrLastSeq(conversationId);
        return mapper.selectLastSeq(conversationId);
    }

    public void updateLastMessageId(Long conversationId, Long messageId) {
        mapper.updateLastMessageId(conversationId, messageId);
    }

    /** 公开频道搜索（visibility 固定过滤公开，为私密频道预留） */
    public List<ChatConversation> searchPublicChannels(String keyword, int limit) {
        return mapper.selectList(
                Wrappers.<ChatConversation>lambdaQuery()
                        .eq(ChatConversation::getType, ConversationType.CHANNEL)
                        .eq(ChatConversation::getVisibility, ConversationVisibility.PUBLIC)
                        .like(keyword != null && !keyword.isEmpty(), ChatConversation::getName, keyword)
                        .orderByDesc(ChatConversation::getId)
                        .last("LIMIT " + limit)
        );
    }
}