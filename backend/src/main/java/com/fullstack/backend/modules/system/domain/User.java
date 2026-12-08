package com.fullstack.backend.modules.system.domain;

import com.fullstack.backend.common.constants.CommonConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户 —— 人员聚合根
 * <p>
 * 聚合了用户基本信息、角色集合、权限集合。
 * 封装人员领域行为，维护业务规则一致性。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    private Long id;
    private String code;
    private String username;
    private String password;
    private String nickname;
    private String email;
    private String phone;
    private String avatar;
    private Integer gender;
    private String remark;
    private Integer status;
    private Integer deleted;

    /** 聚合内的角色集合 */
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    // ==================== 充血方法 ====================

    /** 是否可以登录 */
    public boolean canLogin() {
        return isEnabled() && !isRemoved();
    }

    /** 是否启用 */
    public boolean isEnabled() {
        return CommonConstants.STATUS_ENABLED.equals(status);
    }

    /** 是否禁用 */
    public boolean isDisabled() {
        return CommonConstants.STATUS_DISABLED.equals(status);
    }

    /** 是否已逻辑删除 */
    public boolean isRemoved() {
        return CommonConstants.DELETED_YES.equals(deleted);
    }

    /** 启用账号 */
    public void enable() {
        this.status = CommonConstants.STATUS_ENABLED;
    }

    /** 禁用账号 */
    public void disable() {
        this.status = CommonConstants.STATUS_DISABLED;
    }

    /** 逻辑删除 */
    public void remove() {
        this.deleted = CommonConstants.DELETED_YES;
    }

    /** 是否拥有指定角色 */
    public boolean hasRole(String roleCode) {
        if (roles == null || roleCode == null) {
            return false;
        }
        return roles.stream().anyMatch(r -> roleCode.equals(r.getCode()) && r.isEnabled());
    }

    /** 是否拥有指定权限（通过角色间接持有） */
    public boolean hasPermission(String permissionCode) {
        if (roles == null || permissionCode == null) {
            return false;
        }
        return roles.stream()
                .filter(Role::isEnabled)
                .anyMatch(r -> r.hasPermission(permissionCode));
    }

    /** 分配角色 */
    public void assignRole(Role role) {
        if (roles == null) {
            roles = new HashSet<>();
        }
        // 以 code 去重，新角色覆盖旧角色
        roles.removeIf(r -> Objects.equals(r.getCode(), role.getCode()));
        roles.add(role);
    }

    /** 撤销角色 */
    public void revokeRole(String roleCode) {
        if (roles == null || roleCode == null) {
            return;
        }
        roles.removeIf(r -> roleCode.equals(r.getCode()));
    }

    /** 获取所有有效的角色编码 */
    public List<String> getRoleCodes() {
        if (roles == null) {
            return Collections.emptyList();
        }
        return roles.stream()
                .filter(Role::isEnabled)
                .map(Role::getCode)
                .collect(Collectors.toList());
    }

    /** 获取所有有效的权限编码（去重） */
    public List<String> getPermissionCodes() {
        if (roles == null) {
            return Collections.emptyList();
        }
        return roles.stream()
                .filter(Role::isEnabled)
                .flatMap(r -> r.getPermissions() != null ? r.getPermissions().stream() : null)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /** 校验密码是否匹配（由外部传入加密后的密码进行对比） */
    public boolean passwordMatches(String encodedPassword) {
        return this.password != null && this.password.equals(encodedPassword);
    }

    /** 修改密码 */
    public void changePassword(String newEncodedPassword) {
        this.password = newEncodedPassword;
    }
}
