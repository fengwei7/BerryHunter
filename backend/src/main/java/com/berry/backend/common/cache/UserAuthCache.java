package com.berry.backend.common.cache;

import org.springframework.stereotype.Component;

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

    /**
     * @return 缓存命中返回列表（可能为空），未命中返回 null
     */
    public List<String> getRoles(Long userId) {
        return roleCache.get(userId);
    }

    public void putPermissions(Long userId, List<String> permissionCodes) {
        permissionCache.put(userId, permissionCodes);
    }

    /**
     * @return 缓存命中返回列表（可能为空），未命中返回 null
     */
    public List<String> getPermissions(Long userId) {
        return permissionCache.get(userId);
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
