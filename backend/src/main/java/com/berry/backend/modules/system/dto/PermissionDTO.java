package com.berry.backend.modules.system.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Data
public class PermissionDTO {

    @NotBlank(message = "权限编码不能为空")
    @Size(max = 64, message = "权限编码长度不能超过64")
    private String code;

    @NotBlank(message = "权限名称不能为空")
    @Size(max = 64, message = "权限名称长度不能超过64")
    private String name;

    @NotBlank(message = "权限类型不能为空")
    @Size(max = 16, message = "权限类型长度不能超过16")
    private String type;

    /** 父权限编码（对外以 code 关联，不暴露内部 id）；空串表示置空父级 */
    private String parentCode;

    private Integer sort;

    private Integer status;

    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
}
