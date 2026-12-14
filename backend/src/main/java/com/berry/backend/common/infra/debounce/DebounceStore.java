package com.berry.backend.common.infra.debounce;

/**
 * 防抖存储接口：默认本地内存实现，可扩展为 Redis 等分布式存储。
 */
public interface DebounceStore {

    /**
     * 尝试标记 key 为已处理。
     *
     * @param key            防抖维度标识
     * @param intervalMillis 防抖间隔（毫秒）
     * @return true 表示首次请求，允许通过；false 表示在防抖窗口内，应拒绝
     */
    boolean tryMark(String key, long intervalMillis);
}
