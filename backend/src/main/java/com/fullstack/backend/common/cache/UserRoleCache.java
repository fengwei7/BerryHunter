package com.fullstack.backend.common.cache;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户角色内存缓存（单体应用适用）
 * <p>
 * key: userId<br>
 * value: 角色编码列表
 */
@Component
public class UserRoleCache {

    private final Map<Long, List<String>> cache = new ConcurrentHashMap<>();

    public void put(Long userId, List<String> roleCodes) {
        cache.put(userId, roleCodes);
    }

    public List<String> get(Long userId) {
        return cache.getOrDefault(userId, Collections.emptyList());
    }

    public void evict(Long userId) {
        cache.remove(userId);
    }

    public void clear() {
        cache.clear();
    }
}
