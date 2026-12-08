package com.fullstack.backend.modules.system.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class RoleDTO {

    @NotBlank(message = "角色编码不能为空")
    @Size(max = 64, message = "角色编码长度不能超过64")
    private String code;

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 64, message = "角色名称长度不能超过64")
    private String name;

    private Integer sort;

    private Integer status;

    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;

    /** 权限编码列表，创建/更新角色时绑定权限 */
    private List<String> permissionCodes;
}
