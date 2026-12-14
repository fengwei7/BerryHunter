package com.berry.backend.common.infra.debounce;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 本地防抖存储单测：时间戳标记核心逻辑。
 */
class LocalDebounceStoreTest {

    private final LocalDebounceStore store = new LocalDebounceStore();

    @Test
    void tryMark_firstTime_allowed() {
        assertTrue(store.tryMark("user:1:submit", 5000), "首次请求应通过");
    }

    @Test
    void tryMark_repeatWithinInterval_blocked() {
        String key = "user:1:submit";
        store.tryMark(key, 5000);
        assertFalse(store.tryMark(key, 5000), "防抖窗口内重复请求应被拒绝");
    }

    @Test
    void tryMark_afterInterval_allowed() throws InterruptedException {
        String key = "user:1:submit";
        store.tryMark(key, 100);
        assertFalse(store.tryMark(key, 100), "100ms 内再次请求应被拒绝");

        Thread.sleep(150);
        assertTrue(store.tryMark(key, 100), "窗口过后应允许新请求");
    }

    @Test
    void tryMark_differentKeys_independent() {
        assertTrue(store.tryMark("user:1:submit", 5000));
        assertTrue(store.tryMark("user:2:submit", 5000), "不同 key 互不影响");
    }
}
