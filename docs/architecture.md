# Berry Hunt 前端技术架构设计文档

## 1. 设计原则

### 1.1 扩展优先（Future-proof）
所有架构决策以"未来必然会发生联机/PvPvE/反作弊"为前提。当前单机阶段所写的代码，在开启联机时应该**只加不改**，通过配置切换或接口替换即可演进。

### 1.2 数据驱动（Data-driven）
武器属性、配件参数、AI 行为、地图区块、商人商品等**全部走配置表**，禁止在业务代码中写死数值。配置表支持热更新（服务端下发新配置后前端即时生效）。

### 1.3 职责分离（Separation of Concerns）
- **Scene** 只负责生命周期管理和渲染调度，业务逻辑下沉到 **System**。
- **Entity** 只持有状态数据和 Phaser GameObject 引用，不自主执行业务逻辑。
- **System** 持有业务逻辑，在 `update` 中按优先级处理 Entity 状态变更。
- **Manager** 提供跨场景/跨系统的全局服务（网络、存档、音频、热更新）。

### 1.4 网络抽象（Network Abstraction）
业务代码不直接调用 `axios` 或 `WebSocket`，全部通过 `NetworkManager` 的语义化接口通信。单机阶段走本地 mock，联机阶段无缝切换为真实网络。

### 1.5 存档权威（Server Authority）
服务端为唯一真相源。前端本地缓存仅用于断网容错和加载加速，每次上线/战局前后强制同步服务端。杜绝"本地存档 → 服务端合并"的复杂同步逻辑。

---

## 2. 技术选型

| 层级 | 选型 | 理由 |
|------|------|------|
| **游戏引擎** | Phaser 3.60+ (WebGL/Canvas) | 2D 横版成熟方案，TypeScript 支持好，社区生态大，AI 辅助友好 |
| **构建工具** | Vite 5+ | 极速 HMR，Tree-shaking 优秀，现代 ES Module 支持 |
| **类型系统** | TypeScript 5.x | 强制类型安全，配置表/接口契约可编译期检查 |
| **状态管理** | Zustand 4+ | 轻量（~1KB），无 Provider 包裹，可脱离 React 在纯 TS 中使用，跨 Scene 共享状态 |
| **HTTP 客户端** | Axios | 拦截器统一处理 JWT、错误码、重试，与现有后端兼容 |
| **WebSocket** | 原生 WebSocket（预留） | MVP 阶段不启用，但 NetworkManager 已封装 `wsConnect/wsSend/wsOn`，后续直接启用 |
| **本地缓存** | IndexedDB (idb 库) | 容量大，支持结构化存储，用于缓存存档/配置/资源 |
| **资源加载** | Phaser Loader + 自研 AssetManager | Phaser 原生加载图片/音频/JSON；AssetManager 负责热更新包的缓存与版本管理 |
| **物理** | Phaser Arcade Physics（扩展预留 Matter.js） | 横版移动/跳跃/碰撞足够；若后续需要更复杂物理（绳索、载具），可平滑迁移到 Matter.js |
| **UI** | Phaser DOM Element + Phaser Container | 复杂面板（背包、改装台）用 DOM Overlay（React/Vue 可选），局内 HUD 用 Phaser Container |

---

## 3. 目录结构

