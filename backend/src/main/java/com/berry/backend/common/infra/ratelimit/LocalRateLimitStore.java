package com.berry.backend.common.infra.ratelimit;

import org.springframework.stereotype.Component;

import java.util.LinkedList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本地内存限流存储：基于滑动窗口计数器（LinkedList 存储时间戳）。
 * <p>
 * 适用场景：单体应用、低并发、无需集群共享限流状态。
 * 集群场景请替换为 Redis 实现。
 */
@Component
public class LocalRateLimitStore implements RateLimitStore {

    /** key -> 该维度下的请求时间戳队列 */
    private final Map<String, LinkedList<Long>> windows = new ConcurrentHashMap<>();

    @Override
    public boolean tryAcquire(String key, int maxRequests, int windowSeconds) {
        long now = System.currentTimeMillis();
        long windowStart = now - windowSeconds * 1000L;

        LinkedList<Long> timestamps = windows.computeIfAbsent(key, k -> new LinkedList<>());
        synchronized (timestamps) {
            // 清理窗口外的时间戳
            while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
