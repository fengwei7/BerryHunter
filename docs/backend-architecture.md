# Berry Hunt 后端技术架构设计文档

## 1. 现有后端架构分析

### 1.1 技术栈（已升级）

| 技术 | 版本 | 用途 |
|------|------|------|
| Java | 25 (LTS) | 运行时 / 编译基线 |
| Spring Boot | 4.2.1 | 基础框架（Jakarta EE 11） |
| MyBatis-Plus | 3.5.19（Boot 4 starter） | ORM + 分页 + 逻辑删除 |
| Sa-Token | 1.46.0（Boot 4 starter） | 认证/鉴权/会话管理 |
| Druid | 1.2.28（Boot 4 starter） | 连接池 + 监控 |
| PostgreSQL | 15/16 | 主数据库 |
| Flyway | 12.x（Boot 管理） | 数据库 schema 迁移 |
| Spring WebSocket | starter-websocket | 实时通信（游戏战局 / 通用 WS 基础设施） |
| MapStruct | 1.6.3 | DTO/VO 转换 |
| Jackson | 3.x | JSON 序列化（`tools.jackson.databind.*`） |
| Fastjson2 | 2.0.65 | 工具类 JSON 处理 |
| Hutool | 5.8.48 | 工具库 |
| Lombok | — | 代码简化 |

> 已移除文件上传模块与聊天业务模块；通用 WebSocket 能力保留在 `common/infra/ws/`（`WebSocketSessionManager`、`WsEnvelope`、`WsHandshakeInterceptor` 等）。数据库统一为 PostgreSQL，JSON 字段使用 `JSONB` + `JsonbTypeHandler`。

### 1.2 现有架构特点

- **分层清晰**：Controller → Service → Repository（MyBatis-Plus Mapper）
- **统一返回**：`Result<T>` {code, message, data, timestamp}
- **异常体系**：`BusinessException` + `ErrorCode` 接口 + `GlobalExceptionHandler`
- **RBAC 权限**：用户-角色-权限三表 + `StpInterfaceImpl` 实现 Sa-Token 数据源
- **逻辑删除**：`BaseEntity` 自带 `@TableLogic deleted`
- **乐观锁**：`BaseEntity` 自带 `@Version version`
- **自动填充**：`createTime/updateTime/createBy/updateBy` 由 MyBatis-Plus MetaObjectHandler 自动填充
- **WebSocket 实现**：基于 Spring `TextWebSocketHandler` + `HandshakeInterceptor`，走 Tomcat 8080 端口

### 1.3 现有 WS 基础设施（可复用）

```
common/infra/ws/
├── WebSocketSessionManager.java   // 会话注册表：userId → sessions（支持多端）
├── WsEnvelope.java                // 帧格式：{type, data}
├── WsHandshakeInterceptor.java    // 通用握手鉴权：token 查询参数 + Sa-Token 校验
├── WsTypeConstants.java           // 通用帧类型常量
└── KickPayload.java               // 踢下线负载
modules/game/websocket/
├── GameWebSocketHandler.java      // 战局帧分发（MVP0/1 骨架）
└── GameTypeConstants.java         // 游戏帧类型常量
```

> **核心复用点**：`WebSocketSessionManager`、`WsEnvelope`、`HandshakeInterceptor` 的鉴权模式、空闲清理机制，全部可直接迁移到游戏 WS 模块。

---

## 2. 聊天模块改造方案（历史记录：chat → ws 通用模块）

> **现状说明**：聊天业务模块与文件上传模块已清理，通用 WS 基础设施已落地到 `common/infra/ws/`，`/ws/game` 由 `GameWebSocketHandler` 承载。本节保留为改造背景与设计参考，实际结构以 §1.3 为准。

### 2.1 改造原则

- **不删除代码**：聊天功能代码保留，但模块名和包名重构为通用 ws 基础设施
- **抽离通用组件**：把与聊天业务无关的 WS 基础能力下沉到 `common/infra/ws/`
- **游戏 WS 独立**：游戏实时通信不走 `/ws/chat`，走 `/ws/game`，但共用同一套会话管理

