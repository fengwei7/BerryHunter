package com.fullstack.backend.modules.system.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 给用户分配角色
 */
@Data
public class AssignRoleDTO {

    @NotEmpty(message = "角色编码列表不能为空")
    private List<String> roleCodes;
}
