package com.fullstack.backend.config;

import cn.dev33.satoken.stp.StpInterface;
import com.fullstack.backend.common.cache.UserRoleCache;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.entity.SysUserRole;
import com.fullstack.backend.modules.system.repository.SysRoleRepository;
import com.fullstack.backend.modules.system.repository.SysUserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Sa-Token 角色/权限数据源
 * 角色实时查库（优先读内存缓存），保证角色变更、账号删除后鉴权立即生效
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    private final SysUserRoleRepository sysUserRoleRepository;
    private final SysRoleRepository sysRoleRepository;
    private final UserRoleCache userRoleCache;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 暂未引入细粒度权限模型，预留扩展
        return Collections.emptyList();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long userId = Long.parseLong(loginId.toString());

        // 1. 先读内存缓存
        List<String> cached = userRoleCache.get(userId);
        if (!cached.isEmpty()) {
            return cached;
        }

        // 2. 缓存未命中，查库
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> roleCodes = sysRoleRepository.findAllById(roleIds)
                .stream()
                .map(SysRole::getCode)
                .collect(Collectors.toList());

        // 3. 写入缓存
        userRoleCache.put(userId, roleCodes);
        return roleCodes;
    }
}
