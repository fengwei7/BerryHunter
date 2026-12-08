package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.Size;

@Data
public class ConversationUpdateDTO {

    @Size(max = 50, message = "名称不能超过50字符")
    private String name;

    @Size(max = 200, message = "简介不能超过200字符")
    private String description;
}