```
frontend-game/
├── src/
│   ├── main.ts                          # 入口：初始化 GameManager，启动 BootScene
│   ├── vite-env.d.ts                    # Vite 类型声明
│   │
│   ├── config/                          # 全局配置（常量、游戏参数、资源清单）
│   │   ├── game.config.ts               # Phaser.Game 配置（分辨率、物理、音频）
│   │   ├── constants.ts                 # 全局常量（网格尺寸、槽位定义、颜色）
│   │   ├── asset.manifest.ts            # 静态资源清单（图片、音频、tilemap JSON）
│   │   └── version.ts                   # 当前版本号（用于热更新检查）
│   │
│   ├── core/                            # 核心管理层（跨场景单例，全局唯一）
│   │   ├── GameManager.ts               # 游戏生命周期：启动、切场景、暂停、销毁
│   │   ├── SaveManager.ts               # 存档管理：拉取/上传/冲突解决/本地缓存
│   │   ├── NetworkManager.ts            # 网络抽象：HTTP 请求 + WS 连接（预留）
│   │   ├── AssetManager.ts              # 资源管理：加载、缓存、热更新包管理
│   │   ├── AudioManager.ts              # 音频管理：BGM、SFX、3D 定位音效（预留）
│   │   ├── InputManager.ts              # 输入管理：键位映射、按键冲突、自定义键位
│   │   └── EventBus.ts                  # 全局事件总线（解耦 System 间通信）
│   │
│   ├── scenes/                          # Phaser Scene（轻量，只调度 System 和 UI）
│   │   ├── BootScene.ts                 # 启动：版本检查、热更新、拉取最新配置表
│   │   ├── PreloadScene.ts              # 预加载：加载本局所需资源，显示进度条
│   │   ├── MenuScene.ts                 # 主菜单：登录、角色选择、设置
│   │   ├── HideoutScene.ts              # 藏身处：仓库、装备台、工作台、商人、跳蚤市场
│   │   └── GameScene.ts                 # 战斗场景：地图加载、实体生成、战斗循环
│   │
│   ├── systems/                         # 业务系统（核心逻辑层，可跨 Scene 复用）
│   │   ├── combat/                      # 战斗系统
│   │   │   ├── WeaponSystem.ts          # 武器管理：开火、换弹、配件效果计算
│   │   │   ├── BallisticsSystem.ts      # 弹道系统：射线检测、穿墙、下坠、穿透衰减
│   │   │   ├── HitboxSystem.ts          # 命中系统：部位判定、护甲减伤、钝伤计算
│   │   │   └── RecoilSystem.ts          # 后坐力系统：固定曲线 + 随机偏移
│   │   ├── loot/                        # 搜刮系统
│   │   │   ├── ContainerSystem.ts       # 容器管理：搜索动画、物品生成、容器状态同步
│   │   │   └── ItemFactory.ts           # 物品工厂：根据配置表生成物品实例
│   │   ├── map/                         # 地图系统
│   │   │   ├── TilemapManager.ts        # Tilemap 管理：加载区块、拼接、碰撞层
│   │   │   ├── ChunkLoader.ts           # 区块加载器：按玩家位置动态加载/卸载区块
│   │   │   └── MapGenerator.ts          # 地图生成器：种子驱动区块拼接
│   │   ├── ai/                          # AI 系统
│   │   │   ├── AIController.ts          # AI 总控：分配 AI 到 BehaviorTree
│   │   │   ├── BehaviorTree.ts          # 行为树：Idle → Alerted → Combat → Flee
│   │   │   └── AIPerception.ts          # AI 感知：视觉、听觉、记忆（最后已知位置）
│   │   ├── hideout/                     # 藏身处系统
│   │   │   ├── StashSystem.ts           # 仓库系统：网格化存储、拖拽、整理
│   │   │   ├── LoadoutSystem.ts         # 装备台：套装预设、快速穿戴
│   │   │   ├── WorkbenchSystem.ts       # 工作台：维修、制作、配方解锁
│   │   │   └── TraderSystem.ts          # 商人系统：交易、任务、情报购买
│   │   └── economy/                     # 经济系统
│   │       └── FleaMarketSystem.ts      # 跳蚤市场：上架、搜索、价格监控
│   │
│   ├── entities/                        # 游戏实体（数据 + 渲染对象引用）
│   │   ├── base/
│   │   │   ├── Entity.ts                # 实体基类：id、类型、当前 Scene 引用
│   │   │   └── LivingEntity.ts          # 生命实体基类：血量、部位状态、死亡事件
│   │   ├── Player.ts                    # 玩家实体：输入状态、装备槽、技能 buff
│   │   ├── Enemy.ts                     # 敌人实体：AI 状态、装备、掉落表引用
│   │   ├── Container.ts                 # 容器实体：抽屉、武器箱、尸体
│   │   └── Projectile.ts                # 投射物实体：子弹、手雷
│   │
│   ├── components/                      # 可复用组件（挂载到 Entity 上的能力模块）
│   │   ├── HealthComponent.ts           # 血量组件：总血量、部位血量、受伤事件
│   │   ├── InventoryComponent.ts        # 背包组件：格子、重量、物品列表
│   │   ├── WeaponHolderComponent.ts     # 武器持有：主手、副手、快捷栏
│   │   ├── PerceptionComponent.ts       # 感知组件：视野范围、听觉灵敏度
│   │   └── MovementComponent.ts         # 移动组件：速度、耐力、状态（站/蹲/趴/跑）
│   │
│   ├── ui/                              # UI 层（Phaser Container + DOM Overlay）
│   │   ├── base/
│   │   │   ├── UIPanel.ts               # UI 面板基类：打开/关闭动画、层级管理
│   │   │   └── HUDElement.ts            # HUD 元素基类：血条、弹药计数、小地图
│   │   ├── panels/
│   │   │   ├── InventoryPanel.ts        # 背包/仓库面板
│   │   │   ├── ModdingPanel.ts          # 武器改装面板
│   │   │   ├── TraderPanel.ts           # 商人交易面板
│   │   │   └── FleaMarketPanel.ts       # 跳蚤市场面板
│   │   └── hud/
│   │       ├── HealthHUD.ts             # 血量/部位 HUD
│   │       ├── AmmoHUD.ts               # 弹药/武器 HUD
│   │       ├── MinimapHUD.ts            # 小地图
│   │       └── RaidTimerHUD.ts          # 局内倒计时
│   │
│   ├── data/                            # 数据定义层
│   │   ├── types/
│   │   │   ├── item.types.ts            # 物品相关类型（ItemDef, WeaponDef, AmmoDef）
│   │   │   ├── entity.types.ts          # 实体类型（PlayerData, EnemyData）
│   │   │   ├── combat.types.ts          # 战斗类型（DamageEvent, HitResult）
│   │   │   └── save.types.ts            # 存档类型（HideoutData, RaidLog）
│   │   ├── interfaces/
│   │   │   ├── IModdable.ts             # 可改装接口
│   │   │   ├── IStorable.ts             # 可存储接口
│   │   │   └── IDamageable.ts           # 可受伤接口
│   │   └── tables/                      # 配置表（JSON，服务端可热更新）
│   │       ├── weapons.json             # 武器基础数据
│   │       ├── attachments.json         # 配件数据
│   │       ├── ammo.json                # 弹药数据
│   │       ├── armor.json               # 护甲数据
│   │       ├── enemies.json             # AI 模板数据
│   │       ├── chunks.json              # 地图区块模板数据
│   │       └── traders.json             # 商人商品/任务配置
│   │
│   ├── stores/                          # Zustand 全局状态（跨 Scene 共享）
│   │   ├── auth.store.ts                # 认证状态：token、用户信息
│   │   ├── hideout.store.ts             # 藏身处状态：仓库、货币、设施等级
│   │   ├── player.store.ts              # 玩家状态：技能等级、统计
│   │   └── settings.store.ts            # 设置状态：键位、画质、音量
│   │
│   ├── utils/                           # 工具函数
│   │   ├── math.utils.ts                # 数学工具：向量、插值、随机种子
│   │   ├── grid.utils.ts                # 网格工具：坐标转换、碰撞检测
│   │   ├── id.utils.ts                  # ID 生成：UUID、自增 ID
│   │   └── format.utils.ts              # 格式化：货币、重量、时间
│   │
│   └── api/                             # 后端接口封装（按业务域组织）
│       ├── auth.api.ts                  # 认证接口
│       ├── save.api.ts                  # 存档接口
│       ├── config.api.ts                # 配置表接口
│       ├── trader.api.ts                # 商人接口
│       └── raid.api.ts                  # 战局接口（预留）
│
├── public/
│   └── assets/
│       ├── images/                      # 图片资源
│       │   ├── weapons/                 # 武器贴图（局内像素 + 改枪高清）
│       │   ├── characters/              # 角色贴图
│       │   ├── environments/            # 环境/地图贴图
│       │   └── ui/                      # UI 素材
│       ├── audio/                       # 音效资源
│       ├── tilemaps/                    # Tiled 导出的 JSON
│       └── config/                      # 基础配置表（兜底，启动后会被服务端配置覆盖）
│
├── index.html
├── vite.config.ts
├── tsconfig.json
└── package.json
```