### 2.2 目录重构

```
backend/src/main/java/com/berry/backend/
├── common/infra/ws/                 // 新增：通用 WS 基础设施（原 chat/websocket 下沉）
│   ├── WsEnvelope.java              // 从 chat 迁移，保持 {type, data}
│   ├── WsTypeConstants.java         // 提取公共类型（ping/pong/error/kick），游戏类型放 game 模块
│   ├── WebSocketSessionManager.java // 从 chat 迁移，会话注册表
│   ├── WsHandshakeInterceptor.java  // 通用握手拦截器（替换 ChatHandshakeInterceptor）
│   └── WsHeartbeatScheduler.java    // 心跳调度（原 evictIdle + 新增主动 ping）
│
├── modules/
│   ├── chat/                        // 保留聊天业务代码
│   │   ├── websocket/
│   │   │   ├── ChatWebSocketHandler.java    // 注入通用 SessionManager
│   │   │   └── ChatTypeConstants.java       // 聊天专属类型常量
│   │   └── ...
│   │
│   └── game/                        // 新增：游戏模块
│       ├── websocket/
│       │   ├── GameWebSocketHandler.java    // 战局帧分发
│       │   └── GameTypeConstants.java       // 游戏专属帧类型
│       ├── controller/              // REST API
│       ├── service/                 // 业务逻辑
│       ├── repository/              // MyBatis-Plus Mapper
│       ├── entity/                  // 数据库实体
│       ├── dto/                     // 入参 DTO
│       ├── vo/                      // 出参 VO
│       └── exception/
│           └── GameErrorCode.java   // 游戏模块错误码枚举
```

### 2.3 通用 WS 基础设施改造细节

#### WsHandshakeInterceptor（通用化）

```java
@Component
public class WsHandshakeInterceptor implements HandshakeInterceptor {
    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_PATH = "wsPath"; // 区分 /ws/chat vs /ws/game

    @Override
    public boolean beforeHandshake(...) {
        String token = ((ServletServerHttpRequest) request).getServletRequest().getParameter("token");
        Object loginId = token != null ? StpUtil.getLoginIdByToken(token) : null;
        if (loginId == null) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(ATTR_USER_ID, Long.valueOf(loginId.toString()));
        attributes.put(ATTR_PATH, ((ServletServerHttpRequest) request).getServletRequest().getRequestURI());
        return true;
    }
}
```

#### WebSocketConfig（多 Handler 注册）

```java
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {
    private final ChatWebSocketHandler chatHandler;
    private final GameWebSocketHandler gameHandler;
    private final WsHandshakeInterceptor handshakeInterceptor;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatHandler, "/ws/chat")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOrigins("*");
        registry.addHandler(gameHandler, "/ws/game")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOrigins("*");
    }
}
```

> SaTokenConfig 中 `/ws/chat` 放行改为 `/ws/**` 放行，由握手拦截器统一鉴权。

---

## 3. 新增游戏模块目录结构

