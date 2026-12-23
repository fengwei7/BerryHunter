package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.world.System;

/**
 * 无尽模式流式区块系统：玩家接近当前地图右边界时追加下一区块并下发 raid.chunk。
 */
public final class EndlessStreamingSystem implements System {

    public static final int ORDER = 85;

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        ctx.maybeExtendEndlessMap();
    }
}
