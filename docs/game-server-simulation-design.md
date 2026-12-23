# Berry Hunt 服务端权威模拟层架构设计与开发计划

> 状态：设计稿（待评审）
> 适用阶段：MVP0 起搭建骨架，MVP5/MVP6 完整落地
> 技术基线：Java 25 / Spring Boot 4.2.1 + PostgreSQL 15/16 + Flyway（进程内模块化）；预留 Netty 独立部署

---

## 1. 目标与设计原则

### 1.1 目标

服务端成为**唯一真相源（Server Authority）**，以下能力全部在服务端模拟和计算：

- 玩家输入处理与移动/平台物理
- 武器开火、弹道、穿透、命中、护甲伤害
- 爆炸、投掷物、范围伤害与遮挡
- 地图随机生成（区块拼装、出生点/撤离点/物资点/事件点、导航图）
- 容器与战利品生成、拾取仲裁
- AI 感知、行为、寻路、战斗
- 肉鸽词条/芯片/状态效果/技能/装备的属性修正与最终数值计算
- 战局计时、撤离判定、随机事件、结算与持久化

客户端只做：输入采集、状态插值/预测、渲染与表现、UI 展示。**不信任客户端上报的位置、伤害、掉落、随机结果。**

### 1.2 设计原则

1. **控制面与模拟面分离**：Spring REST/MyBatis/鉴权/存档属于控制面；房间 tick 模拟属于模拟面。模拟代码不依赖 Spring Web、Tomcat、MyBatis，可在内存中独立运行和测试。
2. **数据驱动**：所有数值、公式系数、词条、AI 参数、地图区块、生成规则均来自版本化配置表，模拟代码不写死数值。
3. **确定性可复现**：固定步长 + 独立随机数流 + 输入日志，可凭 `raidSeed + inputs` 重放整局；同一 seed 生成同一张地图与同一份战利品。
4. **事件驱动 + 系统化**：Entity 持有数据，System 按固定顺序处理，跨系统通过房间内事件/命令交互。
5. **房间单线程语义**：每个房间状态只在一个线程上被修改，避免锁和竞态；网络线程只投递消息到房间队列。
6. **可替换边界**：`GameSimulationEngine`、`GameCodec`、`RoomScheduler`、`ConfigProvider` 均为接口，后续可以替换 Netty、拆分独立进程或改协议，而不影响业务 Service。
7. **扩展预留**：新增武器/效果/词条/状态/AI 行为/随机事件/地图区块规则，只加配置与注册表实现，不改引擎主循环。

### 1.3 明确不做的早期事项

- 不引入复杂物理引擎（Matter/Box2D）：2D 横版平台跳跃使用**自研确定性 AABB + tilemap 碰撞**，可控且易回放。
- 不在 MVP 阶段引入完整 ECS 数据库式架构：12 单位/房间的规模下，轻量 Entity + Component POJO + System 足够，避免过度工程。
- 不一开始就做 60Hz 服务端 tick：建议**模拟 tick 30Hz，快照广播 20Hz，客户端 60Hz 渲染插值**。

---

## 2. 总体架构

### 2.1 分层视图

```
┌──────────────────────────────────────────────────────────────────────┐
│                          客户端 (Phaser + TS)                         │
│  输入采集 │ 本地预测/插值 │ 渲染表现 │ UI │ NetworkManager             │
└───────────────▲──────────────────────────────────────┬───────────────┘
                │ WS 快照/事件 (JSON→二进制预留)         │ WS 输入/指令
┌───────────────┴──────────────────────────────────────▼───────────────┐
│                        接入层 / 控制面 (Spring)                       │
│  GameWebSocketHandler  ←只做帧解析/鉴权上下文/转发→  GameRoomService   │
│  REST Controllers: Save / Config / Trader / Raid / Admin             │
│  WsCodec ──► RoomCommandQueue                                         │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ 命令/查询（边界调用）
┌───────────────────────────────▼──────────────────────────────────────┐
│                      模拟面：GameSimulationEngine                     │
│  RoomScheduler (房间调度/固定步长)                                     │
│   └── GameRoom (单线程串行状态机)                                      │
│        ├── World (Entity/Component、空间索引、tilemap 世界)            │
│        ├── Systems (有序执行)                                         │
│        │   Input → Status → MovementPhysics → Combat → Projectile     │
│        │   → Explosion → AI → Loot/Interaction → Event/Extraction     │
│        │   → SnapshotBuilder                                          │
│        ├── StatEngine (属性聚合/词条/公式)                             │
│        ├── MapGenerator (种子→区块序列/锚点/导航图)                    │
│        └── RngStreams / SimEventBus / ReplayRecorder                  │
│  ConfigSnapshot (按版本只读)                                           │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ 战局结束/开局边界调用
┌───────────────────────────────▼──────────────────────────────────────┐
│                    业务面 (现有 Spring Service/Repository)             │
│  GameSaveService  GameConfigService  GameTraderService  RaidLog       │
│  PostgreSQL: t_game_hideout / t_game_character / t_game_raid_log...   │
└──────────────────────────────────────────────────────────────────────┘
```

### 2.2 关键边界约定

| 边界 | 规则 |
|---|---|
| WS → 房间 | `GameWebSocketHandler` 只解析帧、取 `userId`，调用 `GameRoomService`；禁止在 Handler 写业务判断（遵循 AGENTS.md） |
| 房间 tick ↔ Spring | tick 内**禁止**访问数据库、HTTP、Spring Bean；结束时通过事件/结果对象交给 Service 持久化 |
| 配置读取 | 房间在 `raid.start` 时绑定 `ConfigSnapshot` 版本，整局不变；热更新只影响新房间 |
| 客户端 | 只上报输入与意图（按键、角度、目标 ID），服务端推导结果 |
| 结算 | 服务端根据房间内真实状态生成 `RaidResult`，客户端不再上传 lootItems（旧接口改造见 §7.3） |

### 2.3 模块包结构

