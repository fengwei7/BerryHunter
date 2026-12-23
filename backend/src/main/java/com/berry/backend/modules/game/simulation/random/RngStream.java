package com.berry.backend.modules.game.simulation.random;

/**
 * 独立命名随机数流。
 */
public final class RngStream {

    private final SplitMix64 random;

    public RngStream(long seed) {
        this.random = new SplitMix64(seed);
    }

    public long nextLong() {
        return random.nextLong();
    }

    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        return (int) Long.remainderUnsigned(nextLong(), bound);
    }

    public double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53;
    }
}
