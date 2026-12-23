package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.simulation.command.GameCommand;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 房间命令队列：网络线程入队，tick 线程消费；有界队列丢弃计数供监控。
 */
public final class CommandQueue {

    private final ArrayBlockingQueue<GameCommand> queue;
    private final AtomicLong dropped = new AtomicLong();

    public CommandQueue(int capacity) {
        this.queue = new ArrayBlockingQueue<>(capacity);
    }

    public boolean offer(GameCommand command) {
        boolean accepted = queue.offer(command);
        if (!accepted) {
            dropped.incrementAndGet();
        }
        return accepted;
    }

    public GameCommand poll() {
        return queue.poll();
    }

    public long droppedCount() {
        return dropped.get();
    }

    public int size() {
        return queue.size();
    }
}