```
modules/game/
├── GameModuleConfig.java            // 模块配置（如开启/关闭游戏模块）
│
├── controller/
│   ├── GameSaveController.java      // 存档接口
│   ├── GameConfigController.java    // 配置表接口
│   ├── GameTraderController.java    // 商人接口
│   └── GameRaidController.java      // 战局接口（匹配、房间管理）
│
├── service/
│   ├── GameSaveService.java         // 存档读写、乐观锁冲突处理
│   ├── GameConfigService.java       // 配置表版本管理、热更新
│   ├── GameTraderService.java       // 商人商品、任务、交易
│   ├── GameRaidService.java         // 战局创建、匹配、结算
│   └── GameItemService.java         // 物品生成、容器内容
│
├── repository/
│   ├── PlayerHideoutMapper.java
│   ├── PlayerCharacterMapper.java
│   ├── RaidLogMapper.java
│   ├── TraderGoodsMapper.java
│   ├── TraderQuestMapper.java
│   └── PlayerQuestProgressMapper.java
│
├── entity/
│   ├── PlayerHideout.java           // 藏身处存档
│   ├── PlayerCharacter.java         // 角色属性
│   ├── RaidLog.java                 // 战局日志
│   ├── TraderGoods.java             // 商人商品（每日刷新）
│   ├── TraderQuest.java             // 商人任务定义
│   └── PlayerQuestProgress.java     // 玩家任务进度
│
├── dto/
│   ├── SyncHideoutDTO.java
│   ├── RaidResultDTO.java
│   └── CompleteQuestDTO.java
│
├── vo/
│   ├── HideoutVO.java
│   ├── TraderGoodsVO.java
│   └── QuestVO.java
│
├── websocket/
│   ├── GameWebSocketHandler.java    // 战局 WS 入口
│   ├── GameTypeConstants.java       // 游戏帧类型
│   ├── GameRoomManager.java         // 房间管理（单/多人）
│   ├── GameRoom.java                // 房间实体（内存中）
│   └── GameStateBroadcaster.java    // 状态广播器
│
└── exception/
    └── GameErrorCode.java           // 游戏业务错误码
```

---

## 4. 数据库表设计（新增）

与现有 `BaseEntity` 风格一致，含 `id`（ASSIGN_ID）、`createTime`、`updateTime`、`createBy`、`updateBy`、`version`、`deleted`。

### 4.1 玩家藏身处存档

```sql
CREATE TABLE t_game_hideout (
    id BIGINT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE COMMENT '关联 t_sys_user.id',
    rubles BIGINT DEFAULT 0 COMMENT '卢布',
    hideout_level INT DEFAULT 1 COMMENT '藏身处整体等级',
    facility_levels JSON COMMENT '各设施等级 {"workbench":2, "stash":3}',
    safe_box_size INT DEFAULT 1 COMMENT '保险箱尺寸（格子数）',
    stash_items JSON COMMENT '仓库物品 [{id, itemId, x, y, rotation}]',
    loadout_presets JSON COMMENT '装备预设 [{id, name, items: [...]}]',
    version INT DEFAULT 1 COMMENT '乐观锁版本',
    create_time DATETIME,
    update_time DATETIME,
    deleted INT DEFAULT 0
);
```

### 4.2 角色属性与技能

```sql
CREATE TABLE t_game_character (
    id BIGINT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    health_max INT DEFAULT 100,
    stamina_max INT DEFAULT 100,
    carry_weight_max INT DEFAULT 30,
    skills JSON COMMENT '技能经验 {"endurance":1200, "strength":800, ...}',
    stats JSON COMMENT '累计统计 {"totalRaids":50, "deaths":20, ...}',
    version INT DEFAULT 1,
    create_time DATETIME,
    update_time DATETIME,
    deleted INT DEFAULT 0
);
```

### 4.3 战局日志

```sql
CREATE TABLE t_game_raid_log (
    id BIGINT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    raid_id VARCHAR(64) NOT NULL UNIQUE COMMENT '战局唯一ID（防重放）',
    map_id VARCHAR(50) COMMENT '地图模板ID',
    map_seed VARCHAR(50) COMMENT '地图种子',
    duration_seconds INT COMMENT '持续时间（秒）',
    status TINYINT COMMENT '0=撤离 1=死亡 2=迷失',
    loot_value BIGINT COMMENT '带出物资总价值',
    kills_ai INT DEFAULT 0,
    kills_player INT DEFAULT 0,
    loot_items JSON COMMENT '带出物品',
    lost_items JSON COMMENT '丢失物品',
    exp_gained JSON COMMENT '获得经验',
    create_time DATETIME
);
```

### 4.4 商人商品（每日刷新）

