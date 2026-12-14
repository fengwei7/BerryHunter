package com.berry.backend.common.infra.ratelimit;

/**
 * 限流存储接口：默认本地内存实现，可扩展为 Redis 等分布式存储。
 */
public interface RateLimitStore {

    /**
     * 尝试获取一次访问许可。
     *
     * @param key           限流维度标识（如 IP 地址、用户 ID 等）
     * @param maxRequests   时间窗口内最大请求数
     * @param windowSeconds 时间窗口长度（秒）
     * @return true 表示允许通过；false 表示已触发限流
     */
    boolean tryAcquire(String key, int maxRequests, int windowSeconds);
}
