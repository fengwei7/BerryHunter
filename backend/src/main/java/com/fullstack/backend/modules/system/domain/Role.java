package com.fullstack.backend.modules.system.domain;

import com.fullstack.backend.common.constants.CommonConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 角色 —— 值对象
 * <p>
 * 一个角色可携带一组权限
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Role {

    private Long id;
    private String code;
    private String name;
    private Integer sort;
    private Integer status;
    private String remark;

    /** 角色持有的权限编码集合 */
    @Builder.Default
    private Set<String> permissions = new HashSet<>();

    public boolean isEnabled() {
        return CommonConstants.STATUS_ENABLED.equals(status);
    }

    public boolean isDisabled() {
        return CommonConstants.STATUS_DISABLED.equals(status);
    }

    public boolean isBuiltIn() {
        return "admin".equals(code) || "user".equals(code);
    }

    /** 是否持有指定权限 */
    public boolean hasPermission(String permissionCode) {
        return permissions != null && permissions.contains(permissionCode);
    }

    /** 授予权限 */
    public void grantPermission(String permissionCode) {
        if (permissions == null) {
            permissions = new HashSet<>();
        }
        permissions.add(permissionCode);
    }

    /** 回收权限 */
    public void revokePermission(String permissionCode) {
        if (permissions != null) {
            permissions.remove(permissionCode);
        }
    }
}