```sql
CREATE TABLE t_game_trader_goods (
    id BIGINT PRIMARY KEY,
    trader_id VARCHAR(32) NOT NULL COMMENT '商人ID',
    item_id VARCHAR(64) NOT NULL COMMENT '物品定义ID',
    price BIGINT NOT NULL COMMENT '价格',
    currency VARCHAR(16) DEFAULT 'rubles' COMMENT 'rubles/dollars/euros',
    stock INT DEFAULT -1 COMMENT '-1=无限',
    loyalty_level INT DEFAULT 1 COMMENT '所需好感度等级',
    barter_requirements JSON COMMENT '以物易物需求 [{itemId, count}]',
    reset_time DATETIME COMMENT '下次刷新时间',
    create_time DATETIME,
    update_time DATETIME
);
```

### 4.5 商人任务定义

```sql
CREATE TABLE t_game_trader_quest (
    id BIGINT PRIMARY KEY,
    trader_id VARCHAR(32) NOT NULL,
    code VARCHAR(64) NOT NULL UNIQUE COMMENT '任务编码',
    title VARCHAR(128) NOT NULL,
    description TEXT,
    objectives JSON COMMENT '目标 [{type, target, count}]',
    rewards JSON COMMENT '奖励 [{type, value}]',
    loyalty_level INT DEFAULT 1 COMMENT '解锁所需好感度',
    prerequisite_quest_id BIGINT COMMENT '前置任务ID',
    sort_order INT DEFAULT 0,
    create_time DATETIME,
    update_time DATETIME,
    deleted INT DEFAULT 0
);
```

### 4.6 玩家任务进度

```sql
CREATE TABLE t_game_player_quest (
    id BIGINT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    quest_id BIGINT NOT NULL,
    status TINYINT DEFAULT 0 COMMENT '0=未接 1=进行中 2=可提交 3=已完成',
    objectives_progress JSON COMMENT '各目标当前进度 [{current}]',
    complete_time DATETIME,
    create_time DATETIME,
    update_time DATETIME,
    UNIQUE KEY uk_user_quest (user_id, quest_id)
);
```

### 4.7 配置表版本（热更新用）

```sql
CREATE TABLE t_game_config_version (
    id BIGINT PRIMARY KEY,
    config_name VARCHAR(64) NOT NULL UNIQUE COMMENT 'weapons/attachments/ammo/...',
    version VARCHAR(32) NOT NULL COMMENT '版本号（如 20241222-1）',
    content_hash VARCHAR(64) COMMENT '内容SHA256',
    content JSON COMMENT '配置内容（JSON）',
    create_time DATETIME,
    update_time DATETIME
);
```

---

## 5. REST API 接口设计

统一前缀：`/api/game/*`，返回 `Result<T>`。

### 5.1 存档接口

| 接口 | 方法 | 说明 | 请求 | 响应 |
|------|------|------|------|------|
| `/api/game/save/load` | GET | 拉取完整存档 | — | `HideoutVO` |
| `/api/game/save/sync` | POST | 增量同步藏身处 | `SyncHideoutDTO` | `HideoutVO`（含最新 version） |
| `/api/game/save/raidResult` | POST | 上传战局结算 | `RaidResultDTO` | `HideoutVO` |

#### SyncHideoutDTO

```json
{
  "changes": {
    "stash": [{"id": "...", "itemId": "ak74n", "x": 0, "y": 0, "rotation": 0}],
    "rubles": 15000,
    "hideoutLevel": 2,
    "facilityLevels": {"workbench": 2}
  },
  "baseVersion": 5
}
```

#### 冲突响应（HTTP 200，业务码自定义）

```json
{
  "code": 409,
  "message": "存档版本冲突，服务端数据已更新",
  "data": { /* 服务端最新 HideoutVO */ },
  "timestamp": 1700000000000
}
```

### 5.2 配置表接口

