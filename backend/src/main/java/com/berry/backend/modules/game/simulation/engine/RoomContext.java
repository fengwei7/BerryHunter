package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.event.SimEventBus;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ChunkPlacement;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.map.GeneratedMap;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import com.berry.backend.modules.game.simulation.random.RngStreams;
import com.berry.backend.modules.game.simulation.world.TileMap;
import com.berry.backend.modules.game.simulation.world.World;

import java.util.Collection;
import java.util.List;

/**
 * 房间上下文：System 与引擎/世界交互的唯一入口。
 */
public interface RoomContext {

    String roomCode();

    String raidCode();

    String mapTemplateCode();

    MapGenerationMode mapMode();

    String mapSeed();

    int durationSeconds();

    ConfigSnapshot config();

    RngStreams rng();

    SimEventBus events();

    SimulationSettings settings();

    SimClock clock();

    World world();

    TileMap tileMap();

    List<ChunkPlacement> chunkPlacements();

    List<ExtractPointInfo> extractPoints();

    String layoutHash();

    List<GeneratedMap.LootAnchor> lootAnchors();

    List<GeneratedMap.AiSpawnAnchor> aiSpawns();

    String nextItemInstanceCode();

    void maybeExtendEndlessMap();

    long currentTick();

    long raidStartEpochMillis();

    long durationTicks();

    RoomState state();

    int maxPlayers();

    void markRunning();

    PlayerSlot findPlayer(String userCode);

    Collection<PlayerSlot> players();

    boolean registerPlayer(String userCode, PlayerLoadout loadout);

    default boolean registerPlayer(String userCode) {
        return registerPlayer(userCode, PlayerLoadout.defaultTest());
    }

    boolean removePlayer(String userCode);

    void broadcast(GameMessageType type, Object data);

    void sendTo(String userCode, GameMessageType type, Object data);

    void emitEvent(RaidEventType type, Object data);

    void endRaid(RaidStatus status);

    /** 单人提前结算（多人战局中某玩家阵亡但队友仍存活时使用，不结束房间） */
    void settlePlayer(String userCode, RaidStatus status);

    List<OutboundDelivery> drainOutbound();
}