---

## 4. 核心系统设计

### 4.1 GameManager（游戏生命周期管理）

```typescript
class GameManager {
  private static instance: GameManager;
  private game: Phaser.Game;
  private currentScene: Phaser.Scene;

  // 单例模式
  static getInstance(): GameManager;

  // 初始化 Phaser.Game，注入所有 Manager
  init(config: GameConfig): void;

  // 场景切换（带过渡动画和清理）
  switchScene(key: SceneKey, data?: unknown): Promise<void>;

  // 暂停/恢复（切到后台、打开大面板时）
  pause(pauseAudio?: boolean): void;
  resume(): void;

  // 全局事件（解耦 Scene 与 System）
  emit(event: GameEvent, data?: unknown): void;
  on(event: GameEvent, callback: Function): void;
}
```

**设计要点**：
- 单例模式确保全局唯一，避免多个 Phaser.Game 实例冲突。
- `switchScene` 不是直接 `scene.start()`，而是先执行当前 Scene 的 `onLeave()` 回调（保存临时状态、停止 System），再切换。
- 暂停时区分"游戏暂停"和"UI 暂停"：打开背包时游戏时间减速但不完全暂停（塔科夫式），切到后台时才真正暂停。

### 4.2 SaveManager（存档管理）

```typescript
class SaveManager {
  // 启动时拉取完整存档
  async loadSave(): Promise<HideoutData>;

  // 战局结束后上传结算数据（增量同步）
  async syncRaidResult(result: RaidResult): Promise<void>;

  // 藏身处操作实时同步（防抖，避免频繁请求）
  async syncHideout(changes: HideoutChanges): Promise<void>;

  // 本地缓存（IndexedDB）
  private async cacheSave(data: HideoutData): Promise<void>;
  private async getCachedSave(): Promise<HideoutData | null>;

  // 冲突解决（乐观锁：服务端返回 version 不匹配时触发）
  private resolveConflict(local: HideoutData, server: HideoutData): HideoutData;
}
```

**设计要点**：
- **全量拉取 + 增量上传**：启动时拉取完整存档，后续只上传变更字段（stash_items_delta、currency_delta）。
- **乐观锁**：每个存档带 `version` 字段，上传时携带本地 version；若服务端 version 更高，触发冲突解决（以服务端为准，本地变更丢弃并提示）。
- **防抖同步**：藏身处整理仓库时，停止操作 3 秒后自动同步，避免拖拽一次请求一次。
- **战局结算原子性**：局内所有变更在`撤离/死亡`时一次性打包上传，确保"全有或全无"。

### 4.3 NetworkManager（网络抽象层）

```typescript
class NetworkManager {
  // HTTP 请求（已封装 JWT、错误码、重试）
  async request<T>(config: AxiosRequestConfig): Promise<T>;
  async get<T>(url: string, params?: object): Promise<T>;
  async post<T>(url: string, data?: object): Promise<T>;

  // WebSocket 预留接口（MVP 阶段内部 mock，联机阶段直接连接）
  wsConnect(url: string): void;
  wsSend(event: string, data: unknown): void;
  wsOn(event: string, callback: Function): void;
  wsOff(event: string, callback: Function): void;
  wsDisconnect(): void;

  // 网络状态
  get isOnline(): boolean;
  get latency(): number;
}
```

