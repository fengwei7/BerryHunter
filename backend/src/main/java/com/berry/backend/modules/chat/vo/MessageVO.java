package com.berry.backend.modules.chat.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息 VO：以 code 对外；图片 content 组装时注入 url（存储迁移透明）
 */
@Data
public class MessageVO {

    private String code;

    private String conversationCode;

    private Long seq;

    private String senderCode;

    /** 发送者昵称（tip 为 null） */
    private String senderName;

    private String senderAvatar;

    private String clientMsgId;

    private Integer contentType;

    /** 文本=原文；图片=JSON{fileCode,url,width,height,size}；tip=提示文案；已撤回=null */
    private String content;

    private Integer status;

    private LocalDateTime recallTime;

    private LocalDateTime createTime;
}