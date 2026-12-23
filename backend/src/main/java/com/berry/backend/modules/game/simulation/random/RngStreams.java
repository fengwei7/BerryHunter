package com.berry.backend.modules.game.simulation.random;

import java.nio.charset.StandardCharsets;

/**
 * 确定性随机流派生器：不同用途使用独立流，避免新增随机调用打乱其他结果。
 */
public final class RngStreams {

    private final long rootSeed;

    public RngStreams(long rootSeed) {
        this.rootSeed = rootSeed;
    }

    public static long seedFromString(String seed) {
        if (seed == null) {
            return 0L;
        }
        return fnv1a64(seed.getBytes(StandardCharsets.UTF_8));
    }

    public RngStream stream(String label) {
        long labelHash = fnv1a64(label == null ? new byte[0] : label.getBytes(StandardCharsets.UTF_8));
        return new RngStream(mix64(rootSeed ^ labelHash));
    }

    private static long fnv1a64(byte[] bytes) {
        long hash = 0xcbf29ce484222325L;
        for (byte b : bytes) {
            hash ^= (b & 0xffL);
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }
}
