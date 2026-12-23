package com.berry.backend.modules.game.simulation.engine;

/**
 * 固定步长模拟时钟：tick 为唯一权威时间。
 */
public final class SimClock {

    private final int tickRate;
    private long tick;

    public SimClock(int tickRate) {
        if (tickRate <= 0) {
            throw new IllegalArgumentException("tickRate must be positive");
        }
        this.tickRate = tickRate;
    }

    public long tick() {
        return tick;
    }

    public int tickRate() {
        return tickRate;
    }

    public double dtSeconds() {
        return 1.0 / tickRate;
    }

    public void advance() {
        tick++;
    }
}
