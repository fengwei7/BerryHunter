package com.fullstack.backend.common.cache;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户认证信息内存缓存（单体应用适用）
 * <p>
 * key: userId<br>
 * value: 角色编码列表 / 权限编码列表
 */
@Component
public class UserAuthCache {

    private final Map<Long, List<String>> roleCache = new ConcurrentHashMap<>();
    private final Map<Long, List<String>> permissionCache = new ConcurrentHashMap<>();

    public void putRoles(Long userId, List<String> roleCodes) {
        roleCache.put(userId, roleCodes);
    }

    public List<String> getRoles(Long userId) {
        return roleCache.getOrDefault(userId, Collections.emptyList());
    }

    public void putPermissions(Long userId, List<String> permissionCodes) {
        permissionCache.put(userId, permissionCodes);
    }

    public List<String> getPermissions(Long userId) {
        return permissionCache.getOrDefault(userId, Collections.emptyList());
    }

    public void evict(Long userId) {
        roleCache.remove(userId);
        permissionCache.remove(userId);
    }

    public void clear() {
        roleCache.clear();
        permissionCache.clear();
    }
}
