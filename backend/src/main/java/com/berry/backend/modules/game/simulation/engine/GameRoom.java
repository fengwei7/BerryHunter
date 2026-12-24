package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.ai.AiConfig;
import com.berry.backend.modules.game.simulation.ai.AiEntityFactory;
import com.berry.backend.modules.game.simulation.ai.AiSystem;
import com.berry.backend.modules.game.simulation.combat.ArmorConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.combat.WeaponConfig;
import com.berry.backend.modules.game.simulation.combat.WeaponHolderFactory;
import com.berry.backend.modules.game.simulation.component.ArmorComponent;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStatsComponent;
import com.berry.backend.modules.game.simulation.component.PlayerComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.component.WeaponState;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.dogtag.DogTagConfig;
import com.berry.backend.modules.game.simulation.dogtag.DogTagSystem;
import com.berry.backend.modules.game.simulation.event.SimEventBus;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ChunkPlacement;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExtractPointInfo;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidChunkPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEndPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEventEntry;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEventPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidResultSummary;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.OutboundFrame;
import com.berry.backend.modules.game.simulation.protocol.PlayerState;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import com.berry.backend.modules.game.simulation.protocol.RoomEndedEvent;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.map.GeneratedMap;
import com.berry.backend.modules.game.simulation.map.MapGenerationConfig;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.AiSpawnAnchor;
import com.berry.backend.modules.game.simulation.map.GeneratedMap.LootAnchor;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import com.berry.backend.modules.game.simulation.random.RngStreams;
import com.berry.backend.modules.game.simulation.replay.SimulationStateHasher;
import com.berry.backend.modules.game.simulation.system.CorpseLootSystem;
import com.berry.backend.modules.game.simulation.system.EndlessStreamingSystem;
import com.berry.backend.modules.game.simulation.system.ExplosionSystem;
import com.berry.backend.modules.game.simulation.system.InputSystem;
import com.berry.backend.modules.game.simulation.system.LootInteractionSystem;
import com.berry.backend.modules.game.simulation.system.MovementPhysicsSystem;
import com.berry.backend.modules.game.simulation.system.ProjectileSystem;
import com.berry.backend.modules.game.simulation.system.WeaponSystem;
import com.berry.backend.modules.game.simulation.system.RaidFlowSystem;
import com.berry.backend.modules.game.simulation.system.SnapshotSystem;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.SystemRegistry;
import com.berry.backend.modules.game.simulation.world.TileMap;
import com.berry.backend.modules.game.simulation.world.World;
import com.berry.backend.modules.game.simulation.stat.StatSnapshot;
import com.berry.backend.modules.game.simulation.stat.PlayerStatCalculator;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 游戏房间：模拟层核心，单线程串行执行命令与系统 tick。
 */
@Slf4j
public final class GameRoom implements RoomContext {

    private final String roomCode;
    private final String raidCode;
    private final String mapTemplateCode;
    private final MapGenerationMode mapMode;
    private final String mapSeed;
    private final int durationSeconds;
    private final int maxPlayers;
    private final ConfigSnapshot config;
    private final CombatConfig combatConfig;
    private final LootConfig lootConfig;
    private final AffixConfig affixConfig;
    private final AiConfig aiConfig;
    private final SimulationSettings settings;
    private final SimClock clock;
    private final RngStreams rng;
    private final SimEventBus events = new SimEventBus();
    private final World world = new World();
    private final TileMap tileMap;
    private final List<ChunkPlacement> chunkPlacements;
    private final List<ExtractPointInfo> extractPoints;
    private final String layoutHash;
    private final List<LootAnchor> lootAnchors;
    private final List<AiSpawnAnchor> aiSpawns;
    private final MapGenerator mapGenerator;
    private final SystemRegistry systemRegistry;
    private final CommandQueue commandQueue;
    private final Queue<OutboundDelivery> outbound = new ConcurrentLinkedQueue<>();
    private final Map<String, PlayerSlot> players = new LinkedHashMap<>();
    private final List<RaidEventEntry> pendingEvents = new ArrayList<>();
    private final List<RoomEndedEvent> pendingEndedEvents = new ArrayList<>();
    private final List<String> releasedUsers = new ArrayList<>();
    private final long durationTicks;
    private long nextEventCode = 1L;
    private long nextItemSequence = 1L;
    private int nextEndlessChunkIndex;
    private RoomState state = RoomState.WAITING;
    private long raidStartEpochMillis;
    private RoomEndedEvent lastRoomEndedEvent;

