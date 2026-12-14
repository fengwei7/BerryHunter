package com.berry.backend.modules.chat.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.mapper.ChatConversationMemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 会话成员仓储
 */
@Repository
@RequiredArgsConstructor
public class ChatConversationMemberRepository {

    private final ChatConversationMemberMapper mapper;

    /** 查有效成员（自动过滤逻辑删除） */
    public ChatConversationMember find(Long conversationId, Long userId) {
        return mapper.selectOne(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .eq(ChatConversationMember::getConversationId, conversationId)
                        .eq(ChatConversationMember::getUserId, userId)
        );
    }

    public List<ChatConversationMember> listByConversation(Long conversationId) {
        return mapper.selectList(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .eq(ChatConversationMember::getConversationId, conversationId)
                        .orderByAsc(ChatConversationMember::getRole)
        );
    }

    public List<ChatConversationMember> listByUser(Long userId) {
        return mapper.selectList(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .eq(ChatConversationMember::getUserId, userId)
        );
    }

    public List<Long> listUserIdsByConversation(Long conversationId) {
        List<ChatConversationMember> members = mapper.selectList(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .select(ChatConversationMember::getUserId)
                        .eq(ChatConversationMember::getConversationId, conversationId)
        );
        if (members.isEmpty()) {
            return Collections.emptyList();
        }
        return members.stream().map(ChatConversationMember::getUserId).collect(java.util.stream.Collectors.toList());
    }

    /**
     * 加入或复活：唯一键不含 deleted，退出/被踢后重新加入必须复活旧行，
     * 否则 INSERT 撞唯一约束。新加入/复活均把已读水位置为当前 lastSeq（历史不计未读）。
     */
    public void joinOrRevive(Long conversationId, Long userId, MemberRole role, long currentSeq) {
        ChatConversationMember any = mapper.selectAnyByConvAndUser(conversationId, userId);
        if (any == null) {
            ChatConversationMember member = new ChatConversationMember();
            member.setConversationId(conversationId);
            member.setUserId(userId);
            member.setRole(role);
            member.setLastReadSeq(currentSeq);
            mapper.insert(member);
        } else if (Integer.valueOf(1).equals(any.getDeleted())) {
            mapper.revive(any.getId(), role.getValue(), currentSeq, LocalDateTime.now());
        }
        // 已是有效成员则幂等跳过
    }

    public void save(ChatConversationMember entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    /** 退出/被踢：逻辑删除 */
    public void remove(Long conversationId, Long userId) {
        mapper.delete(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .eq(ChatConversationMember::getConversationId, conversationId)
                        .eq(ChatConversationMember::getUserId, userId)
        );
    }

    /** 解散时清空全部成员 */
    public void removeAllByConversation(Long conversationId) {
        mapper.delete(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .eq(ChatConversationMember::getConversationId, conversationId)
        );
    }

    /** 已读上报：水位只增不减，返回是否实际更新 */
    public boolean raiseReadSeq(Long conversationId, Long userId, Long readSeq) {
        return mapper.raiseReadSeq(conversationId, userId, readSeq) > 0;
    }

    public long countByConversation(Long conversationId) {
        return mapper.selectCount(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .eq(ChatConversationMember::getConversationId, conversationId)
        );
    }

    /**
     * 批量统计多个会话的成员数，返回 conversationId -> count 映射
     */
    public Map<Long, Long> countByConversationIds(List<Long> conversationIds) {
        if (conversationIds == null || conversationIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // MyBatis-Plus 不支持 GROUP BY 的 lambdaQuery，用自定义 SQL 或内存聚合
        // 这里用内存聚合：先批量查成员，再按 conversationId 分组计数
        List<ChatConversationMember> members = mapper.selectList(
                Wrappers.<ChatConversationMember>lambdaQuery()
                        .in(ChatConversationMember::getConversationId, conversationIds)
        );
        return members.stream()
                .collect(Collectors.groupingBy(ChatConversationMember::getConversationId, Collectors.counting()));
    }
}