**设计要点**：
- **请求拦截器**：自动附加 `Authorization: Bearer <token>`，token 过期时静默刷新（refresh token 机制复用现有后端）。
- **错误码统一处理**：后端返回业务错误码（如 `INSUFFICIENT_FUNDS`、`INVENTORY_FULL`），NetworkManager 转换为前端可处理的异常类型。
- **断网降级**：HTTP 请求失败时，读本地缓存并标记 `isDirty`，恢复网络后自动重试。
- **WS 预留**：`wsSend` 在 MVP 阶段直接 `console.warn('WS not connected')`，联机时替换为真实 WebSocket 发送，业务代码零改动。

### 4.4 AssetManager（资源与热更新管理）

```typescript
class AssetManager {
  // 标准资源加载（走 Phaser Loader）
  loadSceneAssets(scene: Phaser.Scene, manifest: AssetManifest): Promise<void>;

  // 热更新检查（BootScene 调用）
  async checkForUpdate(): Promise<UpdateResult>;

  // 下载并应用补丁包
  async downloadPatch(patch: PatchInfo): Promise<void>;

  // 从本地缓存读取资源（优先缓存，回退 CDN）
  getCachedAsset(path: string): Promise<Blob | null>;

  // 写入本地缓存
  private async writeCache(path: string, data: Blob): Promise<void>;
}
```

**设计要点**：
- **资源分层**：`Base Assets`（基础资源，随版本发布）+ `Patch Assets`（热更新补丁，按差异下载）。
- **哈希校验**：每个资源文件带 SHA256 哈希，下载后校验，失败则重试或回滚。
- **MVP 阶段**：`checkForUpdate` 直接返回 `noUpdate`，但接口保留；后续替换为真实版本检查逻辑。
- **配置表热更**：`tables/*.json` 作为特殊资源，BootScene 启动时优先从服务端拉取最新版本，覆盖本地兜底配置。

### 4.5 AudioManager（音频管理）

```typescript
class AudioManager {
  // 播放 BGM（淡入淡出切换）
  playBGM(key: string, fadeDuration?: number): void;

  // 播放音效（支持 3D 定位，预留）
  playSFX(key: string, volume?: number, pan?: number): void;

  // 设置主音量 / BGM / SFX 独立音量
  setMasterVolume(v: number): void;
  setBGMVolume(v: number): void;
  setSFXVolume(v: number): void;

  // 静音（切后台时自动触发）
  mute(): void;
  unmute(): void;
}
```

**设计要点**：
- 使用 Phaser.Sound 而非 HTML5 Audio，确保与游戏循环同步。
- 3D 定位音效在横版中简化为"左右声道平衡（pan）+ 音量衰减"，而非完整 3D。
- 噪音系统在 GameScene 中通过 `AudioManager.playSFX` 触发，AI 感知系统监听噪音事件（不直接监听音频）。

### 4.6 InputManager（输入管理）

```typescript
class InputManager {
  // 绑定按键（支持键鼠，后续可扩展手柄）
  bind(action: InputAction, keys: string[]): void;

  // 检查按键状态
  isDown(action: InputAction): boolean;
  isPressed(action: InputAction): boolean;  // 本帧刚按下
  isReleased(action: InputAction): boolean; // 本帧刚松开

  // 自定义键位（持久化到设置存档）
  async loadKeyBindings(): Promise<KeyMap>;
  async saveKeyBindings(map: KeyMap): Promise<void>;
}
```

**设计要点**：
- 动作抽象层：`InputAction` 枚举定义语义化动作（`MOVE_LEFT`、`FIRE`、`RELOAD`、`OPEN_INVENTORY`），不直接绑定物理按键。
- 键位冲突检测：两个动作不能绑定同一按键，保存时校验。
- 后续扩展手柄/触屏时，只需新增输入源适配器，无需修改业务代码。

---

## 5. Scene 架构设计

### 5.1 Scene 职责约束

每个 Scene 遵循**"薄 Scene，厚 System"**原则：

```typescript
abstract class BaseScene extends Phaser.Scene {
  protected systems: System[] = [];

  // 初始化：创建 System，注入依赖
  abstract initSystems(): void;

  // 预加载：调用 AssetManager 加载资源
  abstract preloadAssets(): Promise<void>;

  // 创建：初始化 Entity、UI、事件监听
  abstract createWorld(): void;

  // 更新：按优先级遍历 System.update()
  update(time: number, delta: number): void {
    for (const sys of this.systems) {
      sys.update(time, delta);
    }
  }

  // 离开：保存状态、停止 System、释放资源
  abstract onLeave(): Promise<void>;
}
```

### 5.2 各 Scene 职责

| Scene | 核心职责 | 调用的 System | 数据流 |
|-------|---------|--------------|--------|
| **BootScene** | 版本检查、热更新、拉取配置表、验证登录态 | AssetManager, NetworkManager | 读取本地版本 → 请求服务端版本 → 下载补丁 → 写入缓存 |
| **PreloadScene** | 按 Scene 需求加载资源，显示进度条 | AssetManager | 根据目标 Scene 的 manifest 加载资源 |
| **MenuScene** | 登录/注册、角色选择、设置、公告 | NetworkManager (auth), SaveManager | 登录成功 → SaveManager.loadSave() → 进入 HideoutScene |
| **HideoutScene** | 渲染藏身处背景、响应设施点击、打开 UI 面板 | StashSystem, LoadoutSystem, WorkbenchSystem, TraderSystem, FleaMarketSystem | 玩家操作 → Zustand store 变更 → 防抖同步 SaveManager → 刷新 UI |
| **GameScene** | 加载地图、生成 Entity、驱动战斗循环、局内 HUD | TilemapManager, WeaponSystem, BallisticsSystem, HitboxSystem, AIController, ContainerSystem | 玩家输入 → InputManager → System 处理 → Entity 状态变更 → 渲染更新 |

