# Berry Hunt 服务端权威模拟层架构设计与开发计划

> 状态：评审完成，分阶段实施中（阶段 0–1 已启动）
> 适用阶段：MVP0 起搭建骨架，MVP5/MVP6 完整落地
> 技术基线：Java 25 / Spring Boot 4.2.1 + PostgreSQL 15/16 + Flyway（进程内模块化）；预留 Netty 独立部署

### 评审优化记录（已定稿）

1. **时间基准（流畅优先）**：采用 **60Hz 模拟 tick + 每 3 tick 广播一次快照（20Hz）**，客户端 60Hz 渲染插值/本地预测；物理 `dt = 1.0 / 60.0` 常量，所有模拟时长以 tick 对齐，不使用 33ms 截断值。性能压测/横向扩展后置（加机器、ZGC、Netty、二进制协议）。
2. **房间调度（已定方案）**：`RoomScheduler` 使用固定数量 worker（默认 1–4 个，可配置），每个 worker 是单线程调度循环，房间按 `roomCode` 哈希固定到某个 worker，同一房间严格串行；`GameRoom` 只把出站帧放入 `OutboundQueue`，tick 结束后由调度器回调投递给会话层，tick 内零 WebSocket/Spring/DB 调用。异常房间隔离，不能拖垮同 worker 其他房间。
3. **确定性约束**：实体集合使用 `LinkedHashMap`/按实体 ID 插入顺序，禁止在 tick 内依赖 `HashMap`/`HashSet` 遍历顺序；RNG 统一 `SplitMix64` + FNV-1a 流派生；回放测试比较状态哈希。
4. **控制面/模拟面契约**：`GameWebSocketHandler` 只做解码与转发；新增 `GameCodec`、`GameRaidService` 编排房间生命周期与出站投递；`GameSimulationEngine` 不依赖 Spring Web/MyBatis/Jackson，可在 JUnit 中裸跑。
5. **配置降级**：`ConfigSnapshot` 从 `t_game_config_version` 加载并按版本固定；配置表为空时使用内置安全默认值（如移动/物理测试地图参数），不阻塞骨架联调。
6. **协议身份与命名**：客户端只使用 `*Code`（`userCode`、`roomCode`、`raidCode`、`entityCode`、`mapTemplateCode`、`targetCode`、`extractPointCode`、`itemInstanceCode` 等），**任何数据库主键 `Long id`（包括 `userId`）不得暴露给客户端**；内部服务/模拟层才使用 `id`。统一使用 `GameRaidService` / `GameCodec` / 协议常量命名。
7. **常量与枚举**：禁止魔法字符串。帧类型、房间/战局状态、实体类型、交互动作、错误码、属性 Key、词条操作（op）、词条槽位、抽卡类型等离散值统一枚举（带 wire value）；JSON 字段名等纯键名使用常量类或字段枚举集中管理；前端/后端共用 wire value 清单。
8. **协议健壮性**：非法 JSON/字段/未知类型统一回 `error` 帧且不抛出全局异常；`raid.input` 按玩家 `seq` 去重并回传最后处理序号；出站帧类型/字段名全部走枚举/常量。
9. **新增玩法预留**：肉鸽狗牌抽卡（击杀 Scav/Boss 抽取绑定属性的狗牌，含正/负面及烂梗词条）与无尽地图（大世界/持续推进/区块流式生成）在设计层预留接口，详见 §4.10 与 `design.md` 第 9 章。
10. **勘误**：“空胸”应为“空尖弹”；“剩余穿透穿透力”应为“剩余穿透力”。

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
- 以操作流畅优先：**模拟 tick 60Hz，快照每 3 tick 广播（20Hz，`snapshotEveryTicks` 可配置），客户端 60Hz 渲染插值 + 自身移动本地预测**；性能与并发规模优化后置（加机器/Netty/二进制/GC 调优）。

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
│  GameWebSocketHandler  ←只做帧解析/鉴权上下文/转发→  GameRaidService   │
│  REST Controllers: Save / Config / Trader / Raid / Admin             │
│  GameCodec ──► RoomCommandQueue                                      │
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
| WS → 房间 | `GameWebSocketHandler` 只解析帧、取鉴权上下文（内部 `userId` + 对外 `userCode`），调用 `GameRaidService`；禁止在 Handler 写业务判断（遵循 AGENTS.md） |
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
│   └── GameCodec.java              # 帧编解码接口 + JSON 实现（帧类型/字段名走枚举/常量）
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

- **房间标识**：内部 `roomId` 使用 `solo_{userId}` / `raid_{uuid}`，对外协议统一暴露 `roomCode` / `raidCode`；房间状态只在内存，单机/单实例足够；后续多实例时由 `RoomAllocator` + Redis 维护路由，接口提前预留。
- **玩家会话绑定**：内部 `userId ↔ sessionId ↔ playerEntityId`，对外协议只暴露 `userCode` / `entityCode`；断线不立即移除实体，进入 `DISCONNECTED` 状态并保留一段时间（如 30–60s）等待重连；重连发送全量快照 + 当前 tick + 最近事件序号。
- **房间清理**：`ENDED` 后异步执行结算与推送，再释放；定期扫描空房间，防止泄漏。

