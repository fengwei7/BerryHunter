package com.fullstack.backend.modules.system.domain.assembler;

import com.fullstack.backend.modules.system.domain.Permission;
import com.fullstack.backend.modules.system.domain.Role;
import com.fullstack.backend.modules.system.domain.User;
import com.fullstack.backend.modules.system.entity.SysPermission;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.entity.SysRolePermission;
import com.fullstack.backend.modules.system.entity.SysUser;
import com.fullstack.backend.modules.system.entity.SysUserRole;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 用户领域模型组装器
 * <p>
 * 负责将 DO（Entity）组装为充血聚合根 User
 */
public class UserDomainAssembler {

    private UserDomainAssembler() {
    }

    /**
     * 将用户 DO 组装为领域聚合根（不带角色权限）
     */
    public static User toUser(SysUser userDO) {
        if (userDO == null) {
            return null;
        }
        return User.builder()
                .id(userDO.getId())
                .code(userDO.getCode())
                .username(userDO.getUsername())
                .password(userDO.getPassword())
                .nickname(userDO.getNickname())
                .email(userDO.getEmail())
                .phone(userDO.getPhone())
                .avatar(userDO.getAvatar())
                .gender(userDO.getGender())
                .remark(userDO.getRemark())
                .status(userDO.getStatus())
                .deleted(userDO.getDeleted())
                .roles(new HashSet<>())
                .build();
    }

    /**
     * 将角色 DO 组装为领域角色
     */
    public static Role toRole(SysRole roleDO) {
        if (roleDO == null) {
            return null;
        }
        return Role.builder()
                .id(roleDO.getId())
                .code(roleDO.getCode())
                .name(roleDO.getName())
                .sort(roleDO.getSort())
                .status(roleDO.getStatus())
                .remark(roleDO.getRemark())
                .permissions(new HashSet<>())
                .build();
    }

    /**
     * 将权限 DO 组装为领域权限
     */
    public static Permission toPermission(SysPermission permissionDO) {
        if (permissionDO == null) {
            return null;
        }
        return Permission.builder()
                .id(permissionDO.getId())
                .code(permissionDO.getCode())
                .name(permissionDO.getName())
                .type(permissionDO.getType())
                .parentId(permissionDO.getParentId())
                .sort(permissionDO.getSort())
                .status(permissionDO.getStatus())
                .remark(permissionDO.getRemark())
                .build();
    }

    /**
     * 组装完整的用户聚合根（包含角色和权限）
     */
    public static User assembleUserAggregate(
            SysUser userDO,
            List<SysRole> roleDOs,
            List<SysPermission> permissionDOs,
            List<SysUserRole> userRoleRelations,
            List<SysRolePermission> rolePermissionRelations) {

        User user = toUser(userDO);
        if (user == null) {
            return null;
        }

        // 权限映射
        Map<Long, Permission> permissionMap = permissionDOs.stream()
                .map(UserDomainAssembler::toPermission)
                .collect(Collectors.toMap(Permission::getId, p -> p));

        // 角色映射
        Map<Long, Role> roleMap = roleDOs.stream()
                .map(UserDomainAssembler::toRole)
                .collect(Collectors.toMap(Role::getId, r -> r));

        // 为角色绑定权限
        for (SysRolePermission rp : rolePermissionRelations) {
            Role role = roleMap.get(rp.getRoleId());
            Permission permission = permissionMap.get(rp.getPermissionId());
            if (role != null && permission != null) {
                role.grantPermission(permission.getCode());
            }
        }

        // 为用户绑定角色
        for (SysUserRole ur : userRoleRelations) {
            Role role = roleMap.get(ur.getRoleId());
            if (role != null) {
                user.assignRole(role);
            }
        }

        return user;
    }

    /**
     * 将领域用户转回 DO（用于持久化）
     */
    public static SysUser toUserDO(User user) {
        if (user == null) {
            return null;
        }
        SysUser userDO = new SysUser();
        userDO.setId(user.getId());
        userDO.setCode(user.getCode());
        userDO.setUsername(user.getUsername());
        userDO.setPassword(user.getPassword());
        userDO.setNickname(user.getNickname());
        userDO.setEmail(user.getEmail());
        userDO.setPhone(user.getPhone());
        userDO.setAvatar(user.getAvatar());
        userDO.setGender(user.getGender());
        userDO.setRemark(user.getRemark());
        userDO.setStatus(user.getStatus());
        userDO.setDeleted(user.getDeleted());
        return userDO;
    }
}