```
backend/src/main/java/com/berry/backend/modules/game/
├── controller/                     # REST（已有，保持不变）
├── service/                        # 业务编排（已有 + 扩展）
│   ├── GameSaveService.java
│   ├── GameConfigService.java
│   └── GameRaidService.java        # 房间管理/开局/结算编排（新增）
├── repository/ mapper/ entity/ dto/ vo/ convert/ exception/   # 现有约定
├── websocket/
│   ├── GameWebSocketHandler.java   # 仅路由/鉴权/转发
│   ├── GameTypeConstants.java
│   └── GameCodec.java              # 帧编解码接口 + JSON 实现
├── simulation/                     # 核心：不依赖 Spring Web/MyBatis
│   ├── engine/
│   │   ├── GameSimulationEngine.java
│   │   ├── RoomScheduler.java
│   │   ├── GameRoom.java
│   │   ├── RoomState.java          # 房间状态机枚举
│   │   ├── SimClock.java           # 固定步长时钟
│   │   ├── SimEventBus.java        # 房间内同步事件总线
│   │   ├── CommandQueue.java       # 每房间命令队列（线程安全入口）
│   │   └── RngStreams.java         # 确定性随机数流
│   ├── config/                     # 配置快照与模型
│   │   ├── ConfigSnapshot.java
│   │   ├── MapTemplateConfig.java
│   │   ├── WeaponConfig.java
│   │   └── ...
│   ├── world/
│   │   ├── World.java
│   │   ├── SimEntity.java
│   │   ├── EntityManager.java
│   │   ├── SpatialHashGrid.java
│   │   ├── TileMap.java
│   │   ├── ChunkInstance.java
│   │   └── System.java  SystemRegistry.java
│   ├── system/                     # 按顺序执行的系统
│   │   ├── InputSystem.java
│   │   ├── StatusSystem.java
│   │   ├── MovementPhysicsSystem.java
│   │   ├── WeaponSystem.java
│   │   ├── ProjectileSystem.java
│   │   ├── ExplosionSystem.java
│   │   ├── AiSystem.java
│   │   ├── LootInteractionSystem.java
│   │   ├── RaidFlowSystem.java     # 计时/撤离/随机事件/结束判定
│   │   └── SnapshotSystem.java
│   ├── component/                  # 纯数据组件
│   │   ├── TransformComponent.java
│   │   ├── VelocityComponent.java
│   │   ├── ColliderComponent.java
│   │   ├── HealthComponent.java
│   │   ├── InputComponent.java
│   │   ├── WeaponHolderComponent.java
│   │   ├── InventoryComponent.java
│   │   ├── AiComponent.java
│   │   ├── StatusContainerComponent.java
│   │   └── StatComponent.java
│   ├── physics/                    # AABB、碰撞、射线、平台、梯子
│   ├── combat/                     # 武器、弹道、穿透、伤害管线
│   ├── explosion/                  # 手雷、爆炸、范围查询
│   ├── map/                        # 地图生成器、校验器、导航图
│   ├── loot/                       # 容器生成、掉落表、物品实例生成
│   ├── stat/                       # 属性/词条/修正器/公式引擎
│   ├── status/                     # buff/debuff/效果处理器
│   ├── ai/                         # 感知、行为状态机、寻路
│   ├── protocol/                   # 对外快照/事件 DTO（与 WS 契约）
│   └── replay/                     # 输入日志、状态哈希、回放
└── exception/                      # GameErrorCode 扩展模拟相关错误码
```

---

## 3. 核心引擎设计

### 3.1 房间生命周期

```
CREATED ──room.join──► WAITING ──raid.start──► RUNNING ──撤离/全灭/超时──► ENDED ──结算完成──► CLOSED
   │                     │                       │
   └──无人加入超时────────┴──离开全部─────────────┴──异常/服务关闭──► ENDED/ABORTED
```

- **房间 ID**：`solo_{userId}` / `raid_{uuid}`；房间状态只在内存，单机/单实例足够；后续多实例时由 `RoomAllocator` + Redis 维护路由，接口提前预留。
- **玩家会话绑定**：`userId ↔ sessionId ↔ playerEntityId`；断线不立即移除实体，进入 `DISCONNECTED` 状态并保留一段时间（如 30–60s）等待重连；重连发送全量快照 + 当前 tick + 最近事件序号。
- **房间清理**：`ENDED` 后异步执行结算与推送，再释放；定期扫描空房间，防止泄漏。

### 3.2 固定步长与调度

- 模拟 tick：**30Hz**（`dt = 33.333ms`，内部用固定整数微秒/毫秒表示，避免浮点累加误差）。
- 调度方式：`RoomScheduler` 维护固定数量工作线程（初始 4–8，按 CPU 核数配置），每个 `GameRoom` 绑定到其中一个**单线程执行器**，同一房间 tick 永不并发。
- tick 流程：

```
drain CommandQueue (输入/交互/房间指令)
  → for system in orderedSystems: system.tick(ctx, dt)
  → if (tick % snapshotDivider == 0) 生成快照 → 广播
  → 若结束：生成 RaidResult → 投递业务持久化（离开 tick 线程）
```

- 防漂移：使用固定起始时间 + `nextTickTime` 推进；落后时追帧但设上限，超出阈值则跳帧并标记，避免雪崩。
- JDK 25 下可用 `ScheduledExecutorService` / 自研单线程循环；虚拟线程适合阻塞 I/O 并发，但**不替代房间串行 tick**（每个房间仍绑定单个执行器保证确定性）。未来迁移 Netty 时，`RoomScheduler` 可直接替换为 `EventLoopGroup` 实现。

### 3.3 ECS-like 模型

```java
public final class SimEntity {
    private final long id;
    private final EntityType type;
    private final Map<Class<?>, Object> components; // 或按需强类型字段，避免装箱开销
    public <T> T get(Class<T> type);
    public <T> T require(Class<T> type);
    public <T> void put(T component);
}

public interface System {
    int order();                         // 执行顺序
    void tick(RoomContext ctx, long tick, int dtMs);
}

public interface RoomContext {
    World world();
    ConfigSnapshot config();
    RngStreams rng();
    SimEventBus events();
    void sendEvent(ServerEvent event);   // 进入可靠事件队列
}
```

- 实体类型：`PLAYER / AI / PROJECTILE / THROWABLE / CONTAINER / DOOR / DESTRUCTIBLE / EXTRACT_POINT / TRIGGER / ITEM_DROP`。
- 空间索引：`SpatialHashGrid`（网格单元 = 视野或 64px）支持范围查询、射线宽相、爆炸范围、附近 AI 感知。
- 实体 ID：房间内单调递增 `long`，由服务端分配；客户端只回传 ID。

### 3.4 确定性随机（RngStreams）

“一局一条随机源”会在任何新增随机调用后打乱后续所有结果，因此按用途拆独立流：

```java
long raidSeed; // 服务端生成，raid.start 下发（用于客户端复现地图/表现，但服务端不信任客户端计算）

RngStream layoutRng  = rng.stream(raidSeed, "map.layout");
RngStream spawnRng   = rng.stream(raidSeed, "map.spawn");
RngStream lootBase   = rng.stream(raidSeed, "loot");
RngStream combatRng  = rng.stream(raidSeed, "combat." + entityId);
// 每个容器/物品：hash(seed, "loot." + containerId + "." + itemInstanceId)
```

- 算法：`SplitMix64`（纯整数实现，易在 TS 复刻）或 `xorshift64*`；禁止 `java.util.Random` 作为模拟随机源。
- 物品词条生成使用物品实例专属子流：物品 ID 固定则词条固定，便于重放和测试。
- 地图生成仅用整数运算（见 §4.4），不依赖浮点随机，确保未来 TS 客户端如需要也能一致复现。

### 3.5 配置快照与热更新

- `ConfigSnapshot` 是不可变对象，包含所有配置表的反序列化结果与 `configVersion`。
- `GameConfigService` 更新配置时：校验 → 生成新版本快照 → 原子替换全局引用；已运行房间继续持有旧快照。
- `raid.start` 下发 `configVersion`；客户端拉取相同版本配置表（或从本地缓存校验），避免开局后配置不一致。
- 发布前校验：必填字段、引用完整性（物品/配件/掉落表/词条/区块锚点）、数值范围、重复 ID。