### 5.3 Scene 间数据传递

```typescript
// 离开 Hideout，携带出征配置进入 GameScene
GameManager.switchScene(SceneKey.GAME, {
  loadout: LoadoutSystem.getCurrentLoadout(),
  mapId: 'factory',
  mapSeed: 'a1b2c3',
  gameMode: 'PMC' // 或 'SCAV'
});

// GameScene 通过 scene.data 读取
const { loadout, mapId, mapSeed, gameMode } = this.scene.data;
```

---

## 6. 实体-组件-系统（Entity-Component-System-like）

Phaser 3 原生是 OOP 而非 ECS，我们采用**"Entity 持有 Component，System 驱动 Entity"**的混合模式，兼顾 Phaser 生态和 ECS 的解耦优势。

### 6.1 Entity 设计

```typescript
class Entity {
  id: string;
  type: EntityType;
  scene: Phaser.Scene;
  sprite: Phaser.GameObjects.Sprite;  // 渲染对象
  components: Map<string, Component>;

  getComponent<T extends Component>(key: string): T | undefined;
  addComponent(key: string, component: Component): void;
  destroy(): void;
}

class LivingEntity extends Entity {
  health: HealthComponent;
  inventory: InventoryComponent;
  movement: MovementComponent;
}
```

### 6.2 Component 设计

Component 是纯数据容器，无业务逻辑：

```typescript
class HealthComponent implements Component {
  maxHealth: number;
  currentHealth: number;
  limbHealth: Record<Limb, number>;  // 头部/躯干/手臂/腿部/胃部
  isDead: boolean;
}

class InventoryComponent implements Component {
  gridWidth: number;
  gridHeight: number;
  items: GridItem[];  // 每个物品有 {x, y, rotation, itemId}
  totalWeight: number;
}

class WeaponHolderComponent implements Component {
  primary: WeaponInstance | null;
  secondary: WeaponInstance | null;
  holster: WeaponInstance | null;
  quickSlots: (ItemInstance | null)[];  // 1~5 快捷栏
}
```

### 6.3 System 设计

System 持有业务逻辑，在 `update()` 中处理所有相关 Entity：

```typescript
abstract class System {
  protected scene: Phaser.Scene;
  protected entities: Entity[] = [];

  addEntity(entity: Entity): void;
  removeEntity(entity: Entity): void;
  abstract update(time: number, delta: number): void;
}

class WeaponSystem extends System {
  update(time: number, delta: number): void {
    for (const entity of this.entities) {
      const holder = entity.getComponent<WeaponHolderComponent>('weaponHolder');
      if (!holder || !holder.primary) continue;

      // 处理开火冷却
      // 处理换弹动画
      // 触发弹道计算
    }
  }

  fire(entity: LivingEntity, weapon: WeaponInstance): void {
    const ammo = weapon.getCurrentAmmo();
    const recoilPattern = weapon.getRecoilPattern();
    const spread = this.calculateSpread(entity, weapon);
    // 通知 BallisticsSystem 创建 Projectile
    EventBus.emit('projectile_fired', { origin: entity, weapon, ammo, spread });
  }
}
```

### 6.4 为什么不用纯 ECS？

- Phaser 3 的 GameObject 本身就是带有渲染状态的对象，强行拆成纯 ECS 会增加大量胶水代码。
- 横版 2D 游戏的 Entity 数量远不及 3D 开放世界（同屏通常 < 100 个），OOP + System 的性能完全够用。
- 保留 Phaser 原生 GameObject 便于利用社区插件（如路径跟随、补间动画）。

---

## 7. 数据流与状态管理（Zustand）

### 7.1 分层状态设计

```
全局状态（Zustand Store）        Scene 本地状态（Scene.data / System 内部）
├── auth.store.ts               ├── GameScene: 当前战局临时数据（不可持久化）
├── hideout.store.ts            ├── HideoutScene: 当前打开的面板 ID
├── player.store.ts             └── 各 System 内部的 Entity 列表
└── settings.store.ts
```

**分层原则**：
- **Zustand Store**：需要跨 Scene 共享、需要持久化、需要响应 UI 变化的数据。
- **Scene 本地状态**：仅当前 Scene 使用，切换 Scene 即销毁的数据（如战局内的临时 buff）。
- **System 内部状态**：纯运行时数据，不暴露给 UI（如 AI 的寻路路径点、子弹的飞行轨迹）。

### 7.2 Zustand Store 示例

```typescript
// stores/hideout.store.ts
interface HideoutState {
  stash: GridItem[];
  rubles: number;
  hideoutLevel: number;
  facilityLevels: Record<string, number>;

  // actions
  moveItem: (from: GridPos, to: GridPos) => void;
  addItem: (item: ItemInstance) => void;
  removeItem: (id: string) => void;
  upgradeFacility: (name: string) => Promise<void>;
}

export const useHideoutStore = create<HideoutState>((set, get) => ({
  stash: [],
  rubles: 0,
  hideoutLevel: 1,
  facilityLevels: {},

  moveItem: (from, to) => {
    set(state => {
      // 本地乐观更新
      const newStash = ...;
      // 触发防抖同步
      SaveManager.debounceSync({ stash: newStash });
      return { stash: newStash };
    });
  },
  // ...
}));
```