| 接口 | 方法 | 说明 | 请求 | 响应 |
|------|------|------|------|------|
| `/api/game/config/version` | GET | 获取所有配置表版本号 | — | `Map<name, version>` |
| `/api/game/config/tables` | GET | 拉取全部配置表 | `If-None-Match` header | `Map<name, JSON>` |
| `/api/game/config/{name}` | GET | 拉取单张配置表 | — | `JSON` |

### 5.3 商人接口

| 接口 | 方法 | 说明 | 请求 | 响应 |
|------|------|------|------|------|
| `/api/game/trader/{traderId}/goods` | GET | 获取商品列表 | — | `TraderGoodsVO` |
| `/api/game/trader/{traderId}/quests` | GET | 获取任务列表 | — | `QuestVO[]` |
| `/api/game/trader/{traderId}/quests/{questId}/complete` | POST | 提交任务完成 | — | `QuestRewardVO` |
| `/api/game/trader/{traderId}/buy` | POST | 购买商品 | `{goodId, count}` | `BuyResultVO` |
| `/api/game/trader/{traderId}/barter` | POST | 以物易物 | `{goodId, items: [{itemId, count}]}` | `BarterResultVO` |

### 5.4 战局接口（联机预留）

| 接口 | 方法 | 说明 | 请求 | 响应 |
|------|------|------|------|------|
| `/api/game/raid/match` | POST | 匹配战局 | `{mapTemplateCode, gameMode, squadSize}` | `RaidRoomVO` |
| `/api/game/raid/create` | POST | 创建房间 | `{mapTemplateCode, gameMode, squadSize}` | `RaidRoomVO` |
| `/api/game/raid/join/{roomCode}` | POST | 加入房间 | — | `RaidRoomVO` |
| `/api/game/raid/ready/{roomCode}` | POST | 准备就绪 | — | `RaidRoomVO` |
| `/api/game/raid/start/{roomCode}` | POST | 开始战局（房主调用） | — | `RaidStartVO` |
| `/api/game/raid/seed` | GET | 获取地图种子 | `mapTemplateCode` | `{seed, mapTemplateCode}` |

### 5.5 热更新接口

| 接口 | 方法 | 说明 | 请求 | 响应 |
|------|------|------|------|------|
| `/api/game/version` | GET | 检查客户端版本 | `platform, currentVersion, channel` | `UpdateCheckVO` |

---

## 6. WebSocket 实时通信协议

### 6.1 连接方式

```
ws://localhost:8080/ws/game?token={sa-token}
```

- 握手时 `token` 走查询参数，由 `WsHandshakeInterceptor` 用 Sa-Token 校验
- 校验通过后将 `userId` 存入 `session.attributes`
- 同用户支持多端连接（`WebSocketSessionManager` 已支持）

### 6.2 帧格式（沿用 WsEnvelope）

```json
{
  "type": "player.move",
  "data": { ... }
}
```

### 6.3 帧类型定义（GameMessageType / GameTypeConstants）

#### 客户端 → 服务端帧类型

> 协议字段统一使用 `*Code`（`userCode`/`roomCode`/`raidCode`/`entityCode`/`targetCode`/`extractPointCode` 等），禁止暴露数据库主键 `id` 与内部 `userId`；帧类型/状态/动作/错误码使用枚举或常量。完整字段与语义以 `docs/game-server-simulation-design.md` §5 为准。

| 类型 | 说明 | data 结构 |
|------|------|----------|
| `ping` | 心跳 | `{}` |
| `room.join` | 加入房间 | `{mapTemplateCode?, mapMode?, mode}` |
| `room.ready` | 准备就绪 | `{roomCode, ready: true}` |
| `room.leave` | 离开房间 | `{roomCode}` |
| `raid.input` | 玩家输入状态 | `{seq, keys, mouseAngle, mouseButtons}` |
| `raid.fire` | 开火意图 | `{seq, weaponSlot, aimAngle}` |
| `raid.interact` | 交互事件 | `{seq, targetCode, action}` |
| `raid.reload` | 换弹 | `{seq, weaponSlot}` |
| `raid.extract` | 请求撤离 | `{seq, extractPointCode}` |