### 3.2 固定步长与调度

- 模拟 tick：**60Hz**（`dt = 1.0 / 60.0` 秒常量；持续时间统一以 tick 计数，避免毫秒截断漂移）。
- 调度方式（已定方案）：`RoomScheduler` 维护固定数量单线程 worker（默认 `min(4, CPU核数)`，可配置），每个 worker 串行执行分配给它的房间任务；房间按 `roomCode` 哈希固定到同一 worker，同一房间 tick 永不并发。出站帧由 `GameRoom` 写入 `OutboundQueue`，调度器在 tick 结束后通过回调投递给控制面会话层，勾选 tick 内无 WebSocket/DB/Spring 调用。
- tick 流程：

```
drain CommandQueue (输入/交互/房间指令)
  → for system in orderedSystems: system.tick(ctx, tick, dtSeconds)
  → if (tick % snapshotEveryTicks == 0) 生成快照 → broadcast (默认每 3 tick = 20Hz)
  → 若结束：生成 RaidResult → 投递业务持久化（离开 tick 线程）
```

- 防漂移：使用固定起始时间 + 纳秒级 `ScheduledExecutorService` 固定周期推进；落后时追帧但设上限，超出阈值则跳帧并标记，避免雪崩。异常房间隔离并记录日志/指标。
- JDK 25 下虚拟线程适合阻塞 I/O 并发，但**不替代房间串行 tick**；未来迁移 Netty 时，`RoomScheduler` 可替换为 `EventLoopGroup` 实现。

### 3.3 ECS-like 模型

```java
public final class SimEntity {
    private final long id; // 内部主键，不直接暴露给客户端
    private final String code; // 对外 entityCode
    private final EntityType type;
    private final Map<Class<?>, Object> components; // 或按需强类型字段，避免装箱开销
    public <T> T get(Class<T> type);
    public <T> T require(Class<T> type);
    public <T> void put(T component);
}

public interface System {
    int order();                         // 执行顺序
    void tick(RoomContext ctx, long tick, double dtSeconds);
    default void handleCommand(RoomContext ctx, GameCommand command) {}
}

public interface RoomContext {
    World world();
    ConfigSnapshot config();
    RngStreams rng();
    SimEventBus events();
    void broadcast(GameMessageType type, Object data); // 写入 OutboundQueue，tick 后投递
    void sendTo(String userCode, GameMessageType type, Object data);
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

服务端在 tick 内：校验 seq 单调性/频率 → 写 `InputComponent` → `InputSystem` 转意图（注意 `raid.input` 是状态流，客户端 60Hz 采样并按网络节流上报，不是“必须每 tick 到达”；丢失时沿用上一次输入并记录）。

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
  4. 命中后计算剩余穿透力：若可穿透则记录衰减继续飞行（同一目标不重复命中）；否则停止并产出命中数据。
- 命中结算交给 `DamagePipeline`（§4.7.1）：距离衰减、穿透后伤害衰减、部位倍率、护甲等级与防弹区域、弹种（普通/穿甲/空尖弹/亚音速）、钝伤与护甲耐久消耗。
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
  raidCode, mapTemplateCode, mapSeed, status, // 对外使用 *Code；status 为 RaidStatus 枚举
  durationSeconds,
  extractedItems, lostItems,          // 服务端由房间物品流生成
  killsAi, killsPlayer,
  expGained,                          // 由技能/经验规则计算或事件累积
  stats,                              // 存活性相关统计（可选）
  dogTagCollection,                   // 狗牌收集/收藏结果（可选）
  mapMode, configVersion, layoutHash  // 便于无尽模式/复现排查
}
```

- 结算幂等：以 `raidCode` 唯一键防重放；`GameRaidService` 在事务内扣带入装备（开局快照）、入带出物品、更新角色经验/统计、写 `t_game_raid_log`；失败重试与耐久策略必须在实现前定稿（建议同步事务成功或 pending 结果落库，避免进程崩溃丢失内存结果）。
- **开局快照**：开局时记录玩家带入装备/物品（服务端已持有存档数据，直接读并标记锁定），防止开局后篡改存档或重复带入。

### 4.10 新增玩法预留：狗牌抽卡与无尽地图

对接 `design.md` 第 9 章的新玩法方向，模拟层需要为其预留以下能力（具体数值/概率/持久化策略由配置与后续评审确定）：

**狗牌抽卡（DogTag & Draw）**