### 7.3 状态同步流

```
用户操作（拖拽物品）
  │
  ▼
Zustand Action（乐观更新 UI）
  │
  ▼
SaveManager.debounceSync(changes) ──→ 3秒无操作后调用 POST /save/sync
  │
  ▼
服务端返回 success ──→ 更新本地 version
  │
  ▼
冲突（version 不匹配）──→ 拉取服务端最新数据覆盖本地，提示用户"数据已刷新"
```

---

## 8. 后端架构与前后端契约

### 8.0 后端架构概述

后端基于现有 Spring Boot 4.2.1（Java 25）扩展，复用现有基础设施（Sa-Token 鉴权、MyBatis-Plus ORM、PostgreSQL + Flyway、Druid 连接池、Result<T> 统一返回、BusinessException + ErrorCode 异常体系）。

#### 后端模块结构

```
backend/src/main/java/com/berry/backend/
├── common/
│   ├── infra/ws/                    # 通用 WS 基础设施
│   │   ├── WsEnvelope.java          # 帧格式 {type, data}
│   │   ├── WebSocketSessionManager.java # 会话注册表（支持多端在线）
│   │   ├── WsHandshakeInterceptor.java  # 握手鉴权（Sa-Token）
│   │   └── WsTypeConstants.java     # 通用帧类型常量
│   └── mybatis/JsonbTypeHandler.java # PostgreSQL JSONB 类型处理
│
├── modules/
│   ├── system/                      # 用户、角色、权限、登录注册
│   └── game/                        # 游戏模块
│       ├── controller/              # REST API
│       ├── service/                 # 业务逻辑
│       ├── repository/              # 仓储（封装 Mapper）
│       ├── mapper/                  # MyBatis-Plus Mapper
│       ├── entity/                  # 数据库实体
│       ├── dto/                     # 入参 DTO
│       ├── vo/                      # 出参 VO
│       ├── websocket/               # 战局 WS 处理
│       └── exception/
│           └── GameErrorCode.java   # 游戏业务错误码
```

#### 前后端契约对照

| 前端 api 文件 | 后端 Controller | 说明 |
|-------------|----------------|------|
| `auth.api.ts` | `AuthController`（已有） | JWT 登录/刷新 |
| `save.api.ts` | `GameSaveController` | 存档加载/同步/战局结算 |
| `config.api.ts` | `GameConfigController` | 配置表/版本检查 |
| `trader.api.ts` | `GameTraderController` | 商人商品/任务/交易 |
| `raid.api.ts` | `GameRaidController` | 匹配/房间/种子 |

| 前端 Manager | 后端组件 | 说明 |
|-------------|---------|------|
| `NetworkManager.ws*` | `GameWebSocketHandler` | 战局 WS 帧分发 |
| `SaveManager` | `GameSaveService` | 存档读写/乐观锁 |
| `AssetManager` | `GameConfigService` | 配置表热更新 |

### 8.1 HTTP 接口规范

所有接口统一返回格式：

```typescript
interface ApiResponse<T> {
  code: number;       // 0 = 成功，非零 = 业务错误码
  message: string;    // 错误描述
  data: T;            // 业务数据
  version?: number;   // 存档版本号（用于乐观锁）
}
```

### 8.2 核心接口清单（MVP 阶段）

统一前缀 `/api/game/*`，返回 `Result<T>` {code, message, data, timestamp}。

| 接口 | 方法 | 说明 | 请求体 | 响应 |
|------|------|------|--------|------|
| **存档** | | | | |
| `/api/game/save/load` | GET | 拉取完整存档 | — | `HideoutVO` |
| `/api/game/save/sync` | POST | 增量同步藏身处 | `SyncHideoutDTO` | `HideoutVO`（含 version） |
| `/api/game/save/raidResult` | POST | 上传战局结算 | `RaidResultDTO` | `HideoutVO` |
| **配置表** | | | | |
| `/api/game/config/version` | GET | 获取所有配置表版本号 | — | `Map<name, version>` |
| `/api/game/config/tables` | GET | 拉取全部配置表 | `If-None-Match` header | `Map<name, JSON>` |
| `/api/game/config/{name}` | GET | 拉取单张配置表 | — | `JSON` |
| **商人** | | | | |
| `/api/game/trader/{traderId}/goods` | GET | 获取商品列表 | — | `TraderGoodsVO` |
| `/api/game/trader/{traderId}/quests` | GET | 获取任务列表 | — | `QuestVO[]` |
| `/api/game/trader/{traderId}/quests/{questId}/complete` | POST | 提交任务完成 | — | `QuestRewardVO` |
| `/api/game/trader/{traderId}/buy` | POST | 购买商品 | `{goodId, count}` | `BuyResultVO` |
| `/api/game/trader/{traderId}/barter` | POST | 以物易物 | `{goodId, items: [{itemId, count}]}` | `BarterResultVO` |
| **战局（联机预留）** | | | | |
| `/api/game/raid/match` | POST | 匹配战局 | `{mapTemplateCode, gameMode, squadSize}` | `RaidRoomVO` |
| `/api/game/raid/create` | POST | 创建房间 | `{mapTemplateCode, gameMode, squadSize}` | `RaidRoomVO` |
| `/api/game/raid/join/{roomCode}` | POST | 加入房间 | — | `RaidRoomVO` |
| `/api/game/raid/ready/{roomCode}` | POST | 准备就绪 | — | `RaidRoomVO` |
| `/api/game/raid/start/{roomCode}` | POST | 开始战局（房主调用） | — | `RaidStartVO` |
| `/api/game/raid/seed` | GET | 获取地图种子 | `mapTemplateCode` | `{seed, mapTemplateCode}` |
| **热更新** | | | | |
| `/api/game/version` | GET | 检查客户端版本 | `platform, currentVersion, channel` | `UpdateCheckVO` |