### 3.6 事件与命令

- **客户端→服务端**：全部转为 `Command` 入队，单线程在 tick 开头消费；队列有界，超限丢弃旧输入/限制频率。
- **房间内事件**：`SimEventBus` 同步分发，用于系统解耦（如 `EntityDamaged`、`EntityDied`、`NoiseEmitted`、`ItemPickedUp`、`DoorOpened`）。
- **服务端→客户端**：区分两类：
  - **快照（Snapshot）**：周期性、可丢弃/合并的最新状态；
  - **事件（ServerEvent）**：带 `eventId` 的可靠事件，客户端按序处理表现与 UI（命中、拾取、爆炸、随机事件等）。

---

## 4. 模拟子系统详细设计

### 4.1 输入与移动物理

**输入模型**（客户端只上报意图）：

```java
input = {
  seq,                 // 客户端递增序号，用于 ack 与预测纠正
  clientTick,          // 客户端参考 tick，用于 RTT 估算（不直接信任）
  keys,                // 位掩码：左/右/上/下/跳/蹲/跑/交互等
  mouseAngle,          // 仅朝向角
  mouseButtons         // 位掩码
}
```

服务端在 tick 内：校验 seq 单调性/频率 → 写 `InputComponent` → `InputSystem` 转意图（注意 `raid.input` 是状态流，不是“每秒 30 次必须到达”；丢失时沿用上一次输入并记录）。

**MovementPhysicsSystem**：

- 状态机：`IDLE / WALK / RUN / CROUCH / PRONE / JUMP / FALL / LADDER / VAULT / KNOCKBACK / DEAD`（可扩展）。
- 固定步长积分：加速度/减速度/摩擦/重力；速度上限来自 `StatEngine`（负重、装备、技能、buff 影响）。
- 碰撞：玩家 AABB vs tilemap 碰撞层、单向平台（下落穿透/上跳穿越）、梯子区域、门（动态碰撞体）、可破坏物。
- 台阶/斜坡：首版 tile 网格台阶，预留 `SlopeComponent` 与高度图碰撞接口。
- 防穿墙：按速度分割子步或使用扫掠 AABB（swept AABB），保证 `v*dt < tile` 限制。
- 事件产出：`Moved`、`Jumped`、`Landed`（含落地速度→摔伤/噪音）、`FootstepNoise`、`DoorInteracted`。
- 噪声系统：脚步、跳跃落地、开门、换弹等由其他系统订阅并产生 `NoiseEvent`，供 AI 听觉感知。
- 姿态：蹲/趴改变碰撞盒和受击区域，影响命中与可见性。

**反作弊**：服务端完全不接受位置；输入合法性校验（非法键位、超频上报）；对异常频率/瞬移由物理系统天然防止。

### 4.2 战斗、弹道与穿透

**武器与开火**：

1. `WeaponSystem` 处理 `raid.fire` 意图：检查房间状态、存活、武器槽/当前武器、弹匣、换弹/切枪/硬直、射速（按 tick 与 `fireRate` 计算），扣弹、触发后坐力/枪口火光/枪声噪音。
2. 后坐力/散布：由 `StatEngine` 输出的武器最终属性 + 连续开火计数（recoil pattern 曲线查表）计算；水平随机偏移使用该玩家武器的 `combatRng` 子流；服务端生成实际射线方向，**不使用客户端传来的 spread**（协议里客户端只传 `aimAngle`）。
3. 出膛事件：生成 `PROJECTILE` 实体（或近战命中查询），记录 owner、weapon、ammo、伤害/穿透/初速、可穿透剩余、存在时间。

**弹道（ProjectileSystem）**：

- 每 tick 子步推进（`subSteps = ceil(speed*dt / minStep)`，或按段扫掠），避免高速子弹穿透薄墙/跳过敌人。
- 运动模型参数来自弹药配置：初速、重力系数、空气阻力（可按需关闭）、最大射程、穿透力、跳弹（预留）。2D 横版可简化为：速度 + 重力 + 线性阻力。
- 命中检测顺序：
  1. 世界/地形（tile 材质表：木/金属/混凝土/玻璃…带厚度、穿透消耗、遮挡标志）；
  2. 可破坏物/门；
  3. 实体：用命中盒（头/躯干/手臂/腿/胃）线段相交，或先实体 AABB 再局部 hitbox 判定；
  4. 命中后计算剩余穿透穿透力：若可穿透则记录衰减继续飞行（同一目标不重复命中）；否则停止并产出命中数据。
- 命中结算交给 `DamagePipeline`（§4.8）：距离衰减、穿透后伤害衰减、部位倍率、护甲等级与防弹区域、弹种（普通/穿甲/空胸/亚音速）、钝伤与护甲耐久消耗。
- 产出事件：`projectile_fired`（表现）、`hit`（含 attacker/target/limb/damage/penetration/armorDamage/position）、`entity_damaged`、`entity_died`、`projectile_impact`。

**扩展点**：弹药/武器特殊效果用 `OnHitEffectHandler` / `OnFireEffectHandler` 注册表（如爆炸弹、燃烧、穿甲后效、眩晕），配置以 `effectId` 引用实现，无需改引擎。

**近战与投掷**：

- 近战：按 tick 触发一次扇形/线段查询，含前摇/后摇状态与体力消耗。
- 投掷物（手雷/闪光/烟雾）：`THROWABLE` 实体，带引信（create 时确定倒计时）、抛物线、碰撞反弹（摩擦/恢复系数配置）、爆炸/触发逻辑；`raid.fire` 不混用，用独立 `raid.throw` 或在 `raid.interact/useItem` 中携带槽位。

### 4.3 爆炸模拟

`ExplosionSystem` 处理投掷物引爆及环境爆炸（油桶等）：

1. 触发源生成 `ExplosionSpec`（配置：中心、半径、基础伤害、伤害曲线、破片数量/角度范围、对护甲/掩体/可破坏物的作用、冲击力度、是否引燃）。
2. 范围查询：`SpatialHashGrid.queryCircle` 得候选实体与地形 cell。
3. **遮挡**：从爆心到目标多个采样点（头/躯干/脚）做射线检测；被不可穿透地形/掩体挡住则按掩体穿透等级减伤或完全遮挡（防止隔墙炸）。
4. **伤害**：按距离 falloff 曲线 + 遮挡系数 + 部位/护甲/姿态；对可破坏物扣耐久；对玩家/AI 施加 `Knockback`/眩晕/耳鸣状态（`StatEngine` 减益）。
5. **破片**：按配置生成多条扇形/随机方向弹道（走统一弹道管线），受同样的地形/护甲规则；可复用 `ProjectileSystem`。
6. **事件**：`explosion`（位置/半径/类型）、`entity_damaged`、`environment_changed`（破坏物状态）、可选持续区域（燃烧/毒气用 `AreaEffect` 组件 + tick 结算）。

