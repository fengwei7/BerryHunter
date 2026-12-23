package com.berry.backend.modules.game.simulation.engine;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 固定 worker 分片调度器：每个 worker 是单线程调度循环，房间按 roomCode 哈希固定到同一 worker，
 * 保证同一房间 tick 永不并发。
 */
public final class WorkerShardRoomScheduler implements RoomScheduler {

    private final ScheduledExecutorService[] workers;
    private final Map<String, ScheduledFuture<?>> futures = new ConcurrentHashMap<>();
    private volatile boolean shutdown;

    public WorkerShardRoomScheduler(int workerCount) {
        int count = Math.max(1, workerCount);
        this.workers = new ScheduledExecutorService[count];
        AtomicInteger threadIndex = new AtomicInteger(1);
        for (int i = 0; i < count; i++) {
            int workerNo = i + 1;
            ThreadFactory factory = runnable -> {
                Thread thread = new Thread(runnable,
                        "berry-sim-worker-" + workerNo + "-" + threadIndex.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            };
            workers[i] = Executors.newSingleThreadScheduledExecutor(factory);
        }
    }

    @Override
    public void schedule(String roomCode, Runnable task, long initialDelayNanos, long periodNanos) {
        if (shutdown) {
            throw new IllegalStateException("RoomScheduler is shut down");
        }
        cancel(roomCode);
        int workerIndex = Math.floorMod(roomCode.hashCode(), workers.length);
        ScheduledFuture<?> future = workers[workerIndex].scheduleAtFixedRate(
                task, initialDelayNanos, periodNanos, TimeUnit.NANOSECONDS);
        futures.put(roomCode, future);
    }

    @Override
    public void cancel(String roomCode) {
        ScheduledFuture<?> existing = futures.remove(roomCode);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    @Override
    public void shutdown() {
        if (shutdown) {
            return;
        }
        shutdown = true;
        futures.values().forEach(f -> f.cancel(false));
        futures.clear();
        for (ScheduledExecutorService worker : workers) {
            worker.shutdownNow();
        }
    }
}