#### 存档同步冲突处理

```json
// 正常响应
{ "code": 200, "message": "success", "data": { ... }, "timestamp": 1700000000000 }

// 乐观锁冲突（HTTP 200，业务码 409）
{ "code": 409, "message": "存档版本冲突，服务端数据已更新",
  "data": { /* 服务端最新 HideoutVO */ }, "timestamp": 1700000000000 }
```

### 8.3 WebSocket 实时通信协议

**连接地址**：`ws://host:8080/ws/game?token={sa-token}`

后端复用现有 Spring WebSocket 基础设施（`WebSocketSessionManager`、`WsEnvelope`、`WsHandshakeInterceptor`），当前注册 `/ws/game` Handler（聊天业务模块已清理）。

#### 帧格式

沿用后端现有 `{type, data}` 格式：

```typescript
interface WsEnvelope {
  type: string;
  data: unknown;
}
```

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

#### 单人模式 WS 流程（MVP1）

单人模式下客户端仍连接 `/ws/game`，房间仅玩家一人，AI 和物理在服务端运行：

```
客户端                          服务端
  │                              │
  ├── ws://host/ws/game?token=xx →│ 握手鉴权（Sa-Token）
  │                              │
  ├── room.join {mapId, mode:"solo"} →│ 创建单人房间
  │←──────── room.state ─────────│ 广播房间状态
  │←──────── raid.start ─────────│ 战局开始
  │                              │
  ├── raid.input ──────────────→│ 每帧上报输入
  │                              │ 服务端运行物理+AI
  │←──────── raid.state ─────────│ 15Hz 广播状态
  │←──────── raid.hit ───────────│ 命中事件（权威）
  │                              │
  ├── raid.extract ────────────→│ 请求撤离
  │                              │ 结算
  │←──────── raid.end ───────────│ 返回结果
```

#### 状态同步频率

| 数据类型 | 同步频率 | 说明 |
|---------|---------|------|
| 玩家位置/姿态 | 15-20 Hz | 服务端广播，客户端插值 |
| AI 位置/状态 | 10 Hz | AI 由服务端驱动 |
| 开火事件 | 即时 | 客户端上报 → 服务端校验 → 广播命中结果 |
| 物品拾取 | 即时 | 服务端仲裁，广播变更 |
| 随机事件 | 即时 | 服务端触发，全房广播 |
| 心跳 | 30s | 客户端 ping，服务端 pong |

#### 反作弊校验点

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

## 9. 存档同步策略（全服务端权威）

### 9.1 数据分类与同步策略

| 数据类型 | 存储位置 | 同步策略 | 冲突解决 |
|---------|---------|---------|---------|
| **藏身处数据**（仓库、货币、设施） | 服务端 | 乐观更新 + 防抖同步（3秒） | 服务端优先，本地变更丢弃 |
| **角色属性**（技能、统计） | 服务端 | 战局结束后一次性上传 | 服务端优先 |
| **设置**（键位、画质、音量） | 服务端 | 变更即时同步 | 最后写入优先 |
| **战局内数据**（位置、血量、物品） | 不保存 | 战局结束结算后上传结果 | 不适用 |
| **配置表** | 服务端下发 + 本地缓存 | BootScene 启动时检查版本 | 服务端优先 |

### 9.2 战局结算原子性

战局结束后，前端生成 `RaidResult` 并一次性上传：

```typescript
interface RaidResult {
  raidCode: string;         // 战局唯一编码（对外）
  mapId: string;
  mapSeed: string;
  status: 'extracted' | 'died' | 'missing';
  duration: number;
  lootItems: ItemInstance[];  // 带出物品（含保险箱内）
  lostItems: ItemInstance[];  // 丢失物品（用于日志）
  killsAi: number;
  expGained: Record<string, number>;  // 各技能获得经验
}
```

服务端收到后原子性处理：
1. 校验 `raidCode` 是否已处理（防重放）。
2. 扣除带入但丢失的装备。
3. 增加带出的物品和货币。
4. 更新技能经验。
5. 写入 `raid_log`。
6. 返回最新存档快照。

若过程中断，客户端重试；服务端幂等处理。

---

## 10. 热更新预留接口

详见 design.md 11.3 节。此处补充前端 AssetManager 的具体接口：

```typescript
interface AssetManager {
  // MVP 阶段：直接 resolve，不做任何操作
  // 后续阶段：真实实现版本检查和增量下载
  checkForUpdate(): Promise<{ hasUpdate: boolean; patch?: PatchInfo }>;

  // 下载补丁并写入 IndexedDB
  downloadPatch(patch: PatchInfo): Promise<void>;

  // 读取资源：优先读 IndexedDB 缓存，回退到 public/ 兜底
  getAsset(path: string): Promise<ArrayBuffer>;

  // 清除过期缓存
  cleanCache(currentVersion: string): Promise<void>;
}
```

