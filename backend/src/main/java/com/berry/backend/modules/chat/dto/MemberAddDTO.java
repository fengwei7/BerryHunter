package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import java.util.List;

@Data
public class MemberAddDTO {

    @NotEmpty(message = "成员列表不能为空")
    private List<String> userCodes;
}