package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class GroupCreateDTO {

    @NotBlank(message = "群名称不能为空")
    @Size(max = 50, message = "群名称不能超过50字符")
    private String name;

    /** 初始成员 userCode（不含创建者），可为空 */
    private List<String> memberCodes;
}