    public static List<System> defaultSystems(ConfigSnapshot config) {
        ConfigSnapshot actual = normalizeConfig(config);
        CombatConfig combatConfig = actual.combatConfig();
        LootConfig lootConfig = actual.lootConfig();
        AffixConfig affixConfig = actual.affixConfig();
        AiConfig aiConfig = actual.aiConfig();
        WeaponSystem weaponSystem = new WeaponSystem(combatConfig);
        return List.of(
                new RaidFlowSystem(aiConfig, combatConfig),
                new InputSystem(),
                new AiSystem(aiConfig, combatConfig, weaponSystem),
                new MovementPhysicsSystem(),
                weaponSystem,
                new ProjectileSystem(combatConfig),
                new ExplosionSystem(combatConfig),
                new LootInteractionSystem(lootConfig, affixConfig),
                new CorpseLootSystem(lootConfig, affixConfig),
                new DogTagSystem(actual.dogTagConfig(), lootConfig, affixConfig),
                new EndlessStreamingSystem(),
                new SnapshotSystem(combatConfig));
    }

    public GameRoom(String roomCode, String raidCode, String mapTemplateCode,
                    MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                    ConfigSnapshot config, SimulationSettings settings) {
        this(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config, settings, 1);
    }

    public GameRoom(String roomCode, String raidCode, String mapTemplateCode,
                    MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                    ConfigSnapshot config, SimulationSettings settings, int maxPlayers) {
        this(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config, settings,
                testArenaGeneratedMap(mapTemplateCode, mapSeed, mapMode),
                defaultSystems(config), maxPlayers);
    }

    public GameRoom(String roomCode, String raidCode, String mapTemplateCode,
                    MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                    ConfigSnapshot config, SimulationSettings settings, GeneratedMap generatedMap) {
        this(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config, settings,
                generatedMap, defaultSystems(config), 1);
    }

    public GameRoom(String roomCode, String raidCode, String mapTemplateCode,
                    MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                    ConfigSnapshot config, SimulationSettings settings, GeneratedMap generatedMap,
                    int maxPlayers) {
        this(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config, settings,
                generatedMap, defaultSystems(config), maxPlayers);
    }

    private GameRoom(String roomCode, String raidCode, String mapTemplateCode,
                     MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                     ConfigSnapshot config, SimulationSettings settings,
                     GeneratedMap generatedMap, List<System> systems, int maxPlayers) {
        this(roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, durationSeconds, config, settings,
                generatedMap.tileMap(), generatedMap.chunkPlacements(), generatedMap.extractPoints(),
                generatedMap.layoutHash(), generatedMap.lootAnchors(), generatedMap.aiSpawns(), systems,
                maxPlayers);
    }

