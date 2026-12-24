package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.ai.AiConfig;
import com.berry.backend.modules.game.simulation.ai.AiEntityFactory;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.ContainerComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ChunkPlacement;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.MapGeometryPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidStartPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RoomPlayerInfo;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RoomStatePayload;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import com.berry.backend.modules.game.simulation.map.GeneratedMap;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.TileMap;

import java.util.ArrayList;
import java.util.List;

/**
 * 战局流程系统：入房初始化、准备状态、撤离/离开、超时结束。
 */
public final class RaidFlowSystem implements System {

    public static final int ORDER = 10;

    private final AiConfig aiConfig;
    private final CombatConfig combatConfig;

    public RaidFlowSystem(AiConfig aiConfig, CombatConfig combatConfig) {
        this.aiConfig = aiConfig;
        this.combatConfig = combatConfig;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void handleCommand(RoomContext ctx, GameCommand command) {
        if (command instanceof GameCommand.JoinRoom join) {
            handleJoin(ctx, join);
        } else if (command instanceof GameCommand.JoinLobby joinLobby) {
            handleJoinLobby(ctx, joinLobby);
        } else if (command instanceof GameCommand.StartRaid startRaid) {
            if (ctx.state() == RoomState.WAITING && isHost(ctx, startRaid.userCode())) {
                startRaid(ctx);
            }
        } else if (command instanceof GameCommand.Reconnect reconnect) {
            handleReconnect(ctx, reconnect);
        } else if (command instanceof GameCommand.ReadyRoom ready) {
            PlayerSlot slot = ctx.findPlayer(ready.userCode());
            if (slot != null) {
                slot.setReady(ready.ready());
                ctx.broadcast(GameMessageType.ROOM_STATE, buildRoomState(ctx));
                if (ctx.state() == RoomState.WAITING && allReady(ctx)) {
                    startRaid(ctx);
                }
            }
        } else if (command instanceof GameCommand.Extract) {
            if (ctx.state() == RoomState.RUNNING) {
                ctx.endRaid(RaidStatus.EXTRACTED);
            }
        } else if (command instanceof GameCommand.LeaveRoom leaveRoom) {
            // 最后一名玩家离开时先结算再移除实体，保证中止结算仍能拿到背包/武器耐久
            if (ctx.state() == RoomState.RUNNING && ctx.players().size() <= 1
                    && ctx.findPlayer(leaveRoom.userCode()) != null) {
                ctx.endRaid(RaidStatus.ABORTED);
                ctx.removePlayer(leaveRoom.userCode());
            } else if (ctx.removePlayer(leaveRoom.userCode())) {
                if (ctx.players().isEmpty()) {
                    ctx.endRaid(RaidStatus.ABORTED);
                } else {
                    ctx.broadcast(GameMessageType.ROOM_STATE, buildRoomState(ctx));
                }
            }
        }
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        if (tick >= ctx.durationTicks()) {
            ctx.endRaid(RaidStatus.MISSING);
            return;
        }
        // 多人模式：单人阵亡先单独结算并留尸，等队友全部死亡才结束房间
        List<PlayerSlot> newlyDead = new ArrayList<>();
        int aliveCount = 0;
        for (PlayerSlot slot : ctx.players()) {
            SimEntity player = ctx.world().getById(slot.getEntityId());
            HealthComponent health = player == null ? null : player.get(HealthComponent.class);
            if (health == null) {
                continue;
            }
            if (health.getCurrent() <= 0) {
                if (!slot.isDead()) {
                    newlyDead.add(slot);
                }
            } else {
                aliveCount++;
            }
        }
        if (!newlyDead.isEmpty()) {
            for (PlayerSlot slot : newlyDead) {
                slot.setDead(true);
                if (aliveCount > 0) {
                    ctx.settlePlayer(slot.getUserCode(), RaidStatus.DIED);
                }
            }
            if (aliveCount == 0) {
                ctx.endRaid(RaidStatus.DIED);
            }
        }
    }

    private void handleReconnect(RoomContext ctx, GameCommand.Reconnect reconnect) {
        if (ctx.state().isTerminal()) {
            return;
        }
        PlayerSlot slot = ctx.findPlayer(reconnect.userCode());
        if (slot == null) {
            return;
        }
        slot.setConnected(true);
        // 新连接使用新的输入 seq 序列，重置基准并清空旧连接残留的移动/射击按键
        slot.setLastProcessedSeq(0);
        SimEntity playerEntity = ctx.world().getById(slot.getEntityId());
        if (playerEntity != null) {
            InputComponent input = playerEntity.get(InputComponent.class);
            if (input != null) {
                input.setKeys(0);
                input.setMouseButtons(0);
            }
        }
        ctx.sendTo(slot.getUserCode(), GameMessageType.ROOM_STATE, buildRoomState(ctx));
        if (ctx.state() == RoomState.RUNNING) {
            ctx.sendTo(slot.getUserCode(), GameMessageType.RAID_START, buildRaidStart(ctx));
        }
    }

    private void handleJoin(RoomContext ctx, GameCommand.JoinRoom join) {
        if (ctx.state() != RoomState.WAITING || !ctx.registerPlayer(join.userCode(), join.loadout())) {
            return;
        }
        startRaid(ctx);
    }

    private void handleJoinLobby(RoomContext ctx, GameCommand.JoinLobby joinLobby) {
        if (ctx.state() != RoomState.WAITING || !ctx.registerPlayer(joinLobby.userCode(), joinLobby.loadout())) {
            return;
        }
        ctx.broadcast(GameMessageType.ROOM_STATE, buildRoomState(ctx));
    }

    private void startRaid(RoomContext ctx) {
        if (ctx.state() != RoomState.WAITING) {
            return;
        }
        spawnContainers(ctx);
        spawnAi(ctx);
        ctx.markRunning();
        ctx.broadcast(GameMessageType.ROOM_STATE, buildRoomState(ctx));
        ctx.broadcast(GameMessageType.RAID_START, buildRaidStart(ctx));
    }

    private boolean isHost(RoomContext ctx, String userCode) {
        for (PlayerSlot slot : ctx.players()) {
            return slot.getUserCode().equals(userCode);
        }
        return false;
    }

    private boolean allReady(RoomContext ctx) {
        boolean hasAny = false;
        for (PlayerSlot slot : ctx.players()) {
            hasAny = true;
            if (!slot.isReady()) {
                return false;
            }
        }
        return hasAny;
    }

    private void spawnContainers(RoomContext ctx) {
        for (GeneratedMap.LootAnchor anchor : ctx.lootAnchors()) {
            SimEntity container = ctx.world().spawn(EntityType.CONTAINER);
            container.put(TransformComponent.class, new TransformComponent(anchor.x(), anchor.y()));
            ContainerComponent component = new ContainerComponent();
            component.setContainerCode(anchor.code());
            component.setContainerType(anchor.containerType());
            component.setLootTableId(anchor.lootTableId());
            container.put(ContainerComponent.class, component);
        }
    }

    private void spawnAi(RoomContext ctx) {
        for (GeneratedMap.AiSpawnAnchor anchor : ctx.aiSpawns()) {
            AiEntityFactory.spawn(ctx.world(), anchor.rank(), anchor.x(), anchor.y(), aiConfig, combatConfig);
        }
    }

    private RoomStatePayload buildRoomState(RoomContext ctx) {
        List<RoomPlayerInfo> playerInfos = new ArrayList<>();
        for (PlayerSlot slot : ctx.players()) {
            playerInfos.add(new RoomPlayerInfo(slot.getUserCode(), slot.getEntityCode(), slot.isReady()));
        }
        return new RoomStatePayload(ctx.roomCode(), ctx.state().wire(), ctx.maxPlayers(), playerInfos);
    }

    private RaidStartPayload buildRaidStart(RoomContext ctx) {
        TileMap tileMap = ctx.tileMap();
        MapGeometryPayload geometry = new MapGeometryPayload(
                tileMap.width(), tileMap.height(), PhysicsConstants.TILE_SIZE, tileMap.encodedRows());
        return new RaidStartPayload(
                GameDefaults.PROTOCOL_VERSION,
                ctx.roomCode(),
                ctx.raidCode(),
                ctx.mapTemplateCode(),
                ctx.mapMode().wire(),
                ctx.mapSeed(),
                ctx.layoutHash(),
                ctx.chunkPlacements(),
                ctx.extractPoints(),
                geometry,
                ctx.config().version(),
                ctx.currentTick(),
                ctx.settings().tickRate(),
                ctx.settings().snapshotEveryTicks(),
                ctx.durationSeconds(),
                ctx.raidStartEpochMillis() > 0L ? ctx.raidStartEpochMillis()
                        : java.lang.System.currentTimeMillis());
    }
}