**扩展点**：爆炸形状（圆/扇形/定向/连锁）、传播效果（引燃/引爆附近爆炸物）、环境交互（破门/掀开掩体）通过 `ExplosionShape` 与 `ExplosionEffector` 接口扩展。

### 4.4 地图生成（服务端权威）

**生成输入**：`mapTemplateId + raidSeed + configSnapshot`，输出 `GeneratedMap`（服务端持久于房间内存，并可写入 raid log 便于排查）：

```
GeneratedMap {
  mapTemplateId, mapSeed, layoutVersion,
  chunks: [ { chunkId, x, y, role, rotation?, variant? } ... ],  // 8~14 个区块
  doors: [ { edgeId, chunkA, chunkB, doorType, lockType } ],
  spawnPoints: { playerStarts: [...], aiSpawns: [...], bossSpawns: [...] },
  extractPoints: [ { id, type, condition..., position, visibleByDefault } ],
  lootAnchors: [ { containerId, containerType, chunkId, position, lootTableId } ],
  eventAnchors: [...], navGraph: ...
}
```

**生成流程**：

1. 读取 `MapTemplateConfig`：起始/中间（普通战斗、高价值、连接、特殊事件）/终点/隐藏区块池、每类数量范围、允许连接的方向与端口规则、垂直楼层转换规则（楼梯间区块）、隐藏区块插入概率。
2. 用 `layoutRng` 选起始区块、终点区块；按有向图扩展中间路径：从当前出口端口选择匹配入口的候选区块，按权重选角色与变体，控制总区块数在配置范围内（如 8–14），避免重复规则（按模板配置），形成主路径 + 可选分支。
3. 以概率插入隐藏支线区块（连接在主路径节点上）；确保支线只连接一个入口（或形成允许的回环）且包含高价值/ Boss 锚点。
4. 由 `spawnRng` 选择玩家出生点、AI 出生点、Boss 刷新判定、固定/条件/随机撤离点（类型与位置来自模板约束）；按模板计算撤离条件（时间、物品、费用等配置）。
5. 按区块锚点生成容器：分配 `containerId`，绑定 `lootTableId`，容器内容延迟到首次搜刮/进入视野时生成（用 `loot` 子流）以降低开局开销，同时不改变生成结果。
6. **校验器（关键）**：
   - BFS/图遍历从 playerStarts 到至少一个固定撤离点可达；
   - 所有主路径区块可达；高价值区块/隐藏区块（若生成）可从主路径到达；
   - 门/钥匙约束不形成死锁（若需钥匙，验证钥匙可在本局某处生成或非必需）；
   - 区块端口尺寸/楼层连续性匹配；
   - 失败则按预定义顺序用 seed 派生下一候选重试（有限次数，如 8 次；仍失败回退安全模板）。
7. 生成**导航图**：拼接各区块预烘焙的导航节点（平台边、跳跃边、梯子边、门边），跨区块连接门节点；AI 只查图寻路，不在运行时做复杂几何寻路。
8. 产物：`GeneratedMap` + `layoutHash`。客户端同步方式见 §5.2：**服务端下发 chunk 序列与连接信息**即可，客户端直接按 chunkId 加载资源拼接（不要求客户端运行生成器）；如未来需要客户端离线同 seed 生成，生成算法纯整数化也支持复现。

**配置表设计（区块）**：

```json
// chunks.json 示例
{
  "factory_start_a": {
    "id": "factory_start_a", "role": "start",
    "size": { "w": 1920, "h": 1080 },
    "entries": ["E"], "exits": ["W", "E_lower"],
    "geometry": { "collision": "tilemap", "tilemapId": "...", "layers": [...] },
    "ports": { "W": {"x": 0, "y": 400, "h": 280}, "E": {"x": 1920, "y": 400, "h": 280} },
    "lootAnchors": [{"id": "c1", "type": "weapon_box", "x": 1200, "y": 900}],
    "aiSpawnAnchors": [{"x": 800, "y": 900}],
    "navNodes": [ ... ], "navEdges": [ ... ]
  }
}
```

**扩展点**：地图模板规则可增加约束（地形主题、危险度评分、Boss 房必现、钥匙依赖图生成器）、生成阶段可注册 `MapGenStage`（如地形装饰、事件布点、谜题）；新地图只加配置表与 chunk 资源。

### 4.5 搜刮、容器与物品实例

- **容器生成**：进入房间或首次访问时由 `LootService` 按 `LootTableConfig` 用确定性子流掷出物品列表；容器状态（未搜索/搜索中/已搜索）在服务端；搜索有耗时/动画同步，搜索期间状态变化受服务端校验。
- **物品实例**：`itemInstance = { instanceId, itemId, durability, attachments[], affixes[], count, insurance? }`；生成后不可变（修改走服务端命令），并随存档 JSON 持久化。
- **拾取/丢弃/移动**：`raid.interact` 携带目标容器/物品与动作，服务端校验距离、容器状态、背包容量（网格占位、旋转、重量）、战斗/硬直状态；结果通过事件 `loot` / `inventory_update` 下发；物品实例 ID 服务端生成，禁止客户端凭空创建。
- **掉落表**：支持嵌套表、权重、保底、稀有度、按威胁等级/地图模板/容器类型修正；生成逻辑全部数据驱动。
- **玩家死亡/撤离**：安全箱（按藏身处配置的格子数）内物品保留；其余背包/装备按规则掉落或丢失；尸体可变为容器。
- **扩展点**：`LootRollModifier` 注册表（幸运词条、任务物品、活动加成）、`ContainerBehavior`（钥匙锁、撬锁概率、陷阱、限时保险箱）。

### 4.6 AI 模拟

**感知 `AIPerceptionSystem`**：

- 视觉：视野扇形/距离 + 射线遮挡检测（tilemap/掩体）、姿态影响（蹲/趴降低发现速度）、光照/夜视预留。
- 听觉：订阅 `NoiseEvent`（枪声、脚步、爆炸、玻璃破碎…），按距离衰减；消音器/亚音速降低噪声半径。
- 记忆：最后已知目标位置、未确认状态；警戒计时。
- 产出：`TargetSpotted`、`NoiseHeard`、`LostTarget`。

**行为 `AiSystem`**：

- 状态机按设计文档：`IDLE → ALERTED → COMBAT → FLEE`，可扩展 `PATROL / SEARCH / INVESTIGATE / SUPPRESS / REINFORCE`；参数（反应时间、精度、视野、听觉、仇恨、协同）来自 `enemies.json` + 动态威胁等级修正。
- 小队协同（Raider）：共享感知/压制/包抄点选择，通过 `SquadCoordinator` 接口，首版可简化。
- 寻路：基于 `GeneratedMap.navGraph` 做 A*；动态门/障碍更新边代价或禁用；跨区块走分层路径（区块级路由 + 块内节点）；预留流场/多目标寻路。
- 战斗：AI 也走统一 `WeaponSystem`/`ProjectileSystem`/`DamagePipeline`，只是输入由 `AiSystem` 生成，确保与玩家同规则、可回放；难度调整通过配置/状态修正，而非作弊改判定。
- 性能：AI 感知/寻路限频（如 10Hz 或分帧错峰），每 tick 只推进少量昂贵计算；500 房间量级需保证 tick 预算。

