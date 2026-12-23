package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ChunkPlacement;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidStartPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RoomPlayerInfo;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RoomStatePayload;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.TileMap;

import java.util.ArrayList;
import java.util.List;

/**
 * 战局流程系统：入房初始化、准备状态、撤离/离开、超时结束。
 */
public final class RaidFlowSystem implements System {

    public static final int ORDER = 10;

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void handleCommand(RoomContext ctx, GameCommand command) {
        if (command instanceof GameCommand.JoinRoom join) {
            handleJoin(ctx, join);
        } else if (command instanceof GameCommand.ReadyRoom ready) {
            PlayerSlot slot = ctx.findPlayer(ready.userCode());
            if (slot != null) {
                slot.setReady(ready.ready());
                ctx.broadcast(GameMessageType.ROOM_STATE, buildRoomState(ctx));
            }
        } else if (command instanceof GameCommand.Extract) {
            if (ctx.state() == RoomState.RUNNING) {
                ctx.endRaid(RaidStatus.EXTRACTED);
            }
        } else if (command instanceof GameCommand.LeaveRoom) {
            if (ctx.state() == RoomState.RUNNING) {
                ctx.endRaid(RaidStatus.ABORTED);
            }
        }
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() == RoomState.RUNNING && tick >= ctx.durationTicks()) {
            ctx.endRaid(RaidStatus.MISSING);
        }
    }

    private void handleJoin(RoomContext ctx, GameCommand.JoinRoom join) {
        if (ctx.state() != RoomState.WAITING) {
            return;
        }
        if (!ctx.registerPlayer(join.userCode())) {
            return;
        }
        ctx.markRunning();
        ctx.broadcast(GameMessageType.ROOM_STATE, buildRoomState(ctx));
        ctx.broadcast(GameMessageType.RAID_START, buildRaidStart(ctx));
    }

    private RoomStatePayload buildRoomState(RoomContext ctx) {
        List<RoomPlayerInfo> playerInfos = new ArrayList<>();
        for (PlayerSlot slot : ctx.players()) {
            playerInfos.add(new RoomPlayerInfo(slot.getUserCode(), slot.getEntityCode(), slot.isReady()));
        }
        return new RoomStatePayload(ctx.roomCode(), ctx.state().wire(), playerInfos);
    }

    private RaidStartPayload buildRaidStart(RoomContext ctx) {
        TileMap map = ctx.tileMap();
        List<ChunkPlacement> chunks = List.of(new ChunkPlacement(TileMap.TEST_ARENA_CHUNK_CODE, 0, 0));
        List<ExtractPointInfo> extracts = List.of(new ExtractPointInfo(
                GameDefaults.DEFAULT_EXTRACT_POINT_CODE,
                map.extractPointX(),
                map.extractPointY(),
                "fixed"));
        return new RaidStartPayload(
                GameDefaults.PROTOCOL_VERSION,
                ctx.roomCode(),
                ctx.raidCode(),
                ctx.mapTemplateCode(),
                ctx.mapMode().wire(),
                ctx.mapSeed(),
                map.layoutHash(),
                chunks,
                extracts,
                ctx.config().version(),
                ctx.currentTick(),
                ctx.settings().tickRate(),
                ctx.settings().snapshotEveryTicks(),
                ctx.durationSeconds(),
                java.lang.System.currentTimeMillis());
    }
}