#### 服务端 → 客户端帧类型

| 类型 | 说明 | data 结构 |
|------|------|----------|
| `pong` | 心跳响应 | `{serverTime}` |
| `room.state` | 房间状态广播 | `{roomCode, status, players: [{userCode, entityCode, ready}]}` |
| `raid.start` | 战局开始 | `{protocolVersion, roomCode, raidCode, mapTemplateCode, mapMode, mapSeed, layoutHash, chunks, extractPoints, configVersion, startTick, tickRate, snapshotEveryTicks, durationSeconds, serverTime}` |
| `raid.snapshot` | 状态同步（60Hz 模拟 / 20Hz 快照） | `{tick, serverTime, players: [{entityCode, userCode, x, y, vx, vy, state, seq}], ai, projectiles}` |
| `raid.chunk` | 无尽模式增量区块 | `{chunkIndex, chunk}` |
| `raid.event` | 可靠事件（命中/拾取/爆炸/狗牌抽卡等） | `{eventCode, tick, events: [{type, data}]}` |
| `raid.hit` | 命中判定（服务端权威） | `{attackerCode, targetCode, limb, damage, ...}` |
| `raid.loot` | 物品变更 | `{containerCode, items: [{itemInstanceCode, itemCode, count}]}` |
| `raid.end` | 战局结束 | `{raidCode, status, result}` |
| `error` | 错误帧 | `{code, message}` |
| `kick` | 被踢出 | `{reason}` |

### 6.4 单人模式 WS 流程（MVP1）

单人模式下，客户端仍然连接 `/ws/game`，但房间只有玩家一人，AI 和物理在服务端运行。

```
客户端                          服务端
  │                              │
  ├── ws://host/ws/game?token=xx →│ 握手鉴权
  │                              │
  ├── room.join {mapId, mode:"solo"} →│
  │                              │ 创建单人房间
  │←──────── room.state ─────────│ 广播房间状态（仅自己）
  │                              │
  │←──────── raid.start ─────────│ 加载完成，战局开始
  │                              │
  ├── raid.input ──────────────→│ 每帧上报输入
  │                              │ 服务端运行物理+AI
  │←──────── raid.state ─────────│ 15Hz 广播状态
  │←──────── raid.hit ───────────│ 命中事件（权威）
  │                              │
  ├── raid.extract ────────────→│ 请求撤离
  │                              │ 结算
  │←──────── raid.end ───────────│ 返回结果
  │                              │
  ├── ping ────────────────────→│ 心跳
  │←──────── pong ───────────────│
```

### 6.5 状态同步频率

| 数据类型 | 同步频率 | 说明 |
|---------|---------|------|
| 玩家位置/姿态 | 15-20 Hz | 服务端广播，客户端插值 |
| AI 位置/状态 | 10 Hz | AI 由服务端驱动 |
| 开火事件 | 即时 | 客户端上报 → 服务端校验 → 广播命中结果 |
| 物品拾取 | 即时 | 服务端仲裁，广播变更 |
| 随机事件 | 即时 | 服务端触发，全房广播 |
| 心跳 | 30s | 客户端 ping，服务端 pong |

### 6.6 反作弊校验点（服务端权威）

```
raid.fire 上报
  │
  ▼
服务端校验：
  1. 武器射速是否合法（防射速修改）
  2. 弹药是否足够（防无限弹药）
  3. 射线检测：从枪口出发，检测命中目标
  4. 距离校验：目标是否在有效射程内
  5. 穿墙校验：射线是否穿透不可穿透掩体
  6. 伤害计算：根据部位、护甲、弹药类型计算
  │
  ▼
广播 raid.hit 给所有玩家（含攻击者）
```

---

## 7. 权限/鉴权设计

### 7.1 基于现有 Sa-Token 体系

