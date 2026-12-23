package com.berry.backend.modules.game.simulation.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 有序系统注册表：执行顺序固定，保证模拟确定性。
 */
public final class SystemRegistry {

    private final List<System> systems;

    public SystemRegistry(List<System> systems) {
        List<System> sorted = new ArrayList<>(systems);
        sorted.sort(Comparator.comparingInt(System::order));
        this.systems = List.copyOf(sorted);
    }

    public List<System> systems() {
        return systems;
    }
}
