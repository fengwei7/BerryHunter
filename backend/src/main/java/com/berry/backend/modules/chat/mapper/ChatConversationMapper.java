package com.berry.backend.modules.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.berry.backend.modules.chat.entity.ChatConversation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ChatConversationMapper extends BaseMapper<ChatConversation> {

    /**
     * seq 水位递增：自定义 SQL 绕开 @Version 乐观锁，避免热点行版本冲突。
     * 必须与 selectLastSeq 在同一事务内调用（MySQL 靠行锁保证并发正确）。
     */
    @Update("UPDATE t_chat_conversation SET last_seq = last_seq + 1 WHERE id = #{id} AND deleted = 0")
    int incrLastSeq(@Param("id") Long id);

    @Select("SELECT last_seq FROM t_chat_conversation WHERE id = #{id}")
    Long selectLastSeq(@Param("id") Long id);

    /** 冗余最后一条消息 id（发消息事务内更新，同样绕开 @Version） */
    @Update("UPDATE t_chat_conversation SET last_message_id = #{messageId} WHERE id = #{id} AND deleted = 0")
    int updateLastMessageId(@Param("id") Long id, @Param("messageId") Long messageId);
}