- 击杀事件 `EntityDied` 生成 `KillEvent`（含 attacker `entityCode`、victim 类型、kill `code`、地图威胁等级）；`DrawService` 监听后按配置触发抽卡：
  - 普通 Scav：概率掉落/抽取 1 张狗牌；
  - Boss：触发一次“大抽”（多抽/保底稀有/可能附带诅咒词条）；
  - 抽卡使用独立确定性 RNG 子流：`gacha.scav.{killCode}`、`gacha.boss.{killCode}`，保证回放可复现。
- 狗牌是物品实例（`ItemCategory.DOG_TAG`）并绑定词条/属性修正（`DogTagAffix`）；属性效果统一通过 `StatEngine` 的 `DogTagProvider` 注入，支持正面/负面/烂梗双刃词条；局内即时生效，带出后仅进入“狗牌墙/纪念收藏”（展示与纪念，**无永久属性成长**，永久成长由技能等独立系统负责）；叠加上限/槽位/互斥规则待词条设计阶段统一确定，暂不做赛季重置。
- 需要新增配置表：`dog_tag_pools`（抽卡池/权重/保底）、`dog_tags`/`affixes`（词条与数值范围、风味文本）；持久化狗牌实例沿用物品实例 JSONB 存储。

**无尽地图（Endless Map）**

- `MapGenerationMode` 枚举：`STANDARD`（固定 10–20 分钟、有限区块）/ `ENDLESS`（大世界/持续推进，按区块流式生成）。
- `MapGenerator` 支持按 `raidSeed + chunkIndex` 确定性生成第 N 个区块（无需一次生成全图），客户端按 `raid.start` 的初始 chunk 列表 + 后续 `raid.chunk` 事件动态加载；服务端维护活动窗口并回收远处区块/实体，避免内存无限增长。
- 难度/威胁等级随推进距离/区块序号上升；Boss/高价值区块按距离节奏刷新；撤离点/检查点按配置周期或条件出现（支持玩家选择继续深入或撤离）。
- `raid.start` 增加 `mapMode`、`protocolVersion`、`chunkIndexBase`；`raid.chunk` 增量下发区块与导航图/锚点；`layoutHash` 计算需覆盖已生成区块序列。
- 相关数据结构、寻路导航图、掉落/抽卡 RNG 流、客户端区块缓存与实体回收在大地图模式下必须保持确定性、可重放与可断线重连。

---

## 5. 网络与协议设计

### 5.1 编码与传输抽象

- 沿用 `{type, data}` envelope 与 `WebSocketSessionManager` 心跳/鉴权；`GameCodec` 接口封装 JSON（首版）与后续二进制（MessagePack/Protobuf）切换。
- `GameWebSocketHandler` 只做：解析帧、取鉴权上下文（内部 `userId` + 对外 `userCode`）、调用 `GameRaidService.handleFrame(userCode, frame)`；发送走 `GameStateBroadcaster`（封装 sessionManager）。业务校验全部在 Service/模拟层。
- 首版走现有 Tomcat WebSocket（JSON）足够；如果达到阈值再按文档迁移 Netty（实现相同 `GameCodec` + `RoomScheduler` 适配层）。

### 5.2 关键帧（在原有清单基础上补全）

**客户端 → 服务端**（协议字段统一 `*Code`，禁止 `userId`/主键 id）

| 类型 | data | 频率/说明 |
|---|---|---|
| `ping` | `{}` | 心跳 |
| `room.join` | `{mapTemplateCode?, mapMode?, mode, presetLoadoutCode?}` | 进入单人/房间；服务端创建房间并锁定带入 |
| `room.ready` / `room.leave` | 见文档 | 联机预留 |
| `raid.input` | `{seq, keys, mouseAngle, mouseButtons}` | 客户端 60Hz 采样、按网络节流上报（建议 30–60Hz 或变化时）；服务端按 seq 去重/防重放 |
| `raid.fire` | `{seq, weaponSlot, aimAngle}` | 开火意图；服务端计算散布/后坐力/命中 |
| `raid.reload` | `{seq, weaponSlot}` | 换弹意图 |
| `raid.switch` | `{seq, slot}` | 切枪/切快捷栏 |
| `raid.useItem` | `{seq, slot, targetCode?}` | 使用医疗/食物/投掷物 |
| `raid.interact` | `{seq, targetCode, action}` | open/close/loot/search/pickup/drop/unlock 等（action 为枚举） |
| `raid.extract` | `{seq, extractPointCode}` | 请求撤离；服务端验证条件 |
| `raid.ack` | `{lastEventCode}` | 可选，用于可靠事件确认/清理 |

**服务端 → 客户端**

