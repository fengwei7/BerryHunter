package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Data
public class SendMessageDTO {

    @NotBlank(message = "会话不能为空")
    private String conversationCode;

    /** 客户端幂等 id（UUID） */
    @NotBlank(message = "clientMsgId 不能为空")
    @Size(max = 64, message = "clientMsgId 过长")
    private String clientMsgId;

    /** 1文本 / 2图片 */
    @NotNull(message = "消息类型不能为空")
    private Integer contentType;

    /** 文本=原文；图片=JSON{fileCode,width,height,size} */
    @NotBlank(message = "消息内容不能为空")
    @Size(max = 4000, message = "消息内容过长")
    private String content;
}