**扩展点**：`AiBehavior` 接口注册行为、`PerceptionSensor` 接口（夜视、热成像、听诊）、`SquadStrategy`；后续可从行为树/状态机扩展为可配置行为树，但不在首版引入复杂编辑器。

### 4.7 肉鸽词条与属性计算引擎（StatEngine）

这是跨装备、改装、技能、状态、临时芯片、环境、威胁等级的统一数值层，**必须在 MVP 早期定型**，否则后期各处硬编码公式会失控。

#### 4.7.1 模型

```
StatKey (枚举/常量 ID)
  MAX_HEALTH / MAX_STAMINA / MOVE_SPEED / CARRY_WEIGHT
  WEAPON_DAMAGE / FIRE_RATE / RELOAD_TIME / SPREAD_BASE / RECOIL_VERTICAL / RECOIL_HORIZONTAL
  ARMOR_RATING / PENETRATION / LOOT_SPEED / MEDICAL_SPEED / NOISE_MULTIPLIER
  ...

Modifier {
  sourceId,        // 装备实例/词条/状态/技能/环境等来源唯一标识
  statKey,
  op,              // SET / ADD_FLAT / ADD_PERCENT / MULTIPLY / MIN / MAX / CLAMP
  group,           // 同组 ADD_PERCENT 相加；MULTIPLY 按优先级相乘
  value,
  priority,
  condition?       // 可选条件：低血量、夜图、移动中、对特定敌人类型等
}

StatContext {
  entity 基础属性（来自角色存档/敌人模板）
  equipment (武器/配件/护甲/背包)
  affixes (物品词条)
  skills (熟练度)
  statuses (buff/debuff/伤情)
  roguelikeChips (局内临时芯片)
  environment (地图主题/时间/威胁等级/事件)
}
```

**计算管线（纯函数、确定性顺序）**：

1. 收集所有启用来源的修正器（`ModifierProvider` 实现：`EquipmentProvider`、`AffixProvider`、`SkillProvider`、`StatusProvider`、`ChipProvider`、`EnvironmentProvider`）→ 按 `(statKey, priority, sourceId)` 稳定排序。
2. 对每个 stat：
   - 起点：基础值；
   - `SET`（最高优先级，覆盖/锁定）→ `ADD_FLAT` 求和 → `ADD_PERCENT` 同组求和后乘 → `MULTIPLY` 依次连乘 → `MIN/MAX/CLAMP`；
   - 统一舍入规则（配置或 StatKey 定义，如伤害取整、时间保留小数），避免不同端不一致。
3. **派生公式**：最终战斗/移动参数不直接散落在业务里，由 `StatFormulaRegistry` 按 `StatKey` 计算（例如 `recoil_actual = base * (1 + attachmentMods) * skillFactor * stanceFactor` 的通用修正器也可直接表达，复杂公式走注册表公式类/配置系数）。
4. 缓存：`StatComponent` 持 `StatSnapshot` + `dirty` 标记；装备变化、状态增删、技能变化、芯片拾取、进入条件（低血量等）触发重算；高频条件型修正可按条件分组或事件触发。
5. 快照：每次变化可产出 `stat_update` 事件给客户端展示（或客户端用同配置计算 UI 展示，最终判定以服务端为准）。

**伤害管线 `DamagePipeline`**（与 StatEngine 配合，独立于属性计算）：

```
AttackContext(attackerStats, weapon, ammo, hitInfo, distance, targetStats, armor, limb)
  → 基础伤害（武器+弹药+修正器）
  → 距离/穿透衰减
  → 部位倍率
  → 护甲/头盔覆盖与等级、弹种穿甲/钝伤、护甲耐久损耗
  → 暴击/特殊效果（词条/状态/芯片）
  → 最终取整与下限，输出 DamageResult + 事件
```

- 所有系数来自配置表（弹药/护甲/部位/材质/公式参数），可热更新。
- 特殊效果（流血、燃烧、穿甲加成、爆头增伤）通过 `DamageHook`/`StatusEffect` 接口插入，避免在管线里堆 `if (weaponId == ...)`。

#### 4.7.2 肉鸽词条（Affix）系统

**定义**（配置表 `affixes.json`）：

```json
{
  "sharp": {
    "id": "sharp", "name": "锋锐", "slot": "prefix",
    "allowedItemTags": ["weapon", "melee"],
    "conflictGroups": ["damage_prefix"],
    "weight": 100, "minLevel": 1,
    "tiers": [
      { "tier": 1, "minItemLevel": 1, "statModifiers": [
          { "statKey": "WEAPON_DAMAGE", "op": "ADD_PERCENT", "min": 5, "max": 10 }
      ]}
    ]
  }
}
```

**生成流程（物品实例生成时一次确定，服务端权威）**：

1. 根据物品来源（容器/掉落表/商人/奖励+威胁等级+幸运修正）决定稀有度与词条数量（配置权重表）。
2. 用 `affix` 专属子流（由 `itemInstanceId` 派生）抽取：按槽位（prefix/suffix/特殊）和权重选词条；检查 `allowedItemTags`、`minLevel`、`conflictGroups`、同类唯一/叠加上限、互斥标签；抽不到/冲突则重试有界次数。
3. 在 tier 内按 `min..max` 掷出值（可配置取整步长），生成 `affixInstance { affixId, tier, value }`，随物品持久化。
4. 词条只存定义引用和结果值；运行时由 `AffixProvider` 转 `Modifier`，**不在生成时把词条糊成固定属性**，便于后续平衡调整/重算。
5. 局内临时芯片/事件 buff 走 `StatusEffect`/`ModifierProvider`（房间内生效，战局结束消失），与永久物品词条统一走 StatEngine。

**扩展点**：`AffixCondition`（仅特定地图/敌人/状态生效）、`AffixEffectHandler`（命中触发类词条，如“命中 5% 概率点燃”）、`ItemFactory` 生成钩子（任务物品/事件物品）。

### 4.8 状态效果与伤害/死亡

- `StatusEffect` 配置：时长、叠层规则（独立/刷新/叠层上限）、周期 tick（流血/燃烧/中毒）、属性修正（通过 StatEngine 的 StatusProvider）、进入/离开/周期触发效果。
- 常见：流血、燃烧、疼痛、止痛、兴奋剂增益、耳鸣、眩晕、负重/饥饿/口渴（按设计文档扩展）。
- 死亡：产出 `EntityDied` → 掉落/尸体容器逻辑 → 玩家死亡触发战局结束（或观战/结算）；AI 死亡计入击杀统计与经验。
- 所有状态变化进事件队列，客户端只做特效表现。

### 4.9 战局规则、随机事件与结算

