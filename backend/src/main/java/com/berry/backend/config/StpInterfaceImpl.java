package com.berry.backend.config;

import cn.dev33.satoken.stp.StpInterface;
import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysRolePermission;
import com.berry.backend.modules.system.entity.SysUserRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.repository.SysPermissionRepository;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import com.berry.backend.modules.system.repository.SysUserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Sa-Token 角色/权限数据源
 * 优先读内存缓存，保证角色变更、账号删除后鉴权立即生效
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    private final SysUserRoleRepository sysUserRoleRepository;
    private final SysRoleRepository sysRoleRepository;
    private final SysRolePermissionRepository sysRolePermissionRepository;
    private final SysPermissionRepository sysPermissionRepository;
    private final UserAuthCache userAuthCache;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long userId = Long.parseLong(loginId.toString());

        // 1. 先读内存缓存（null 表示未命中，空列表表示命中但无权限）
        List<String> cached = userAuthCache.getPermissions(userId);
        if (cached != null) {
            return cached;
        }

        // 2. 缓存未命中，查库
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            userAuthCache.putPermissions(userId, Collections.emptyList());
            return Collections.emptyList();
        }

        // 禁用的角色不参与鉴权，其权限也不生效
        List<Long> activeRoleIds = sysRoleRepository.findByIds(roleIds)
                .stream()
                .filter(r -> SysStatus.ENABLED == r.getStatus())
                .map(SysRole::getId)
                .collect(Collectors.toList());
        if (activeRoleIds.isEmpty()) {
            userAuthCache.putPermissions(userId, Collections.emptyList());
            return Collections.emptyList();
        }

        List<Long> permissionIds = sysRolePermissionRepository.findByRoleIds(activeRoleIds).stream()
                .map(SysRolePermission::getPermissionId)
                .distinct()
                .collect(Collectors.toList());
        if (permissionIds.isEmpty()) {
            userAuthCache.putPermissions(userId, Collections.emptyList());
            return Collections.emptyList();
        }

        // 禁用的权限不参与鉴权
        List<String> permissionCodes = sysPermissionRepository.findByIds(permissionIds)
                .stream()
                .filter(p -> SysStatus.ENABLED == p.getStatus())
                .map(SysPermission::getCode)
                .distinct()
                .collect(Collectors.toList());

        // 3. 写入缓存（即使为空列表也要写，防止重复查库）
        userAuthCache.putPermissions(userId, permissionCodes);
        return permissionCodes;
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long userId = Long.parseLong(loginId.toString());

        // 1. 先读内存缓存
        List<String> cached = userAuthCache.getRoles(userId);
        if (cached != null) {
            return cached;
        }

        // 2. 缓存未命中，查库
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            userAuthCache.putRoles(userId, Collections.emptyList());
            return Collections.emptyList();
        }

        // 禁用的角色不参与鉴权
        List<SysRole> activeRoles = sysRoleRepository.findByIds(roleIds)
                .stream()
                .filter(r -> SysStatus.ENABLED == r.getStatus())
                .collect(Collectors.toList());
        List<String> roleCodes = activeRoles.stream()
                .map(SysRole::getCode)
                .collect(Collectors.toList());

        // 3. 写入缓存
        userAuthCache.putRoles(userId, roleCodes);
        return roleCodes;
    }
}
