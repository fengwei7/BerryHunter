package com.berry.backend.common.infra.debounce;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本地内存防抖存储：基于 ConcurrentHashMap + 时间戳标记。
 * <p>
 * 适用场景：单体应用、低并发、无需集群共享防抖状态。
 * 集群场景请替换为 Redis 实现（利用 SETNX + EXPIRE 原子操作）。
 */
@Component
public class LocalDebounceStore implements DebounceStore {

    /** key -> 上次通过的时间戳 */
    private final Map<String, Long> marks = new ConcurrentHashMap<>();

    @Override
    public boolean tryMark(String key, long intervalMillis) {
        long now = System.currentTimeMillis();
        Long last = marks.get(key);
        if (last != null && now - last < intervalMillis) {
            return false;
        }
        marks.put(key, now);
        return true;
    }
}
