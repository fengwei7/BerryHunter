package com.berry.backend.modules.game.simulation.engine;

/**
 * 模拟运行参数（固定步长、快照频率、命令队列容量）。
 */
public record SimulationSettings(int tickRate, int snapshotEveryTicks, int commandQueueCapacity) {

    public static final int DEFAULT_TICK_RATE = 60;
    public static final int DEFAULT_SNAPSHOT_EVERY_TICKS = 3;
    public static final int DEFAULT_COMMAND_QUEUE_CAPACITY = 512;

    public SimulationSettings {
        if (tickRate <= 0) {
            throw new IllegalArgumentException("tickRate must be positive");
        }
        if (snapshotEveryTicks <= 0) {
            throw new IllegalArgumentException("snapshotEveryTicks must be positive");
        }
        if (commandQueueCapacity <= 0) {
            throw new IllegalArgumentException("commandQueueCapacity must be positive");
        }
    }

    public static SimulationSettings defaults() {
        return new SimulationSettings(DEFAULT_TICK_RATE, DEFAULT_SNAPSHOT_EVERY_TICKS, DEFAULT_COMMAND_QUEUE_CAPACITY);
    }

    public double dtSeconds() {
        return 1.0 / tickRate;
    }

    public long tickPeriodNanos() {
        return 1_000_000_000L / tickRate;
    }

    public long durationTicks(int durationSeconds) {
        return (long) Math.max(0, durationSeconds) * tickRate;
    }
}
