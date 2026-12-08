package com.fullstack.backend.modules.system.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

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

    private Long parentId;

    private Integer sort;

    private Integer status;

    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
}
