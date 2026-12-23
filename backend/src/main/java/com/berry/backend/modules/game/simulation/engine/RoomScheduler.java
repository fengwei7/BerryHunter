package com.berry.backend.modules.game.simulation.engine;

/**
 * 房间调度器：按 roomCode 固定周期执行房间 tick 任务。
 */
public interface RoomScheduler {

    void schedule(String roomCode, Runnable task, long initialDelayNanos, long periodNanos);

    void cancel(String roomCode);

    void shutdown();
}