| 类型 | data | 说明 |
|---|---|---|
| `raid.start` | `{protocolVersion, roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, layoutHash, chunks[], doors[], spawn, extractPoints[], configVersion, startTick, tickRate, snapshotEveryTicks, durationSeconds, serverTime}` | 开局下发地图布局与版本，客户端直接加载区块（不需要自己运行生成器） |
| `raid.chunk` | `{chunkIndex, chunk:{...}}` | 无尽/大地图模式增量下发区块数据（事件或独立帧） |
| `raid.snapshot` | `{tick, serverTime, players:[{entityCode, userCode, x, y, vx, vy, state, seq}], ai[], projectiles[]}` | 20Hz 状态同步（60Hz 模拟每 3 tick）；首包全量，后续可增量/可见性裁剪；客户端插值，自己预测纠正 |
| `raid.event` | `{eventCode, tick, events:[{type, data}]}` | 可靠事件：hit/damage/death/loot/container/door/explosion/status/noise/dogTag/draw/phase |
| `raid.correction` | `{tick, x, y, vx, vy, reason}` | 预测误差过大时立即纠正（或放快照 self 字段） |
| `raid.end` | `{raidCode, status, result}` | 服务端权威结算结果 |
| `room.state` | `{roomCode, status, players:[{userCode, entityCode, ready}]}` | 房间状态 |
| `pong` / `error` / `kick` 保留 | | `error` 使用枚举错误码 |

### 5.3 预测、纠正与频率

- 移动：客户端本地预测自己角色（可选），收到 `raid.snapshot` 后对比 `self.seq` 与服务端位置，平滑纠正；服务端始终权威。
- 其他实体：客户端收到快照后插值（延迟 1–2 个快照间隔），不做外推作弊空间。
- 广播：20Hz 快照（每 3 tick）；事件即时发送（可在下一 tick 合并批量发送）。
- 背压：每会话发送队列有界，队列堆积时跳过旧快照只保留最新；输入队列同理；慢客户端可踢出。
- 帧上限与字段校验：限制 payload 大小、字段类型、数值范围；解析失败不抛到全局异常处理。

### 5.4 服务端时间与序号

- 客户端**每玩家单一单调递增 `seq`**（所有输入/交互指令共享），服务端只接受更大的 seq、重复/回退忽略，快照与事件回传 `seq` 供预测纠正。
- `clientTick` 仅用于 RTT/缓冲估算，不作为权威时间；`raid.start` 与 `raid.snapshot` 下发 `serverTime` 供客户端做时钟偏移估算（展示倒计时以服务端事件为准）。
- 所有模拟计时使用房间 `tick` 计数与 `dtSeconds = 1.0 / tickRate`，不依赖系统墙钟；墙钟只在战局开始/结束记录实际时间。

### 5.5 身份标识、枚举与常量规范

- **客户端标识只用 `*Code`**：`userCode`（UUID）、`entityCode`、`roomCode`、`raidCode`、`mapTemplateCode`、`targetCode`、`extractPointCode`、`itemInstanceCode`、`containerCode`、`eventCode` 等；**禁止在任何客户端帧/DTO/VO 中出现数据库主键 `Long id` 或内部 `userId`**。内部到对外通过 MapStruct/协议转换层完成。
- **枚举优先**：帧类型 `GameMessageType`、房间状态 `RoomState`、战局状态 `RaidStatus`、实体类型 `EntityType`、交互动作 `InteractAction`、错误码 `GameErrorCode`、属性 Key `StatKey`、修正操作 `ModifierOp`、词条槽位 `AffixSlot`、抽卡池类型 `DrawPoolType`、地图模式 `MapGenerationMode` 等全部枚举化；枚举携带稳定 wire value（字符串/整数），序列化/反序列化集中处理，禁止在业务代码散落裸字符串。
- **字段名/默认值常量**：JSON 字段名放协议常量类或字段枚举（如 `GameFields`），默认值/阈值放配置/模块常量，禁止魔法数字与魔法字符串。
- **协议版本**：帧 envelope 保留 `type` + `data`，`raid.start` 带 `protocolVersion`；新增/修改帧字段走版本兼容策略。
- 所有帧类型/字段名/枚举 wire value 需在契约测试中断言，防止前后端漂移。

---

## 6. 反作弊与权威边界

