package com.berry.backend.common.infra.ratelimit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 本地限流存储单测：滑动窗口计数器核心逻辑。
 */
class LocalRateLimitStoreTest {

    private final LocalRateLimitStore store = new LocalRateLimitStore();

    @Test
    void tryAcquire_withinLimit_allAllowed() {
        String key = "ip:192.168.1.1";
        for (int i = 0; i < 5; i++) {
            assertTrue(store.tryAcquire(key, 5, 60), "第 " + (i + 1) + " 次应通过");
        }
    }

    @Test
    void tryAcquire_exceedLimit_blocked() {
        String key = "ip:192.168.1.1";
        for (int i = 0; i < 3; i++) {
            store.tryAcquire(key, 3, 60);
        }
        assertFalse(store.tryAcquire(key, 3, 60), "超过限流阈值应被拒绝");
    }

    @Test
    void tryAcquire_differentKeys_independent() {
        assertTrue(store.tryAcquire("user:1", 1, 60));
        assertTrue(store.tryAcquire("user:2", 1, 60), "不同 key 互不影响");
    }

    @Test
    void tryAcquire_windowSlides_oldRequestsExpired() throws InterruptedException {
        String key = "ip:192.168.1.1";
        store.tryAcquire(key, 1, 1); // 1 秒内只允许 1 次
        assertFalse(store.tryAcquire(key, 1, 1), "窗口期内再次请求应被拒绝");

        Thread.sleep(1100); // 等待窗口过期
        assertTrue(store.tryAcquire(key, 1, 1), "窗口滑动后应允许新请求");
    }
}
