package com.berry.backend.modules.game.simulation.event;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 房间内同步事件总线：System 之间通过类型化事件解耦。
 */
public final class SimEventBus {

    private final Map<Class<?>, List<Consumer<?>>> listeners = new LinkedHashMap<>();

    public <T> void subscribe(Class<T> eventType, Consumer<T> listener) {
        listeners.computeIfAbsent(eventType, k -> new ArrayList<>()).add(listener);
    }

    @SuppressWarnings("unchecked")
    public <T> void publish(T event) {
        if (event == null) {
            return;
        }
        List<Consumer<?>> handlers = listeners.get(event.getClass());
        if (handlers == null) {
            return;
        }
        for (Consumer<?> handler : handlers) {
            ((Consumer<T>) handler).accept(event);
        }
    }
}
