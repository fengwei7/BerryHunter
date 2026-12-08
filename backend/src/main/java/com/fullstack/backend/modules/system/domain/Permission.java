package com.fullstack.backend.modules.system.domain;

import com.fullstack.backend.common.constants.CommonConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Objects;

/**
 * 权限 —— 值对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Permission {

    private Long id;
    private String code;
    private String name;
    private String type;
    private Long parentId;
    private Integer sort;
    private Integer status;
    private String remark;

    public boolean isEnabled() {
        return CommonConstants.STATUS_ENABLED.equals(status);
    }

    public boolean isDisabled() {
        return CommonConstants.STATUS_DISABLED.equals(status);
    }
}
