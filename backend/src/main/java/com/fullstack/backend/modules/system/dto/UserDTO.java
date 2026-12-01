package com.fullstack.backend.modules.system.dto;

import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class UserDTO {

    @Size(max = 64, message = "昵称长度不能超过64位")
    private String nickname;

    @Email(message = "邮箱格式不正确")
    private String email;

    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    private String avatar;

    private Integer gender;

    @Size(max = 500, message = "备注长度不能超过500位")
    private String remark;

    private Integer status;
}
