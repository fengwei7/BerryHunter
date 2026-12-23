/**
 * 美术/音频资源清单（前景：灰盒阶段可全部留空，按需逐步填充）。
 *
 * 目录约定（文件放在 frontend-game/public/ 下，构建后可直接通过 /assets/... 访问）：
 *   public/assets/images/characters/  角色贴图/序列帧
 *   public/assets/images/weapons/     武器、配件、弹药图标
 *   public/assets/images/environments/ 场景/地形贴图
 *   public/assets/images/ui/          UI 图标/面板素材
 *   public/assets/audio/              音效/BGM（.ogg/.mp3）
 *   public/assets/tilemaps/           Tiled 导出的 JSON（如后续客户端需要本地 tilemap 资源）
 *
 * 说明：
 * - AssetManager.loadSceneAssets(scene, manifest) 目前约定：
 *   images: key 对应路径 public/assets/images/{key}.png
 *   spritesheets: path 对应 public/assets/images/{path}.png
 *   audio: key 对应 public/assets/audio/{key}.ogg / .mp3
 *   tilemaps: key 对应 public/assets/tilemaps/{key}.json
 * - 当前 GameScene 为灰盒表现（Rectangle/Graphics 纯色块 + 文本 UI），
 *   接入正式美术时把资源放入上述目录、填入此清单，并在 GameScene/HideoutScene/MenuScene
 *   中把几何占位替换为 sprite/image/tilemap 即可。
 * - 服务端只下发地图碰撞/平台数据（mapGeometry rows），客户端可继续用程序绘制灰盒，
 *   或按 tile 字符映射到图集帧（推荐后续做一个 TileRenderer）。
 */

export interface AssetManifest {
  images?: string[];
  audio?: string[];
  tilemaps?: string[];
  spritesheets?: { key: string; path: string; frameWidth: number; frameHeight: number }[];
}

/** 局内战斗资源（逐步填充；key 即 Phaser 纹理 key） */
export const GAME_ASSET_MANIFEST: AssetManifest = {
  images: [
    // 例：'characters/player_idle_0' -> public/assets/images/characters/player_idle_0.png
  ],
  spritesheets: [
    // 例：{ key: 'player', path: 'characters/player_sheet', frameWidth: 32, frameHeight: 48 }
  ],
  audio: [
    // 例：'gunshot_rifle' -> public/assets/audio/gunshot_rifle.ogg/.mp3
  ],
  tilemaps: [],
};

/** 藏身处资源 */
export const HIDEOUT_ASSET_MANIFEST: AssetManifest = {
  images: [],
  audio: [],
};

/** 菜单资源 */
export const MENU_ASSET_MANIFEST: AssetManifest = {
  images: [],
  audio: [],
};