- `RaidFlowSystem`：倒计时（`duration` 配置/地图模板）、撤离点激活/条件检查（携带物品、费用、等待倒计时、撤离区内停留时间）、迷失判定（超时）、随机事件调度（`random_events.json`：空投、增援、封锁区，使用各自专属 RNG 子流与时间窗，事件影响地图/生成/环境）。
- **战局结束时服务端生成权威结果**：

```java
RaidResult {
  raidId, mapId, mapSeed, status,     // extracted/died/missing/aborted
  durationSeconds,
  extractedItems, lostItems,          // 服务端由房间物品流生成
  killsAi, killsPlayer,
  expGained,                          // 由技能/经验规则计算或事件累积
  stats,                              // 存活性相关统计（可选）
  configVersion, layoutHash           // 便于复现/排查
}
```

- 结算幂等：以 `raidId` 唯一键防重放；`GameRaidService` 在事务内扣带入装备（开局快照）、入带出物品、更新角色经验/统计、写 `t_game_raid_log`；若 DB 失败重试；房间结果未持久化前保留在内存短暂重试队列。
- **开局快照**：开局时记录玩家带入装备/物品（服务端已持有存档数据，直接读并标记锁定），防止开局后篡改存档或重复带入。

---

## 5. 网络与协议设计

### 5.1 编码与传输抽象

- 沿用 `WsEnvelope { type, data }` 与 `WebSocketSessionManager` 心跳/鉴权；`GameCodec` 接口封装 JSON（首版）与后续二进制（MessagePack/Protobuf）切换。
- `GameWebSocketHandler` 只做：解析帧、取 `userId/sessionId`、调用 `GameRoomService.handle(session, envelope)`；发送走 `GameStateBroadcaster`（封装 sessionManager）。业务校验全部在 Service/模拟层。
- 首版走现有 Tomcat WebSocket（JSON）足够；如果达到阈值再按文档迁移 Netty（实现相同 `GameCodec` + `RoomScheduler` 适配层）。

### 5.2 关键帧（在原有清单基础上补全）

**客户端 → 服务端**

| 类型 | data | 频率/说明 |
|---|---|---|
| `ping` | `{}` | 心跳 |
| `room.join` | `{mapId?, mode, presetLoadoutId?}` | 进入单人/房间；服务端创建/加入房间并锁定带入 |
| `room.ready` / `room.leave` | 见文档 | 联机预留 |
| `raid.input` | `{seq, keys, mouseAngle, mouseButtons}` | 30Hz 或变化时上报；服务端按 seq 去重/防重放 |
| `raid.fire` | `{seq, weaponSlot, aimAngle}` | 开火意图；服务端计算散布/后坐力/命中 |
| `raid.reload` | `{seq, weaponSlot}` | 换弹意图 |
| `raid.switch` | `{seq, slot}` | 切枪/切快捷栏 |
| `raid.useItem` | `{seq, slot, targetId?}` | 使用医疗/食物/投掷物 |
| `raid.interact` | `{seq, targetId, action}` | open/close/loot/search/pickup/drop/unlock/extract 等 |
| `raid.extract` | `{seq, extractPointId}` | 请求撤离；服务端验证条件 |
| `raid.ack` | `{lastEventId}` | 可选，用于可靠事件确认/清理 |

**服务端 → 客户端**

| 类型 | data | 说明 |
|---|---|---|
| `raid.start` | `{roomId, mapTemplateId, mapSeed, layoutHash, chunks[], doors[], spawn, extractPoints[], configVersion, startTick, tickRate, duration}` | 开局下发地图布局与版本，客户端直接加载区块（不需要自己运行生成器） |
| `raid.snapshot` | `{tick, lastProcessedSeq, self:{x,y,vx,vy,state,seq}, players[], ai[], projectiles[]}` | 20Hz 状态同步；首包全量，后续可增量/可见性裁剪；客户端插值，自己预测纠正 |
| `raid.event` | `{eventId, tick, events:[{type, data}]}` | 可靠事件：hit/damage/death/loot/container/door/explosion/status/noise/event/phase |
| `raid.correction` | `{tick, x, y, vx, vy, reason}` | 预测误差过大时立即纠正（或放快照 self 字段） |
| `raid.end` | `{raidId, status, result}` | 服务端权威结算结果 |
| 原有 `room.state`、`pong`、`error`、`kick` 等保留 | | |

### 5.3 预测、纠正与频率

- 移动：客户端本地预测自己角色（可选），收到 `raid.snapshot` 后对比 `self.seq` 与服务端位置，平滑纠正；服务端始终权威。
- 其他实体：客户端收到快照后插值（延迟 1–2 个快照间隔），不做外推作弊空间。
- 广播：20Hz 快照；事件即时发送（可在下一 tick 合并批量发送）。
- 背压：每会话发送队列有界，队列堆积时跳过旧快照只保留最新；输入队列同理；慢客户端可踢出。
- 帧上限与字段校验：限制 payload 大小、字段类型、数值范围；解析失败不抛到全局异常处理。

### 5.4 服务端时间与序号

- 客户端 `seq` 每类指令单调递增，服务端记录最后处理值并回传 `lastProcessedSeq`。
- `clientTick` 仅用于 RTT/缓冲估算，不作为权威时间；`raid.start` 下发 `serverTime` 供客户端做时钟偏移估算（展示倒计时以服务端事件为准）。
- 所有模拟计时使用房间 `tick` 计数与配置的 `dt`，不依赖系统墙钟；墙钟只在战局开始/结束记录实际时间。

---

## 6. 反作弊与权威边界

- **输入可信度**：只接受按键/角度/目标 ID；位置、速度、血量、伤害、掉落、命中、随机数全部服务端计算。
- **指令校验清单**：存活状态、房间状态、武器槽/弹药/射速/换弹/硬直、交互距离与目标存在/状态、容器搜索/拾取合法性、背包容量/重量、撤离条件与停留时间、请求频率与 payload 限制。
- **异常检测**：记录可疑行为指标（非法帧、超频输入、越权交互、异常角度/响应），写审计日志；不直接依赖客户端日志。
- **随机与掉落**：全部服务端 RNG；存档/物品实例服务端生成 ID；`raidResult` 旧接口不再信任客户端提供的 lootItems（见 §7.3）。
- **结算幂等**：`raidId` 唯一约束 + 状态校验，防重放/重复入账。
- **回放能力**：保存 `raidSeed + configVersion + 输入日志(可选采样) + 事件摘要` 用于复现争议和调试；状态哈希用于检测模拟漂移。

---

## 7. 与现有代码的集成改造

### 7.1 WS 入口改造

```java
// Handler 只做协议入口（不写业务规则）
@Component
@RequiredArgsConstructor
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final WebSocketSessionManager sessionManager;
    private final GameCodec codec;
    private final GameRaidService gameRaidService;

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long userId = (Long) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_ID);
        if (userId == null) { closeQuietly(session); return; }
        sessionManager.touch(session);
        GameFrame frame = codec.decode(message.getPayload());
        gameRaidService.handleFrame(RoomActor.of(userId, session), frame); // 内部入队，不阻塞网络线程
    }
}
```