现有 `StpInterfaceImpl` 已实现 RBAC，游戏模块在此基础上扩展：

| 权限编码 | 说明 | 默认角色 |
|---------|------|---------|
| `game:play` | 可进入游戏（基础玩家权限） | 所有注册用户 |
| `game:trade` | 可使用跳蚤市场 | 所有注册用户 |
| `game:admin` | 可查看游戏后台数据 | admin |
| `game:config:edit` | 可修改配置表（热更新） | admin |

### 7.2 游戏内权限（不依赖 RBAC，由业务逻辑控制）

- **商人商品解锁**：由 `loyalty_level` 控制，与 RBAC 无关
- **任务接取**：由前置任务完成状态控制
- **地图进入**：由藏身处等级/任务进度控制
- **跳蚤市场上架**：由任务解锁（如完成 Fence 的某个任务后开放）

### 7.3 WS 鉴权流程

```
前端请求 ws://host/ws/game?token=xxx
        │
        ▼
WsHandshakeInterceptor
  ├── Sa-Token 校验 token 有效性
  ├── 检查用户状态（是否被禁用）
  ├── 检查用户是否已登录
  └── 通过 → userId 写入 session.attributes
        │
        ▼
GameWebSocketHandler
  ├── 读取 session.attributes["userId"]
  ├── 注册到 WebSocketSessionManager
  └── 后续所有帧携带 userId 上下文
```

---

## 8. Netty 迁移预留方案

### 8.1 什么时候需要迁移？

当前 Spring WebSocket（Tomcat 承载）在以下场景可能扛不住：
- 单房间 10+ 人 + 高频率同步（>30Hz）
- 大规模并发房间（>500 房间同时运行）
- 需要 UDP/可靠 UDP 传输（WebSocket 基于 TCP，不适合高频位置同步）

### 8.2 迁移方案（零业务代码改动）

```
现状：前端 WS ──→ Spring WebSocketHandler ──→ 业务 Service

迁移后：前端 WS ──→ Netty Server ──→ 转发到 Spring Service
```

**实现方式**：
1. 启动独立 Netty 进程（或嵌入 Spring Boot）监听 WS 端口
2. Netty 只做**协议解析 + 会话管理 + 消息路由**
3. 业务逻辑仍然调用现有的 `GameSaveService`、`GameRaidService` 等 Spring Bean
4. 通过 Spring 的 `ApplicationContext` 获取 Service，或内部 RPC 调用

**前端无感知**：
- 连接地址不变（`ws://host/ws/game?token=xxx`）
- 帧格式不变（`WsEnvelope {type, data}`）
- 前端代码零改动

**后端改动范围**：
- 替换 `GameWebSocketHandler` 为 Netty 的 `ChannelInboundHandler`
- 替换 `WebSocketSessionManager` 为 Netty 的 `ChannelGroup`
- 业务 Service 层完全不动

### 8.3 决策点

> **MVP1-MVP3 阶段**：Spring WebSocket 完全够用，不引入 Netty 复杂度。
>
> **MVP5 联机测试阶段**：如果压测发现延迟或并发瓶颈，再评估 Netty 迁移。
>
> **迁移成本**：预估 2-3 人日，主要是 WS 基础设施替换，业务逻辑零改动。

---

## 9. 错误码设计（GameErrorCode）

沿用现有 `ErrorCode` 接口 + `BusinessException` 体系：

