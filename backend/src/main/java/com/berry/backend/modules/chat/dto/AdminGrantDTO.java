package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class AdminGrantDTO {

    @NotBlank(message = "用户不能为空")
    private String userCode;

    /** true 设为管理员 / false 撤销管理员 */
    @NotNull(message = "grant 不能为空")
    private Boolean grant;
}