`GameRaidService` 负责：房间注册表/查找、入房/开局/结算编排、将帧投递到 `GameRoom` 命令队列、监听房间结束结果并调用 `GameSaveService` 持久化（事务、幂等）。

### 7.2 配置与存档

- `GameConfigService` 扩展配置表名称与校验规则，发布新版本快照；`ConfigSnapshot` 供模拟层只读访问。
- `GameSaveService` 开局读取并锁定带入装备；结算由服务端结果写入；保留现有乐观锁与逻辑删除规范。
- `GameConfigController` 保持接口，新增/扩展表名无需前端协议变更（前端按表加载）。

### 7.3 旧 `RaidResultDTO` 客户端上传路径的处理

文档中当前方案是客户端上传 `RaidResult`（含 lootItems）用于结算。改为服务端权威模拟后：

- **保留 `/api/game/save/raidResult` 仅作为过渡/单机离线兜底**（需在开启服务端模拟后关闭或加开关）；
- 正式流程：`raid.end` 由服务端生成结果并持久化，客户端只需展示，不再上传 loot；服务端校验 `raidId` 归属与状态，避免客户端伪造；
- 过渡期可在 `GameRaidService` 中加 `simulation.authority.enabled` 配置，旧路径标记废弃并在文档中更新。

### 7.4 数据库补充（最小化）

现有表已覆盖大部分；建议 `t_game_raid_log` 增加 `config_version`、`layout_hash`、`map_layout`（JSON，可选）字段用于回放/排查；长期需要"进行中战局恢复"时再加临时表/Redis（当前内存 + 结算重试队列即可）。角色 `stats` JSON 中扩展 `threatLevel` 等肉鸽难度字段，避免频繁改表。

---

## 8. 开发计划（分阶段、可独立验收）

> 估时按 1 名熟悉 Java 的开发者约算（人日），含自测；不含客户端改造与美术工作量。可按团队并行压缩。

### 阶段 0：地基与契约（约 3–5 人日）

**交付**：
- 新增 `simulation` 包骨架：`GameSimulationEngine`、`GameRoom`、`RoomScheduler`、`SimClock`、`SimEventBus`、`CommandQueue`、`RngStreams`。
- `GameCodec` 接口 + JSON 实现；`GameWebSocketHandler` 改为委托 `GameRaidService`（保持现有帧兼容）。
- 协议 DTO/VO 与 `GameTypeConstants` 扩展；`raid.start` 下发 `tickRate`/`configVersion`/`mapSeed` 字段占位。
- 房间生命周期状态机 + 单人房间创建/销毁/超时清理；配置快照读取接口。
- 模拟测试基类：固定 seed、裸房间（不启 Spring）运行 tick 的单元测试入口。

**验收**：客户端能连 `/ws/game` 完成 join → start → ping → extract → end 流程；房间不会泄漏；模拟核心能在 JUnit 中脱离 Spring 跑 1000 tick。

### 阶段 1：移动与物理（约 5–7 人日）

**交付**：
- Entity/Component/System 框架、World、SpatialHashGrid、基础 TileMap/Chunk 加载（先用静态测试地图）。
- 输入命令处理、MovementPhysicsSystem（走路/跑/蹲/跳/下落/梯子、单向平台、基础碰撞/扫掠防穿墙）、耐力/负重基础接入 StatComponent。
- `raid.snapshot` 20Hz 广播与 `raid.event` 基础事件；客户端可驱动角色移动（先不做预测也可验证）。
- 回放记录/状态哈希雏形（seed + 输入序列重放一致）。

**验收**：30Hz 下 12 个模拟实体房间稳定运行；无穿墙/抖动/浮空；同 seed+输入两次回放状态哈希一致；500 空房间 tick 调度无异常。

### 阶段 2：地图生成与配置体系（约 5–7 人日）

**交付**：
- `map_templates` / `chunks` 配置模型与校验器；`MapGenerator` 全流程：区块池/有向图拼接/端口匹配/隐藏支线/出生点/撤离点/物资点锚点；可达性/死锁校验与重试；纯整数确定性。
- 导航图（节点/边）从区块配置拼接；`GeneratedMap` + `layoutHash`；`raid.start` 下发 chunk 序列与门/撤离/坐标信息。
- 地图生成单元测试（固定 seed golden 用例、属性测试：所有生成结果可达固定撤离点、区块数在范围内、端口匹配）。

**验收**：同一 seed 生成结果完全一致；随机跑 1000 个 seed 全部通过校验器；客户端可按 `raid.start` 的 chunk 列表拼接出地图（先静态验证）。

### 阶段 3：战斗、弹道、爆炸（约 7–10 人日）

**交付**：
- 武器配置/弹药/护甲/材质配置模型；`WeaponSystem`（射速、弹匣、换弹、切枪、后坐力/散布、噪音）。
- `ProjectileSystem`（子步扫掠、重力/阻力、地形材质穿透、hitbox 部位判定、距离衰减）；`DamagePipeline` 初版（伤害/护甲/钝伤/部位/死亡）。
- 投掷物与 `ExplosionSystem`（引信、反弹、范围查询、遮挡射线、falloff、破片、击退/状态触发）。
- `raid.event`：fire/hit/damage/death/explosion、`raid.correction`；服务端权威校验（射速/弹药/冷却/距离）。
- 单元测试：弹道穿透/命中/爆炸遮挡/护甲公式；确定性回放测试。

**验收**：客户端只上报输入/开火角度即可看到服务端判定的命中与伤害；常见作弊（改射速、改弹药、客户端报坐标/伤害）无效；高速子弹不穿薄墙；隔墙爆炸不造成全额伤害；回放哈希一致。

### 阶段 4：属性引擎、词条与搜刮（约 6–8 人日）

**交付**：
- `StatEngine`：StatKey、Modifier、Provider（装备/词条/技能/状态/芯片/环境）、聚合顺序与舍入规则、缓存与 dirty 重算；为移动与战斗属性接入实时生效。
- `DamagePipeline` 完整版接入 StatEngine；状态效果系统（流血/燃烧/止痛/兴奋剂等）与叠加规则。
- 掉落表/容器生成/物品实例；`Affix` 定义、生成算法（权重、tier、冲突、互斥、子 RNG）、词条接入 StatEngine；`LootInteractionSystem`（搜索时长、拾取/丢弃、网格与重量校验、安全箱）。
- 配置表与校验：`weapons/attachments/ammo/armor/affixes/loot_tables/status_effects`。

**验收**：同一物品实例重放词条一致；词条/芯片/状态实时改变移速/伤害/后坐力等并经服务端判定生效；拾取/丢弃/容量校验完整；属性单测覆盖各 op 顺序与边界；词条配置冲突/非法引用在发布时被拦截。

### 阶段 5：AI、战局规则与结算（约 7–10 人日）