- **输入可信度**：只接受按键/角度/目标 ID；位置、速度、血量、伤害、掉落、命中、随机数全部服务端计算。
- **指令校验清单**：存活状态、房间状态、武器槽/弹药/射速/换弹/硬直、交互距离与目标存在/状态、容器搜索/拾取合法性、背包容量/重量、撤离条件与停留时间、请求频率与 payload 限制。
- **异常检测**：记录可疑行为指标（非法帧、超频输入、越权交互、异常角度/响应），写审计日志；不直接依赖客户端日志。
- **随机与掉落**：全部服务端 RNG；存档/物品实例服务端生成 ID；`raidResult` 旧接口不再信任客户端提供的 lootItems（见 §7.3）。
- **结算幂等**：`raidCode` 唯一约束 + 状态校验，防重放/重复入账。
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
        String userCode = (String) session.getAttributes().get(WsHandshakeInterceptor.ATTR_USER_CODE);
        if (userId == null || userCode == null) { closeQuietly(session); return; }
        sessionManager.touch(session);
        GameFrame frame = codec.decode(message.getPayload());
        // 帧类型/字段名均来自枚举/常量；非法帧由 Service 统一回 error 帧
        gameRaidService.handleFrame(userId, userCode, session.getId(), frame);
    }
}
```

`GameRaidService` 负责：房间注册表/查找、入房/开局/结算编排、将帧投递到 `GameRoom` 命令队列、监听房间结束结果并调用 `GameSaveService` 持久化（事务、幂等）；对外只使用 `userCode`/`*Code`，内部才使用 `userId`。所有帧类型、状态、动作、字段名使用枚举/常量（wire value 固定），禁止魔法字符串。

### 7.2 配置与存档

- `GameConfigService` 扩展配置表名称与校验规则，发布新版本快照；`ConfigSnapshot` 供模拟层只读访问。
- `GameSaveService` 开局读取并锁定带入装备；结算由服务端结果写入；保留现有乐观锁与逻辑删除规范。
- `GameConfigController` 保持接口，新增/扩展表名无需前端协议变更（前端按表加载）。

### 7.3 旧 `RaidResultDTO` 客户端上传路径的处理

文档中当前方案是客户端上传 `RaidResult`（含 lootItems）用于结算。改为服务端权威模拟后：

- **保留 `/api/game/save/raidResult` 仅作为过渡/单机离线兜底**（需在开启服务端模拟后关闭或加开关）；
- 正式流程：`raid.end` 由服务端生成结果并持久化，客户端只需展示，不再上传 loot；服务端校验 `raidCode` 归属与状态，避免客户端伪造；
- 过渡期可在 `GameRaidService` 中加 `simulation.authority.enabled` 配置，旧路径标记废弃并在文档中更新。

### 7.4 数据库补充（最小化）

现有表已覆盖大部分；建议通过 Flyway V2 给 `t_game_raid_log` 增加 `config_version`、`layout_hash`、`map_layout`（JSONB，可选）、`map_mode`、`raid_code`/状态映射，用于回放/无尽模式排查；狗牌与物品实例随存档/战局日志 JSONB 持久化（带出狗牌只作纪念收藏，不参与永久属性成长），后续需要独立查询时再拆表。长期需要"进行中战局恢复"时再加临时表/Redis；MVP 阶段需明确结算幂等失败重试策略（建议同步事务成功后再释放房间，或落 pending 结果记录）。角色 `stats` JSON 中扩展 `threatLevel`、狗牌收藏等字段，避免频繁改表。

---

## 8. 开发计划（服务端 / 客户端双轨）

> 总体原则：**可玩流畅度优先、功能上限顶格设计**（60Hz 模拟、20Hz 快照、客户端预测 + 插值、狗牌抽卡/无尽地图预留）；性能压测、Netty、二进制协议与横向扩展后置。服务端与客户端按里程碑对齐，每个里程碑以可联调验收为准，估时按 1 名全栈开发者人日粗估，可并行压缩。

### 8.0 双轨里程碑总览

| 里程碑 | 服务端重点 | 客户端重点 | 联调验收 |
|---|---|---|---|
| **M0 协议底座** | `GameCodec`、`GameRaidService`、房间生命周期、心跳/错误帧/seq | `NetworkManager` 真实 WS 连接、重连/心跳、协议类型定义 | 连接 → join → start → ping → 断开 |
| **M1 移动闭环** | 60Hz 移动物理、单向平台/梯子、20Hz 快照、状态哈希 | 60Hz 输入采集、本地预测 + 服务端纠正、其他实体插值 | 角色稳定移动/跳跃/碰撞无穿墙 |
| **M2 战斗闭环** | 武器开火、弹道穿透、爆炸、伤害/死亡、事件 | 武器/弹药 HUD、射击表现、命中/伤害事件、后坐力表现 | 客户端只报意图，服务端判定命中 |
| **M3 地图与探索** | 标准地图生成 + 无尽地图流式区块、锚点/导航图 | 区块加载/拼接/镜头、撤离点/容器渲染、`raid.chunk` 处理 | 同 seed 布局一致；无尽推进不卡顿 |
| **M4 搜刮与词条** | 容器/掉落、物品实例、StatEngine、词条/狗牌抽卡（含烂梗词条） | 背包/搜刮 UI、属性面板/词条提示、狗牌抽卡动画与收藏 UI | 属性/词条/狗牌实时生效且可重放 |
| **M5 战局闭环** | AI 感知/行为/寻路、撤离/结算、持久化与幂等 | AI/敌我表现、撤离/死亡/结算界面、存档刷新、断线重连 | 单人完整搜打撤 E2E 通过 |
| **M6 联机与优化** | 多人房间/匹配、监控、压测、Netty/二进制按需 | 联机 UI/队伍、视觉/网络优化 | 多人同房 + 目标并发压测通过 |

### 8.1 服务端轨开发计划

#### S0：地基与协议（3–5 人日）

- `simulation` 核心骨架：`GameSimulationEngine`、`GameRoom`、`RoomScheduler`（worker 分片单线程）、`SimClock`/`SimulationSettings`、`CommandQueue`、`OutboundQueue`、`SimEventBus`、`RngStreams`（SplitMix64 + FNV-1a）。
- 协议：`GameCodec` 接口 + JSON 实现（Jackson 3）、帧类型/字段枚举或常量、`GameFrameType` wire value 契约；`raid.start/snapshot/event/end/error` 基础 DTO。
- 控制面：`GameWebSocketHandler` 只做解码/转发；`GameRaidService` 负责建房间、入队、出站投递、断线清理；`ConfigSnapshot` 从 `GameConfigService` 加载并固定在房间。
- 测试：裸房间（不启动 Spring）跑 tick 的测试基类；固定 seed 回放/状态哈希雏形；非法帧/未入房/未知类型 → `error` 帧。

**验收**：客户端可完成 join → start → ping → extract → end；房间不泄漏；`mvn test` 与本地 PG 启动正常。

#### S1：移动物理与快照（5–7 人日）

- `World`/`SimEntity`（内部 `id` + 对外 `entityCode`）/`System`/`SystemRegistry`；`TileMap` 静态测试地图（碰撞层/单向平台/梯子/门预留）。
- `InputSystem`（seq 去重、按键位掩码、跳跃边沿、角度有限性校验）、`MovementPhysicsSystem`（走/跑/蹲/跳/下落/爬梯、子步扫掠防穿墙、姿态）。
- `SnapshotSystem`：60Hz tick、每 3 tick 生成 20Hz `raid.snapshot`；稳定排序玩家/实体；出站队列线程安全。
- 测试：移动/碰撞/单向平台/爬梯/跳跃用例；同 seed + 同输入两次回放状态哈希一致；队列溢出/seq 回退测试。

**验收**：60Hz 下单房间 12 单位稳定运行；无穿墙/抖动/浮空；回放哈希一致。

#### S2：战斗、弹道与爆炸（7–10 人日）

- 配置模型：武器/弹药/护甲/材质/部位/爆炸参数；`WeaponSystem`（射速、弹匣、换弹、切枪、后坐力/散布、噪音、近战）；`ProjectileSystem`（子步扫掠、重力/阻力、材质穿透、hitbox 部位）；`DamagePipeline` 初版（距离衰减/护甲/钝伤/死亡）；`ExplosionSystem`（引信、反弹、遮挡采样、falloff、破片、击退/状态）。
- 事件枚举：fire/hit/damage/death/explosion/projectile_impact；服务端校验射速/弹药/硬直/距离/视线；`OnHitEffectHandler`/`OnFireEffectHandler` 扩展点。
- 测试：穿透/遮挡/部位/护甲公式单测；高速子弹不穿薄墙；隔墙爆炸减伤；回放哈希。

**验收**：客户端只报输入/开火角度即可看到服务端判定结果；常见作弊无效。

#### S3：地图生成（标准 + 无尽）（6–9 人日）

- 配置：`map_templates`/`chunks`（端口、碰撞层、锚点、导航图）；`MapGenerator` 标准模式：区块池 + 有向图拼接 + 端口匹配 + 隐藏支线 + 可达性/死锁校验 + 安全模板兜底 + `layoutHash`。
- 无尽模式：`MapGenerationMode.ENDLESS`，按 `raidSeed + chunkIndex` 确定性流式生成；活动窗口回收、难度/威胁递增、Boss/检查点/撤离点节奏；`raid.chunk` 增量协议。
- 导航图拼接；`raid.start` 下发初始 chunk 列表/锚点/门/撤离点；`layoutVersion`/哈希稳定。
- 测试：1000 seed 可达性/端口匹配；固定 seed golden；无尽模式区块序号重放一致。

**验收**：同 seed 布局一致；客户端按 chunk 列表拼接地图；无尽推进区块可回收且重连可恢复。

#### S4：搜刮、属性、词条与狗牌抽卡（8–11 人日）

- 容器/掉落表/物品实例（服务端分配 `itemInstanceCode`，物品实例 JSONB 持久化）；搜索耗时、拾取/丢弃、网格/重量、安全箱校验；掉落/抽卡 RNG 子流。
- `StatEngine`：`StatKey`/`ModifierOp`/`Modifier`/Provider（装备/词条/技能/状态/芯片/环境/狗牌）；确定性排序、条件修正、舍入规则、脏标记重算、`DamagePipeline` 接入。
- 词条系统：`AffixDefinition`/`AffixSlot`、tier/权重/互斥/冲突组/等级缩放；正/负面/烂梗双刃词条配置化；测试覆盖。
- 狗牌抽卡：击杀事件监听 → `DrawService`（Scav 普通抽 / Boss 大抽）→ 狗牌实例绑定词条 → `StatEngine` 实时叠加；局内/带出收藏规则配置化。
- 配置：`weapons/attachments/ammo/armor/affixes/loot_tables/status_effects/dog_tags/draw_pools`；发布校验器。

**验收**：同一物品实例/击杀抽卡重放一致；词条/狗牌实时影响属性；拾取/容量/安全箱校验完整；配置非法引用发布时被拦截。

#### S5：AI、战局规则与结算（8–11 人日）

- `AIPerceptionSystem`（视锥/遮挡/听觉噪声/记忆）+ `AiSystem` 状态机（Idle/Alerted/Combat/Flee 可扩展）+ 导航图 A* 寻路 + 统一武器/弹道战斗；AI 参数与威胁等级修正；小队协同接口。
- `RaidFlowSystem`：计时、撤离条件（物品/费用/等待/停留）、无尽模式检查点/深潜难度、死亡/迷失/撤离状态、随机事件（空投/增援/封锁区）。
- 服务端 `RaidResult` 生成；`GameRaidService` 结算事务、`raidCode` 幂等、开局装备锁定、经验/统计/物品更新、`t_game_raid_log` 及 V2 Flyway 补充字段；旧客户端上传路径开关关闭；结算失败重试/持久化策略落地。
- 测试：AI 听声/视认/寻路/交战；结算幂等/事务；断线重连恢复快照；单人 E2E。

**验收**：单人可完整跑通：服务端地图 → 战斗/搜刮/狗牌 → 撤离/死亡 → 服务端结算回写藏身处。

#### S6：联机、压测与性能优化（5–8 人日，按需）

- 多人房间管理（room.join/ready/leave、匹配、AI 动态填充）、多端会话/重连、可见性裁剪/快照增量、反作弊审计与监控指标。
- 无头 bot 压测（目标 500 房间、每房 10–12 单位、20Hz 快照）；p99 tick/GC/带宽观测；如瓶颈在 Tomcat/JSON 再做 Netty/二进制适配（协议不变）。

**验收**：目标并发达到且 tick 预算内；慢客户端背压/重连生效；协议与业务层可替换测试通过。

### 8.2 客户端轨开发计划

#### C0：网络接入与协议壳（2–4 人日）

- `NetworkManager` 完成真实 WS 连接（token 鉴权、心跳 ping/pong、自动重连、RTT/时钟偏移估算、离线/错误提示）；移除仅打印 warning 的占位实现。
- 新增协议 TypeScript 类型/枚举（与后端 wire value 对齐，含 `userCode`/`entityCode`/`roomCode`/`raidCode` 等 `*Code` 字段），封装 `raid.start/snapshot/event/end/error` 分发。
- 测试/调试：连接本地后端完成 join → start → extract → end；协议字段契约测试。

#### C1：输入、预测与插值（5–7 人日）

- `InputManager` 60Hz 采样、按键位掩码/鼠标角度、按节流上报 `raid.input`（含全局 seq）；输入与 UI/背包状态隔离。
- 本地角色移动预测（与服务端同一物理参数/配置），收到 `raid.snapshot` 按 `seq` 对账平滑纠正；其他玩家/AI/投射物按快照插值（延迟 1–2 个快照间隔）。
- 静态测试地图渲染、镜头跟随、调试碰撞盒/坐标显示；断线/延迟模拟测试。

#### C2：地图与场景渲染（4–6 人日）

- 按 `raid.start` 的 chunk 序列加载 Tilemap 资源并拼接；支持标准地图与无尽地图增量 `raid.chunk`、区块卸载/缓存、远景/视差。
- 撤离点、容器、门、场景交互点、小地图/地图信息展示；`layoutHash`/`configVersion` 校验失败提示。

#### C3：战斗表现与事件特效（5–8 人日）

- 武器/弹药/换弹 HUD、准星、后坐力/散布视觉、弹道轨迹、命中/伤害数字、护甲/部位反馈、死亡表现、爆炸/破片/范围效果、噪音提示。
- 消费 `raid.event` 可靠事件（去重/按序）；自身开火本地即时表现 + 服务端判定结果纠正；音效/3D 定位（左右声道/衰减）接入。

#### C4：搜刮、背包、属性与狗牌 UI（5–8 人日）

- 容器搜索交互/进度、物品拾取/丢弃/移动、网格/重量/安全箱 UI；库存与地面/尸体容器同步。
- 藏身处/局内属性面板：展示 `StatEngine` 结果、装备/词条提示与对比；展示正/负面/烂梗词条风味文本。
- 狗牌抽卡表现：击杀 Scav 普通抽、Boss 大抽动画/稀有度/词条揭示/收藏/叠加效果展示；与 `raid.event` 同步。

#### C5：AI 表现、战局与结算（4–6 人日）

- AI 敌人动画/状态表现（仅渲染服务端状态）、受击/死亡/掉落；撤离点条件提示/倒计时/交互进度。
- `raid.end` 结算面板（撤离/死亡/迷失、带出/丢失物品、经验、狗牌收藏）；藏身处数据刷新；断线重连恢复 UI 状态。

#### C6：无尽模式、内容与性能（5–10 人日，按需）

- 无尽地图持续推进的镜头/区块/事件/Boss 节奏与检查点/撤离选择；更多词条/烂梗文本/抽卡内容接入配置表。
- 客户端性能：对象池/图集/音频、实体数量裁剪、低端设备配置；多人队伍/匹配 UI（与 S6 对齐）。

### 8.3 双轨依赖与节奏

- **强依赖**：C0 ↔ S0、C1 ↔ S1、C2/S3 ↔ 地图协议、C3 ↔ S2、C4 ↔ S4、C5 ↔ S5、C6 ↔ S6。
- 建议按垂直切片推进：**M0 → M1 → M2 → M4 最小闭环（固定测试地图 + 搜刮/词条/狗牌）→ M3 地图扩展 → M5 完整战局 → M6 联机**；无尽地图可以在标准地图生成器稳定后逐步接入，不阻塞核心移动/战斗验证。
- 服务端预估合计约 **44–60 人日**；客户端约 **25–43 人日**；单人全栈可按 MVP 切片逐步交付，避免一次性实现全部内容。
- 顶格设计、后置优化：先保证 60Hz 模拟/20Hz 快照/预测插值的操作手感与完整玩法；并发与成本优化在 M6 压测后按数据决定（加机器、ZGC、Netty、二进制协议）。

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
| 新肉鸽词条/芯片/状态/狗牌 | `ModifierProvider` + `AffixDefinition` + `DogTagProvider` + `StatusEffect` 配置与效果注册表 |
| 狗牌抽卡/烂梗词条 | `DrawService` + 独立 RNG 子流（Scav 普通抽/Boss 大抽）+ `draw_pools`/`affixes` 配置；风味文本与正负效果数据驱动 |
| 无尽地图/大世界 | `MapGenerationMode.ENDLESS` + `raidSeed + chunkIndex` 流式 `MapGenerator` + `raid.chunk` 增量下发 + 活动窗口回收 |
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
3. **性能后置、手感优先**：先以 60Hz 模拟/20Hz 快照/预测插值跑通并打磨流畅度，压测后再决定 Netty/二进制/横向扩展；房间线程/配置快照/编解码边界已隔离。
4. **JDK/框架基线**：已完成 JDK 25 + Spring Boot 4.2.1 升级，新模拟代码可直接使用 records、switch 表达式等现代语法；JDK 17+ 默认严格浮点，回放一致性重点统一运算顺序与 RNG 子流。
5. **客户端与旧接口兼容**：`raid.start/snapshot/event` 新帧与旧 `/api/game/save/raidResult` 过渡开关并行，避免一次性推翻现有 MVP0 流程。

---

## 11. 已定决策与后续亮点

1. **帧率与快照**：60Hz 模拟 tick + 每 3 tick 广播 20Hz 快照；客户端 60Hz 渲染插值 + 自身移动本地预测/纠正。性能压测、Netty、二进制协议、横向扩展后置（可加机器/优化）。
2. **调度模型**：固定 worker 分片、单线程串行房间、房间按 `roomCode` 固定到 worker；细节由实现方决定并在代码中固化。
3. **首个落地目标**：先做单人权威闭环（移动/战斗/搜刮/狗牌/结算），多人/Netty 推迟到后续阶段；按双轨里程碑 M0–M6 推进。
4. **地图区块格式**：Tiled 导出 JSON → 配置表/静态资源；导航节点由工具生成 + 校验器检查；客户端按 `raid.start` 区块列表拼接，不运行生成器。
5. **配置表存储**：继续沿用 `t_game_config_version` JSONB + 版本快照；后续若文件变大/需 CI 管理再拆分为静态资源文件 + 版本表。
6. **客户端预测**：从 M1 起对自身移动做本地预测 + 服务端 `seq` 对账纠正；其他实体按 20Hz 快照插值。
7. **玩法新方向（已定方向，数值/节奏待细化）**：击杀 Scav 抽狗牌（普通抽）、击杀 Boss 大抽；狗牌绑定正/负面/烂梗词条并通过 StatEngine 局内叠加；带出后仅作纪念收藏（无永久属性成长）；叠加上限等词条设计阶段统一确定，暂不做赛季重置；支持大世界/无尽地图流式区块与难度递增；详见 `design.md` §9。
