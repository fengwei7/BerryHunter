package com.fullstack.backend.modules.system.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class RoleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String code;
    private String name;
    private Integer sort;
    private Integer status;
    private String remark;

    /** 该角色拥有的权限编码列表 */
    private List<String> permissions;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