**交付**：
- `AIPerceptionSystem`（视锥/遮挡/听觉事件/记忆）+ `AiSystem` 状态机（Idle/Alerted/Combat/Flee 可扩展）+ 导航图 A* 寻路 + AI 通过统一武器/弹道系统战斗；AI 参数配置与威胁等级修正。
- `RaidFlowSystem`：战局倒计时、撤离点条件（物品/费用/等待/停留）、死亡/迷失/撤离状态、随机事件（空投/增援/封锁区）配置与调度。
- 服务端 `RaidResult` 生成；`GameRaidService` 结算事务、`raidId` 幂等、开局装备锁定、经验/统计更新、`t_game_raid_log` 记录与字段补充；旧 `raidResult` 接口废弃开关。
- 客户端可完整跑完一局单人 raid：服务端地图 → AI → 战斗 → 搜刮 → 撤离/死亡 → 服务端结算回写藏身处。

**验收**：单人全流程 E2E 通过；AI 能听声/视认/寻路/交战；结算后藏身处数据与服务端结果一致，重复提交同一 raidId 不重复入账；断线重连可恢复快照。

### 阶段 6：联机、压测与性能优化（约 5–8 人日，按需）

**交付**：
- 多人房间管理（room.join/ready/leave、匹配接入 `GameRaidService`、AI 动态填充）、玩家离开/重连/中途加入策略、可见性/裁剪与快照增量优化。
- 反作弊审计日志、异常指标、回放导出工具、房间监控指标（tick 耗时、房间数、队列深度、丢弃帧）。
- 压测：无头模拟客户端批量建房（目标 500 房间、每房 10–12 单位、20Hz 快照）、p99 tick/GC 观测。
- 若瓶颈在 Tomcat/JSON：实现 Netty 传输适配（保持 `GameCodec`/协议不变）；评估二进制编码、ZGC 与虚拟线程（当前基线已为 JDK 25 + Spring Boot 4.2.1）。

**验收**：压测达到目标并发且 tick 预算内（如 33ms tick 中逻辑 p99 < 10ms）；客户端断线重连/慢消费策略生效；协议与业务层边界可替换的集成测试通过。

### 总计与节奏

- 单人串行约 **38–55 人日**（约 8–11 周），映射到文档 MVP 阶段：
  - 阶段 0–1：MVP0/1 底座
  - 阶段 2–3：MVP1–3（地图/战斗）
  - 阶段 4：MVP2/MVP4（改装/词条/肉鸽）
  - 阶段 5：MVP1/MVP5 单人权威闭环
  - 阶段 6：MVP5/6 联机与压测
- 建议先完成阶段 0–1 再细化后续配置表，避免一次性设计全部字段；但 **StatEngine 与地图生成的数据模型应在阶段 0 评审定型**，因为它们影响后续所有配置与客户端协议。

---

## 9. 测试策略

| 类型 | 内容 |
|---|---|
| 纯逻辑单测 | 属性聚合顺序/舍入、伤害/护甲/穿透公式、词条生成规则、地图校验器、RNG 流、AABB/扫掠、爆炸遮挡 |
| 确定性测试 | 固定 seed + 输入脚本回放两次状态哈希一致；跨版本升级时回归 |
| Golden 测试 | 典型地图 seed 的区块序列/锚点快照；典型物品词条快照 |
| 属性/随机测试 | 大量 seed 地图均满足可达性/端口匹配；词条无冲突/范围合法 |
| 集成测试 | `GameRaidService` + 房间引擎 + 模拟客户端 WS 帧 E2E；结算幂等/事务 |
| 协议测试 | 非法帧/越界数值/超频输入/未知字段；慢客户端背压 |
| 压测 | 无头 bot 批量房间；观测 tick p99、内存、GC、广播吞吐；问题定位用 tick 耗时日志与回放文件 |
| 客户端契约测试 | `raid.start/snapshot/event/end` 的 JSON Schema 校验 |

---

## 10. 扩展预留清单

| 未来需求 | 已预留接口/机制 |
|---|---|
| 新武器/配件/弹种/护甲 | 配置表 + 统一 Weapon/Projectile/DamagePipeline；特殊效果 `OnHitEffectHandler`/`OnFireEffectHandler` |
| 新地图模板/区块/主题 | `map_templates`/`chunks` 配置 + `MapGenStage` 注册；生成器只依赖抽象图与端口协议 |
| 新肉鸽词条/芯片/状态 | `ModifierProvider` + `AffixDefinition` + `StatusEffect` 配置与效果注册表 |
| 新属性/公式 | `StatKey` + `StatFormulaRegistry`；公式参数配置化 |
| 新 AI 行为/地图机制 | `AiBehavior`/`PerceptionSensor`/`SquadStrategy` 接口；导航图支持动态边 |
| 爆炸/范围效果形态 | `ExplosionShape`/`ExplosionEffector` 接口；可复用弹道与遮挡 |
| 随机事件 | `RandomEventScheduler` + `random_events` 配置 + 独立 RNG 子流 |
| 新协议字段/二进制 | `GameCodec` 接口 + version 字段；快照/事件 DTO 独立于引擎内部组件 |
| Netty / 独立模拟进程 | `RoomScheduler`/`GameCodec`/`GameSimulationEngine` 接口隔离；模拟层零 Spring Web 依赖 |
| 多实例/房间路由 | `RoomRegistry`/`RoomAllocator` 抽象（当前单机内存实现） |
| 跨端共享地图/展示 | `raid.start` 下发完整 chunk 序列 + 配置版本；生成算法纯整数可复现 |
| 数据回放/排障 | `ReplayRecorder` 保存 seed/configVersion/输入日志/状态哈希 |

### 主要风险与应对

1. **范围膨胀**：先定义 `GameSimulationEngine` 最小闭环（单人移动→地图→战斗→搜刮→结算），每个系统内部留扩展点，避免同时实现全部内容。
2. **配置表碎片化**：建立统一配置发布校验与版本管理（`GameConfigService`），禁止业务代码散落常量（遵循 AGENTS.md）。
3. **性能问题提前优化**：先用 30Hz/JSON/Tomcat 跑通，压测后再决定 Netty/二进制/JDK 升级；房间线程/配置快照/编解码边界已隔离。
4. **JDK/框架基线**：已完成 JDK 25 + Spring Boot 4.2.1 升级，新模拟代码可直接使用 records、switch 表达式等现代语法；JDK 17+ 默认严格浮点，回放一致性重点统一运算顺序与 RNG 子流。
5. **客户端与旧接口兼容**：`raid.start/snapshot/event` 新帧与旧 `/api/game/save/raidResult` 过渡开关并行，避免一次性推翻现有 MVP0 流程。

---

## 11. 待确认事项

1. 服务端 tick 基线最终选 **30Hz** 还是 20/60Hz（本文按 30Hz 设计，可配置）。
2. 首个正式落地阶段是否直接做单人权威闭环（推荐），多人/Netty 推迟到阶段 6。
3. 地图区块格式与编辑器工作流（Tiled 导出 JSON → 配置表/静态文件）及导航节点是否由工具自动生成。
4. 配置表存储形态：继续沿用 `t_game_config_version` JSON 内容，还是后期拆分为静态资源文件 + 版本表。
5. 客户端本地预测程度：首版可先不做预测只插值，待手感验证后再加本地预测与纠正。
