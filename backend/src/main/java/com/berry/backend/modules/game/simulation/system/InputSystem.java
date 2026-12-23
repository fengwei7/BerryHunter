package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.protocol.InputKeys;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;

/**
 * 输入系统：seq 去重、位掩码合法性校验、跳跃边沿检测。
 */
public final class InputSystem implements System {

    public static final int ORDER = 20;

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void handleCommand(RoomContext ctx, GameCommand command) {
        if (!(command instanceof GameCommand.Input input)) {
            return;
        }
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        if (!Double.isFinite(input.mouseAngle())) {
            return;
        }
        PlayerSlot slot = ctx.findPlayer(input.userCode());
        if (slot == null) {
            return;
        }
        if (input.seq() <= slot.getLastProcessedSeq()) {
            return;
        }
        SimEntity entity = ctx.world().getById(slot.getEntityId());
        if (entity == null) {
            return;
        }
        InputComponent component = entity.get(InputComponent.class);
        if (component == null) {
            return;
        }
        int keys = input.keys() & InputKeys.ALL_MASK;
        boolean jumpEdge = (keys & InputKeys.JUMP) != 0 && (component.getKeys() & InputKeys.JUMP) == 0;
        component.setKeys(keys);
        component.setMouseAngle(input.mouseAngle());
        component.setMouseButtons(input.mouseButtons());
        component.setSeq(input.seq());
        component.setClientTick(input.clientTick());
        if (jumpEdge) {
            component.setJumpRequested(true);
        }
        slot.setLastProcessedSeq(input.seq());
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        // 输入状态是持续状态流，无额外 tick 处理
    }
}
