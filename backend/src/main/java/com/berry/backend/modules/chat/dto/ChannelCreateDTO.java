package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class ChannelCreateDTO {

    @NotBlank(message = "频道名称不能为空")
    @Size(max = 50, message = "频道名称不能超过50字符")
    private String name;

    @Size(max = 200, message = "频道简介不能超过200字符")
    private String description;
}