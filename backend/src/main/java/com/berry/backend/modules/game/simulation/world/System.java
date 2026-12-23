package com.berry.backend.modules.game.simulation.world;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.engine.RoomContext;

/**
 * 模拟系统：命令处理与固定步长 tick。
 */
public interface System {

    /** 执行顺序，数值越小越先执行 */
    int order();

    default void onAttach(RoomContext ctx) {
    }

    void tick(RoomContext ctx, long tick, double dtSeconds);

    default void handleCommand(RoomContext ctx, GameCommand command) {
    }
}