    private GameRoom(String roomCode, String raidCode, String mapTemplateCode,
                     MapGenerationMode mapMode, String mapSeed, int durationSeconds,
                     ConfigSnapshot config, SimulationSettings settings,
                     TileMap tileMap, List<ChunkPlacement> chunkPlacements,
                     List<ExtractPointInfo> extractPoints, String layoutHash,
                     List<LootAnchor> lootAnchors, List<AiSpawnAnchor> aiSpawns, List<System> systems,
                     int maxPlayers) {
        this.roomCode = roomCode;
        this.raidCode = raidCode;
        this.mapTemplateCode = mapTemplateCode;
        this.mapMode = mapMode;
        this.mapSeed = mapSeed;
        this.durationSeconds = durationSeconds;
        this.maxPlayers = Math.max(1, maxPlayers);
        this.config = normalizeConfig(config);
        this.combatConfig = this.config.combatConfig();
        this.lootConfig = this.config.lootConfig();
        this.affixConfig = this.config.affixConfig();
        this.aiConfig = this.config.aiConfig();
        this.mapGenerator = new MapGenerator(this.config.mapGenerationConfig());
        this.settings = settings;
        this.clock = new SimClock(settings.tickRate());
        this.rng = new RngStreams(RngStreams.seedFromString(mapSeed));
        this.tileMap = tileMap;
        this.chunkPlacements = new ArrayList<>(chunkPlacements);
        this.extractPoints = new ArrayList<>(extractPoints);
        this.layoutHash = layoutHash;
        this.lootAnchors = List.copyOf(lootAnchors);
        this.aiSpawns = List.copyOf(aiSpawns);
        this.nextEndlessChunkIndex = chunkPlacements.size();
        this.systemRegistry = new SystemRegistry(systems);
        this.commandQueue = new CommandQueue(settings.commandQueueCapacity());
        this.durationTicks = settings.durationTicks(durationSeconds);
        for (System system : this.systemRegistry.systems()) {
            system.onAttach(this);
        }
    }

    private static ConfigSnapshot normalizeConfig(ConfigSnapshot config) {
        if (config == null) {
            throw new IllegalArgumentException("ConfigSnapshot is required");
        }
        return config;
    }

    private static GeneratedMap testArenaGeneratedMap(String mapTemplateCode, String mapSeed,
                                                       MapGenerationMode mapMode) {
        TileMap tileMap = TileMap.testArena();
        List<ChunkPlacement> chunks = List.of(new ChunkPlacement(TileMap.TEST_ARENA_CHUNK_CODE, 0, 0));
        List<ExtractPointInfo> extracts = List.of(new ExtractPointInfo(
                GameDefaults.DEFAULT_EXTRACT_POINT_CODE,
                tileMap.extractPointX(), tileMap.extractPointY(), "fixed"));
        return new GeneratedMap(mapTemplateCode, mapSeed, mapMode, tileMap.layoutHash(),
                List.of(), chunks, extracts, List.of(), List.of(),
                new GeneratedMap.NavGraph(List.of(), List.of()), tileMap);
    }

    public boolean submit(GameCommand command) {
        boolean accepted = commandQueue.offer(command);
        if (!accepted) {
            log.debug("Command queue full, dropped command type={} room={}",
                    command.getClass().getSimpleName(), roomCode);
        }
        return accepted;
    }

    /**
     * 执行一个固定步长 tick：消费命令 -> 执行系统 -> 推进时钟。
     */
    public void tick() {
        if (state.isTerminal()) {
            return;
        }
        GameCommand command;
        while ((command = commandQueue.poll()) != null) {
            for (System system : systemRegistry.systems()) {
                system.handleCommand(this, command);
            }
            if (state.isTerminal()) {
                break;
            }
        }
        if (!state.isTerminal()) {
            long currentTick = clock.tick();
            double dt = clock.dtSeconds();
            for (System system : systemRegistry.systems()) {
                if (state.isTerminal()) {
                    break;
                }
                system.tick(this, currentTick, dt);
            }
        }
        flushEvents();
        clock.advance();
    }

    public String stateHash() {
        return SimulationStateHasher.hash(this);
    }

    public long droppedCommandCount() {
        return commandQueue.droppedCount();
    }

    public int pendingOutboundCount() {
        return outbound.size();
    }

    @Override
    public String roomCode() {
        return roomCode;
    }

    @Override
    public String raidCode() {
        return raidCode;
    }

