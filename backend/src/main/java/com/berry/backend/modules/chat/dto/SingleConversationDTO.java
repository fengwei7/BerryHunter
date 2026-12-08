package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class SingleConversationDTO {

    @NotBlank(message = "目标用户不能为空")
    private String targetUserCode;
}