```java
@Getter
@RequiredArgsConstructor
public enum GameErrorCode implements ErrorCode {

    // 存档相关
    SAVE_NOT_FOUND(404, "存档不存在"),
    SAVE_VERSION_CONFLICT(409, "存档版本冲突，请刷新后重试"),
    SAVE_SYNC_FAILED(500, "存档同步失败"),

    // 战局相关
    RAID_IN_PROGRESS(409, "已有进行中的战局"),
    RAID_NOT_FOUND(404, "战局不存在"),
    RAID_FULL(403, "战局已满员"),
    RAID_ALREADY_STARTED(409, "战局已开始"),
    RAID_ALREADY_ENDED(410, "战局已结束"),
    RAID_EXTRACT_DENIED(403, "不满足撤离条件"),

    // 物品/经济相关
    INSUFFICIENT_FUNDS(400, "资金不足"),
    INVENTORY_FULL(400, "仓库空间不足"),
    ITEM_NOT_FOUND(404, "物品不存在"),
    ITEM_CANNOT_TRADE(400, "该物品不可交易"),

    // 商人/任务相关
    TRADER_NOT_FOUND(404, "商人不存在"),
    QUEST_NOT_FOUND(404, "任务不存在"),
    QUEST_PREREQUISITE_NOT_MET(403, "前置任务未完成"),
    QUEST_ALREADY_COMPLETED(409, "任务已完成"),
    LOYALTY_LEVEL_TOO_LOW(403, "好感度等级不足"),

    // WS 相关
    WS_NOT_IN_ROOM(400, "未加入房间"),
    WS_INVALID_INPUT(400, "输入参数非法"),
    WS_CHEAT_DETECTED(403, "检测到异常操作");

    private final int code;
    private final String message;
}
```

---

## 10. 与前端 API 契约对照

前端 `api/*.ts` 中的接口定义与后端 Controller 一一对应：

| 前端 api 文件 | 后端 Controller | 说明 |
|-------------|----------------|------|
| `auth.api.ts` | `AuthController`（已有） | JWT 登录/刷新 |
| `save.api.ts` | `GameSaveController` | 存档加载/同步/战局结算 |
| `config.api.ts` | `GameConfigController` | 配置表/版本检查 |
| `trader.api.ts` | `GameTraderController` | 商人商品/任务/交易 |
| `raid.api.ts` | `GameRaidController` | 匹配/房间/种子 |

前端 `NetworkManager.ws*` 接口与后端 `GameWebSocketHandler` 对应：

| 前端方法 | 后端处理 | 说明 |
|---------|---------|------|
| `wsConnect(url)` | `afterConnectionEstablished` | 连接建立 |
| `wsSend(event, data)` | `handleTextMessage` | 帧分发 |
| `wsOn(event, callback)` | 订阅广播 | 状态同步 |

---

## 11. 实施路线图

### 阶段 1：基础设施改造（1-2 天）
- [ ] 将 `chat/websocket` 通用组件下沉到 `common/infra/ws/`
- [ ] 重构 `WebSocketConfig` 支持多 Handler（/ws/chat + /ws/game）
- [ ] 新增 `modules/game/` 目录结构
- [ ] 创建游戏数据库表（DDL）

### 阶段 2：存档与配置（2-3 天）
- [ ] 实现 `GameSaveController` + `GameSaveService`
- [ ] 实现存档加载/同步/乐观锁冲突处理
- [ ] 实现 `GameConfigController` + 配置表热更新
- [ ] 对接前端 `save.api.ts` 和 `config.api.ts`

### 阶段 3：商人系统（2-3 天）
- [ ] 实现 `GameTraderController` + `GameTraderService`
- [ ] 实现商品每日刷新、任务系统、交易/以物易物
- [ ] 对接前端 `trader.api.ts`

### 阶段 4：战局 WS 协议（3-5 天）
- [ ] 实现 `GameWebSocketHandler` + `GameRoomManager`
- [ ] 实现单人房间逻辑（AI + 物理服务端驱动）
- [ ] 实现状态同步广播（15Hz）
- [ ] 实现命中校验反作弊基础
- [ ] 对接前端 `NetworkManager.ws*` 和 `raid.api.ts`

### 阶段 5：联机扩展（后续）
- [ ] 多人房间匹配逻辑
- [ ] AI 填充（AI:人类比例动态调整）
- [ ] 服务端射线检测反作弊
- [ ] Netty 迁移评估（如需要）