    @Override
    public String mapTemplateCode() {
        return mapTemplateCode;
    }

    @Override
    public MapGenerationMode mapMode() {
        return mapMode;
    }

    @Override
    public String mapSeed() {
        return mapSeed;
    }

    @Override
    public int durationSeconds() {
        return durationSeconds;
    }

    @Override
    public ConfigSnapshot config() {
        return config;
    }

    @Override
    public RngStreams rng() {
        return rng;
    }

    @Override
    public SimEventBus events() {
        return events;
    }

    @Override
    public SimulationSettings settings() {
        return settings;
    }

    @Override
    public SimClock clock() {
        return clock;
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public TileMap tileMap() {
        return tileMap;
    }

    @Override
    public List<ChunkPlacement> chunkPlacements() {
        return Collections.unmodifiableList(chunkPlacements);
    }

    @Override
    public List<ExtractPointInfo> extractPoints() {
        return Collections.unmodifiableList(extractPoints);
    }

    private static final int ENDLESS_EXTEND_MARGIN_TILES = 18;

    @Override
    public void maybeExtendEndlessMap() {
        if (mapMode != MapGenerationMode.ENDLESS || state != RoomState.RUNNING) {
            return;
        }
        double rightEdge = tileMap.width() * PhysicsConstants.TILE_SIZE;
        double threshold = rightEdge - ENDLESS_EXTEND_MARGIN_TILES * PhysicsConstants.TILE_SIZE;
        double maxPlayerX = Double.NEGATIVE_INFINITY;
        for (PlayerSlot slot : players.values()) {
            SimEntity entity = world.getById(slot.getEntityId());
            if (entity != null) {
                TransformComponent transform = entity.get(TransformComponent.class);
                if (transform != null) {
                    maxPlayerX = Math.max(maxPlayerX, transform.getX());
                }
            }
        }
        if (maxPlayerX < threshold) {
            return;
        }
        int chunkIndex = nextEndlessChunkIndex;
        MapGenerator.AppendedChunk appended = mapGenerator.appendEndlessChunk(
                tileMap, mapTemplateCode, mapSeed, chunkIndex);
        nextEndlessChunkIndex++;
        chunkPlacements.add(appended.placement());
        extractPoints.addAll(appended.extractPoints());
        for (LootAnchor anchor : appended.lootAnchors()) {
            spawnContainer(anchor);
        }
        for (AiSpawnAnchor anchor : appended.aiSpawns()) {
            AiEntityFactory.spawn(world, anchor.rank(), anchor.x(), anchor.y(), aiConfig, combatConfig);
        }
        broadcast(GameMessageType.RAID_CHUNK, new RaidChunkPayload(chunkIndex,
                appended.placement().chunkCode(), appended.originTileX(), appended.widthTiles(),
                tileMap.height(), PhysicsConstants.TILE_SIZE, appended.rows(), appended.extractPoints()));
    }

    private void spawnContainer(LootAnchor anchor) {
        SimEntity container = world.spawn(EntityType.CONTAINER);
        container.put(TransformComponent.class, new TransformComponent(anchor.x(), anchor.y()));
        com.berry.backend.modules.game.simulation.component.ContainerComponent component =
                new com.berry.backend.modules.game.simulation.component.ContainerComponent();
        component.setContainerCode(anchor.code());
        component.setContainerType(anchor.containerType());
        component.setLootTableId(anchor.lootTableId());
        container.put(com.berry.backend.modules.game.simulation.component.ContainerComponent.class, component);
    }

    @Override
    public String layoutHash() {
        return layoutHash;
    }

    @Override
    public List<LootAnchor> lootAnchors() {
        return lootAnchors;
    }

    @Override
    public List<AiSpawnAnchor> aiSpawns() {
        return aiSpawns;
    }

    @Override
    public String nextItemInstanceCode() {
        return "item-" + nextItemSequence++;
    }

    @Override
    public long currentTick() {
        return clock.tick();
    }

    @Override
    public long raidStartEpochMillis() {
        return raidStartEpochMillis;
    }

    @Override
    public long durationTicks() {
        return durationTicks;
    }

    @Override
    public RoomState state() {
        return state;
    }

    public RoomState getState() {
        return state;
    }

    @Override
    public int maxPlayers() {
        return maxPlayers;
    }

    public int playerCount() {
        return players.size();
    }

    @Override
    public void markRunning() {
        if (state == RoomState.WAITING) {
            state = RoomState.RUNNING;
            if (raidStartEpochMillis == 0L) {
                raidStartEpochMillis = java.lang.System.currentTimeMillis();
            }
        }
    }

    @Override
    public PlayerSlot findPlayer(String userCode) {
        return players.get(userCode);
    }

    @Override
    public Collection<PlayerSlot> players() {
        return Collections.unmodifiableCollection(players.values());
    }

    @Override
    public boolean registerPlayer(String userCode, PlayerLoadout loadout) {
        if (players.containsKey(userCode) || players.size() >= maxPlayers) {
            return false;
        }
        PlayerLoadout actualLoadout = loadout == null ? PlayerLoadout.defaultTest() : loadout;
        SimEntity entity = world.spawn(EntityType.PLAYER);
        entity.put(PlayerComponent.class, new PlayerComponent(userCode));
        entity.put(TransformComponent.class, new TransformComponent(tileMap.spawnX(), tileMap.spawnY()));
        entity.put(VelocityComponent.class, new VelocityComponent(0.0, 0.0));
        entity.put(ColliderComponent.class, new ColliderComponent(
                PhysicsConstants.PLAYER_WIDTH, PhysicsConstants.PLAYER_HEIGHT));
        entity.put(InputComponent.class, new InputComponent());
        entity.put(HealthComponent.class, new HealthComponent(100, 100));
        StatComponent stat = StatComponent.defaults();
        InventoryComponent inventory = new InventoryComponent();
        inventory.setMaxSlots(lootConfig.inventoryMaxSlots());
        inventory.setMaxWeight(lootConfig.inventoryMaxWeight());
        for (PlayerLoadout.DeployedAmmo ammo : actualLoadout.ammos()) {
            try {
                var def = lootConfig.item(ammo.itemId());
                inventory.getItems().add(new ItemInstance(ammo.itemInstanceCode(), def.id(), def.name(),
                        def.category(), def.weight(), def.gridWidth(), def.gridHeight(), List.of(),
                        Math.max(1, ammo.count())));
            } catch (IllegalArgumentException ignored) {
                // 未知弹药配置忽略
            }
        }
        PlayerStatCalculator.recompute(stat, inventory, affixConfig);
        entity.put(StatComponent.class, stat);
        entity.put(InventoryComponent.class, inventory);
        entity.put(PlayerStatsComponent.class, new PlayerStatsComponent());
        entity.put(PlayerStateComponent.class, new PlayerStateComponent(PlayerState.IDLE, true));
        ArmorComponent armorComponent = new ArmorComponent(0, 0, false, false);
        PlayerLoadout.DeployedArmor deployedArmor = actualLoadout.armor();
        if (deployedArmor != null && combatConfig.hasArmor(deployedArmor.armorId())) {
            ArmorConfig armorConfig = combatConfig.armor(deployedArmor.armorId());
            double durability = deployedArmor.durability() < 0.0 ? armorConfig.maxDurability()
                    : Math.min(deployedArmor.durability(), armorConfig.maxDurability());
            armorComponent = new ArmorComponent(armorConfig.armorClass(),
                    (int) Math.round(durability), armorConfig.headProtection(), armorConfig.torsoProtection());
        }
        entity.put(ArmorComponent.class, armorComponent);
        entity.put(WeaponHolderComponent.class,
                WeaponHolderFactory.createFromLoadout(combatConfig, actualLoadout));
        PlayerSlot slot = new PlayerSlot(userCode);
        slot.setEntityId(entity.getId());
        slot.setEntityCode(entity.getCode());
        slot.setDeployedWeaponCodes(actualLoadout.deployedItemCodes());
        slot.setDeployedAmmos(actualLoadout.ammos());
        if (deployedArmor != null) {
            slot.setArmorId(deployedArmor.armorId());
            slot.setArmorItemCode(deployedArmor.itemInstanceCode());
        }
        players.put(userCode, slot);
        return true;
    }

    @Override
    public void emitEvent(RaidEventType type, Object data) {
        pendingEvents.add(new RaidEventEntry(type.wire(), data));
    }

    private void flushEvents() {
        if (pendingEvents.isEmpty()) {
            return;
        }
        List<RaidEventEntry> events = List.copyOf(pendingEvents);
        pendingEvents.clear();
        long eventCode = nextEventCode++;
        broadcast(GameMessageType.RAID_EVENT,
                new RaidEventPayload(eventCode, clock.tick(), events));
    }

    @Override
    public boolean removePlayer(String userCode) {
        PlayerSlot slot = players.remove(userCode);
        if (slot == null) {
            return false;
        }
        releasedUsers.add(userCode);
        // 阵亡玩家的实体保留为尸体容器，供队友继续搜刮；存活玩家主动离开才移除实体
        if (!slot.isDead()) {
            SimEntity entity = world.getById(slot.getEntityId());
            if (entity != null) {
                world.remove(entity);
            }
        }
        return true;
    }

    @Override
    public void broadcast(GameMessageType type, Object data) {
        for (PlayerSlot slot : players.values()) {
            outbound.offer(new OutboundDelivery(slot.getUserCode(), new OutboundFrame(type.wire(), data)));
        }
    }

    @Override
    public void sendTo(String userCode, GameMessageType type, Object data) {
        if (players.containsKey(userCode)) {
            outbound.offer(new OutboundDelivery(userCode, new OutboundFrame(type.wire(), data)));
        }
    }

    @Override
    public void endRaid(RaidStatus status) {
        if (state.isTerminal()) {
            return;
        }
        state = RoomState.ENDED;
        for (PlayerSlot slot : new ArrayList<>(players.values())) {
            if (!slot.isSettled()) {
                settlePlayerSlot(slot, status);
            }
        }
    }

    @Override
    public void settlePlayer(String userCode, RaidStatus status) {
        if (state.isTerminal()) {
            return;
        }
        PlayerSlot slot = players.get(userCode);
        if (slot == null || slot.isSettled()) {
            return;
        }
        settlePlayerSlot(slot, status);
    }

    private void settlePlayerSlot(PlayerSlot slot, RaidStatus status) {
        int elapsedSeconds = (int) Math.min(Integer.MAX_VALUE, clock.tick() / clock.tickRate());
        SimEntity entity = world.getById(slot.getEntityId());
        List<ItemInstance> playerItems = new ArrayList<>();
        int killsAi = 0;
        if (entity != null) {
            InventoryComponent inventory = entity.get(InventoryComponent.class);
            if (inventory != null) {
                playerItems.addAll(inventory.getItems());
            }
            PlayerStatsComponent stats = entity.get(PlayerStatsComponent.class);
            if (stats != null) {
                killsAi = stats.getKillsAi();
            }
        }
        List<ItemInstance> extractedItems = status == RaidStatus.EXTRACTED
                ? List.copyOf(playerItems) : List.of();
        List<ItemInstance> lostItems = new ArrayList<>();
        if (status != RaidStatus.EXTRACTED) {
            lostItems.addAll(playerItems);
            lostItems.addAll(deployedWeaponItems(slot));
        }
        List<ItemInstance> collectedDogTags = status == RaidStatus.EXTRACTED
                ? playerItems.stream().filter(item -> item.category() == ItemCategory.DOG_TAG).toList()
                : List.of();
        RaidResultSummary result = new RaidResultSummary(raidCode, status.wire(), elapsedSeconds,
                killsAi, extractedItems, List.copyOf(lostItems), collectedDogTags);
        java.util.Map<String, Double> durabilityMap = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> ammoRemainingMap = new java.util.LinkedHashMap<>();
        if (entity != null) {
            WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
            if (holder != null) {
                for (WeaponState state : holder.getSlots()) {
                    String itemCode = state.getItemInstanceCode();
                    if (itemCode == null || itemCode.isBlank()) {
                        continue;
                    }
                    WeaponConfig weaponConfig = combatConfig.weapon(state.getWeaponId());
                    double durability = state.getDurability() < 0.0
                            ? weaponConfig.maxDurability() : state.getDurability();
                    durabilityMap.put(itemCode, durability);
                }
            }
            if (slot.getArmorItemCode() != null && !slot.getArmorItemCode().isBlank()) {
                ArmorComponent armor = entity.get(ArmorComponent.class);
                if (armor != null) {
                    durabilityMap.put(slot.getArmorItemCode(), (double) armor.getDurability());
                }
            }
            InventoryComponent inventory = entity.get(InventoryComponent.class);
            for (PlayerLoadout.DeployedAmmo ammo : slot.getDeployedAmmos()) {
                int remaining = 0;
                if (inventory != null) {
                    for (ItemInstance item : inventory.getItems()) {
                        if (ammo.itemInstanceCode().equals(item.itemInstanceCode())) {
                            remaining = item.count();
                            break;
                        }
                    }
                }
                ammoRemainingMap.put(ammo.itemInstanceCode(), remaining);
            }
        }
        RoomEndedEvent event = new RoomEndedEvent(roomCode, raidCode, slot.getUserCode(),
                mapTemplateCode, mapSeed, mapMode.wire(), layoutHash, config.version(), result,
                slot.getDeployedWeaponCodes(), durabilityMap, ammoRemainingMap);
        slot.setSettled(true);
        pendingEndedEvents.add(event);
        this.lastRoomEndedEvent = event;
        sendTo(slot.getUserCode(), GameMessageType.RAID_END,
                new RaidEndPayload(roomCode, raidCode, status.wire(), result));
    }

    public List<RoomEndedEvent> drainEndedEvents() {
        List<RoomEndedEvent> drained = new ArrayList<>(pendingEndedEvents);
        pendingEndedEvents.clear();
        return drained;
    }

    public List<String> drainReleasedUsers() {
        List<String> drained = new ArrayList<>(releasedUsers);
        releasedUsers.clear();
        return drained;
    }

    private List<ItemInstance> deployedWeaponItems(PlayerSlot slot) {
        if (slot == null) {
            return List.of();
        }
        SimEntity entity = world.getById(slot.getEntityId());
        if (entity == null) {
            return List.of();
        }
        WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
        if (holder == null) {
            return List.of();
        }
        List<ItemInstance> items = new ArrayList<>();
        for (WeaponState state : holder.getSlots()) {
            var def = lootConfig.item(state.getWeaponId());
            String code = state.getItemInstanceCode() == null || state.getItemInstanceCode().isBlank()
                    ? "weapon-" + state.getWeaponId() : state.getItemInstanceCode();
            items.add(new ItemInstance(code, def.id(), def.name(), def.category(), def.weight(),
                    def.gridWidth(), def.gridHeight(), List.of()));
        }
        return items;
    }

    public RoomEndedEvent lastRoomEndedEvent() {
        return lastRoomEndedEvent;
    }

    @Override
    public List<OutboundDelivery> drainOutbound() {
        List<OutboundDelivery> drained = new ArrayList<>();
        OutboundDelivery delivery;
        while ((delivery = outbound.poll()) != null) {
            drained.add(delivery);
        }
        return drained;
    }
}
