package com.berry.backend.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.modules.chat.enums.MessageContentType;
import com.berry.backend.modules.chat.enums.MessageStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 消息实体：读扩散模型，会话内一份，seq 单调递增
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_chat_message")
public class ChatMessage extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 对外唯一编码（UUID），不暴露自增 id */
    private String code;

    private Long conversationId;

    /** 会话内序号 */
    private Long seq;

    /** tip 消息为 0 */
    private Long senderId;

    /** 客户端幂等 id；tip 由服务端生成 */
    private String clientMsgId;

    /** 1文本 / 2图片 / 3tip */
    private MessageContentType contentType;

    /** 文本=原文；图片=JSON{fileId,width,height,size}；tip=提示文案 */
    private String content;

    /** 0正常 / 1已撤回 */
    private MessageStatus status;

    /** 撤回时间（增量补偿用） */
    private LocalDateTime recallTime;

    /** 预留：@提醒的 userId JSON 数组 */
    private String mentionedUserIds;
}