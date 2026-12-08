package com.berry.backend.modules.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.berry.backend.modules.chat.entity.ChatConversationMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface ChatConversationMemberMapper extends BaseMapper<ChatConversationMember> {

    /**
     * 含逻辑删除行的查询：唯一键 (conversation_id, user_id) 不含 deleted，
     * 重新加入时必须先找到旧行"复活"，否则 INSERT 撞唯一约束。
     * 原生 SQL 故意绕过 @TableLogic 自动过滤。
     */
    @Select("SELECT * FROM t_chat_conversation_member WHERE conversation_id = #{convId} AND user_id = #{userId}")
    ChatConversationMember selectAnyByConvAndUser(@Param("convId") Long convId, @Param("userId") Long userId);

    /** 复活已逻辑删除的成员行（重置角色与已读水位） */
    @Update("UPDATE t_chat_conversation_member SET deleted = 0, role = #{role}, last_read_seq = #{lastReadSeq}, "
            + "update_time = #{updateTime}, version = version + 1 WHERE id = #{id}")
    int revive(@Param("id") Long id, @Param("role") Integer role,
               @Param("lastReadSeq") Long lastReadSeq, @Param("updateTime") LocalDateTime updateTime);

    /** 已读水位只增不减：条件 UPDATE，两库通用 */
    @Update("UPDATE t_chat_conversation_member SET last_read_seq = #{readSeq} "
            + "WHERE conversation_id = #{convId} AND user_id = #{userId} AND last_read_seq < #{readSeq} AND deleted = 0")
    int raiseReadSeq(@Param("convId") Long convId, @Param("userId") Long userId, @Param("readSeq") Long readSeq);
}