**MVP 阶段实现**：`checkForUpdate` 直接返回 `hasUpdate: false`；`getAsset` 直接走 Phaser Loader 从 `public/` 加载。接口保留，业务代码不感知差异。

---

## 11. 配置表驱动设计

### 11.1 配置表结构

所有配置表使用 JSON，运行时加载到内存，通过 ID 查询：

```typescript
// data/tables/weapons.json
{
  "ak74n": {
    "id": "ak74n",
    "name": "AK-74N",
    "category": "assault_rifle",
    "caliber": "5.45x39",
    "baseDamage": 45,
    "fireRate": 600,
    "ergonomics": 45,
    "recoilVertical": 85,
    "recoilHorizontal": 35,
    "velocity": 900,
    "modSlots": {
      "muzzle": { "compatible": ["muzzle_ak_545"] },
      "handguard": { "compatible": ["hg_ak_b10", "hg_ak_wood"] },
      "stock": { "compatible": ["stock_ak_pt3", "stock_ak_fold"] },
      "sight": { "compatible": ["sight_dovetail"] },
      "magazine": { "compatible": ["mag_ak_545_30", "mag_ak_545_45"] }
    },
    "gridSize": { "w": 5, "h": 2 }
  }
}
```

### 11.2 配置表管理器

```typescript
class ConfigManager {
  private tables: Map<string, Map<string, unknown>> = new Map();

  // 启动时加载（先读本地兜底，再拉取服务端最新覆盖）
  async loadTables(): Promise<void>;

  // 查询
  get<T>(tableName: string, id: string): T | undefined;
  getAll<T>(tableName: string): T[];

  // 热更新：服务端推送新配置时动态替换
  updateTable(tableName: string, data: Record<string, unknown>): void;
}
```

### 11.3 为什么不用 Excel/CSV？

- JSON 可直接被 TypeScript 消费，无需解析转换。
- 支持嵌套结构（如 `modSlots` 内部还有 `compatible` 数组）。
- 前端打包时可直接 `import` 作为兜底，运行时再用服务端版本覆盖。

---

## 12. 扩展预留清单

### 12.1 联机/PvPvE 扩展

| 扩展点 | 当前预留 | 后续实现 |
|--------|---------|---------|
| **网络同步** | NetworkManager.ws* 接口已预留 | 接入真实 WebSocket，服务端驱动 AI |
| **房间管理** | RaidRoom 数据结构已定义 | 后端实现房间创建/匹配/销毁 |
| **反作弊基础** | 射击事件走 `EventBus` + NetworkManager.wsSend | 服务端做射线检测校验，客户端只做表现 |
| **存档隔离** | 已统一为服务端权威存档 | 联机时直接在服务端校验角色数据 |

### 12.2 Netty 迁移预留

当前后端使用 Spring WebSocket（Tomcat 承载），MVP1-MVP5 阶段完全够用。

**迁移触发条件**：单房间 10+ 人高频率同步（>30Hz）或大规模并发房间（>500 间）。

**迁移方案**：Netty 只做协议解析 + 会话管理 + 消息路由，业务逻辑仍调用现有 Spring Service。
- 前端连接地址、帧格式、业务代码**零改动**
- 后端仅需替换 `GameWebSocketHandler` 为 Netty Handler，替换 `WebSocketSessionManager` 为 Netty `ChannelGroup`
- 预估迁移成本：2-3 人日

**决策**：MVP5 联机测试阶段再评估是否迁移。

### 12.3 平台扩展

| 平台 | 当前预留 | 后续实现 |
|------|---------|---------|
| **Tauri 桌面端** | Vite 构建输出纯静态文件 | 用 Tauri 打包 WebView，复用同一套代码 |
| **移动端浏览器** | 响应式 Canvas 缩放 + 虚拟摇杆预留 | 检测移动端自动切换输入方式 |
| **移动端 App** | Capacitor 预留 | 用 Capacitor 打包，桥接原生推送/支付 |

### 12.4 反作弊预埋

- **射击校验**：当前 `WeaponSystem.fire()` 走 `EventBus.emit('projectile_fired')`，联机时改为 `NetworkManager.wsSend('projectile_fired', ...)`，由服务端计算命中后广播结果。
- **位置校验**：`MovementComponent` 记录速度上限，联机时服务端校验移动速度是否合理。
- **物品校验**：所有物品生成必须经过 `ItemFactory`（走配置表），禁止客户端凭空创建物品。

---

## 13. 关键编码规范

1. **禁止在业务代码中硬编码数值**：所有数值必须从 `ConfigManager` 读取。
2. **禁止 System 直接操作 Phaser GameObject**：System 修改 Entity 状态，Entity 的 `update()` 方法同步到 GameObject。
3. **禁止跨 Scene 直接引用**：跨 Scene 通信走 `EventBus` 或 Zustand Store。
4. **所有异步操作必须处理错误**：网络请求统一走 `NetworkManager.request()`，自动处理 401/500/超时。
5. **内存管理**：Scene 切换时 `onLeave()` 必须清理所有 Entity、System、事件监听，防止内存泄漏。
