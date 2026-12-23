# 美术资源与灰盒阶段说明

## 目前状态：是的，全部是灰盒

当前 `frontend-game` 还没有正式美术资源：

- `frontend-game/public/assets/` 下的 images / audio / tilemaps / config 目录为空（仅保留目录结构）。
- `GameScene` 使用 Phaser `Graphics`/`Rectangle` 绘制：
  - 地形：灰色实心块 / 棕色单向平台 / 黄色梯子；
  - 玩家：蓝色 24×48 矩形；其他玩家：金色矩形；AI：红色矩形；
  - 容器：灰/黄/绿矩形；
  - 撤离点：绿色半透明区域；
  - HUD/背包/战利品面板：等宽字体文本 + 纯色矩形。
- `MenuScene` / `HideoutScene` 同样是纯文本按钮 + 背景色。
- 地图数据来自服务端的 `mapGeometry.rows`（`#` 实心 / `=` 单向平台 / `L` 梯子 / `.` 空地），所以客户端即使不加载 tilemap 资源也能运行灰盒。

## 将来在哪里改美术资源

### 1. 放资源文件

统一放在 `frontend-game/public/assets/` 下（Vite 会原样拷贝到构建产物）：

```
frontend-game/public/assets/
├── images/
│   ├── characters/    # 玩家、AI 角色贴图 / 序列帧
│   ├── weapons/       # 武器、配件、弹药图标
│   ├── environments/  # 场景装饰、地形贴图
│   ├── ui/            # UI 图标、面板、按钮素材
│   └── ...
├── audio/             # .ogg + .mp3（同名）
├── tilemaps/          # Tiled 导出的 JSON（如需要本地 tilemap）
└── config/            # 配置表 JSON 兜底（美术无关）
```

### 2. 注册资源清单

编辑 `frontend-game/src/config/asset.manifest.ts`：

- `images`: 写 `characters/player` 这类相对 key → 加载 `public/assets/images/characters/player.png`；
- `spritesheets`: 写 key/path/frameWidth/frameHeight → 加载序列帧；
- `audio`: 写 key → 加载 `public/assets/audio/{key}.ogg/.mp3`；
- `tilemaps`: 写 key → 加载 `public/assets/tilemaps/{key}.json`。

加载入口是 `frontend-game/src/core/AssetManager.ts` 的 `loadSceneAssets(scene, manifest)`，
场景预加载可走 `PreloadScene`（`GameManager` 已注册 `SceneKey.PRELOAD`）。

### 3. 替换灰盒绘制

| 灰盒位置 | 现在 | 将来替换 |
|---|---|---|
| `frontend-game/src/scenes/GameScene.ts` `drawChunkGraphic()` | `Graphics.fillRect` 画 `#`/`=`/`L` | 按 tile 字符映射图集帧（Tiled/tileset），或 `Tilemap` |
| `GameScene.ts` 玩家/AI/容器矩形 | `add.rectangle(...)` | `add.sprite(...)` 播放 idle/run/jump/attack 动画，按服务端快照 `entityCode` 维护 sprite |
| `GameScene.ts` 命中/爆炸/狗牌提示 | `add.text`/`add.circle` | 粒子/动画/血条/图标，事件仍来自服务端 `raid.event` |
| `GameScene.ts` HUD/背包/战利品面板 | 文本 + 纯色矩形 | `GameScene` 内换成容器化 UI 组件或 DOM/九宫格面板（数据字段不变） |
| `MenuScene.ts` / `HideoutScene.ts` | 文本按钮 + 背景色 | 背景图 + 图片按钮/九宫格 UI |
| `config/constants.ts` | 颜色/尺寸常量 | 同步替换颜色/尺寸/描点，保持数值集中 |

> 服务端不关心美术资源格式；替换贴图/动画只需改客户端渲染层，不要改协议字段（协议只传 `entityCode`、坐标、状态、物品/词条等逻辑数据）。
> 如果后续使用 Tiled 地图，碰撞仍以服务端 `mapGeometry.rows` 为准，客户端 tilemap 只负责外观渲染。

## 资源接入建议顺序

1. 先接 **玩家/敌人/容器** 的 idle/run/jump 动画（最直观验证灰盒替换流程）；
2. 再接 **地形 tileset**（把 `mapGeometry.rows` 映射为图集帧）；
3. 再接 **武器/UI/图标与音效**（HUD、背包、容器面板、词条/狗牌图标与风味文本布局）；
4. 最后处理 **VFX 与动画细节**（命中、爆炸、枪口火光、音乐）。
