/**
 * 资源管理器（全局单例）
 *
 * 职责：
 * 1. 标准资源加载（走 Phaser Loader）
 * 2. 热更新检查与补丁下载（预留）
 * 3. 本地缓存管理（IndexedDB / Cache API）
 * 4. 配置表热更新（服务端下发新配置覆盖本地）
 *
 * MVP 阶段：热更新接口保留但返回 noUpdate，资源走 public/ 目录。
 */

export interface PatchInfo {
  version: string;
  patchUrl: string;
  files: { path: string; hash: string; size: number }[];
}

export interface UpdateResult {
  hasUpdate: boolean;
  patch?: PatchInfo;
}

export interface AssetManifest {
  images?: string[];
  audio?: string[];
  tilemaps?: string[];
  spritesheets?: { key: string; path: string; frameWidth: number; frameHeight: number }[];
}

class AssetManagerClass {
  private static instance: AssetManagerClass;
  private cachePrefix = 'bh_asset_';

  private constructor() {}

  static getInstance(): AssetManagerClass {
    if (!AssetManagerClass.instance) {
      AssetManagerClass.instance = new AssetManagerClass();
    }
    return AssetManagerClass.instance;
  }

  // ========== 标准资源加载 ==========

  /**
   * 为 Scene 预加载资源
   * @param scene 目标 Phaser Scene
   * @param manifest 资源清单
   */
  loadSceneAssets(scene: Phaser.Scene, manifest: AssetManifest): Promise<void> {
    return new Promise((resolve, reject) => {
      // 图片
      manifest.images?.forEach((key) => {
        scene.load.image(key, `assets/images/${key}.png`);
      });

      // 音频
      manifest.audio?.forEach((key) => {
        scene.load.audio(key, [`assets/audio/${key}.ogg`, `assets/audio/${key}.mp3`]);
      });

      // Tilemap
      manifest.tilemaps?.forEach((key) => {
        scene.load.tilemapTiledJSON(key, `assets/tilemaps/${key}.json`);
      });

      // Spritesheet
      manifest.spritesheets?.forEach((sheet) => {
        scene.load.spritesheet(sheet.key, `assets/images/${sheet.path}.png`, {
          frameWidth: sheet.frameWidth,
          frameHeight: sheet.frameHeight,
        });
      });

      scene.load.on('complete', resolve);
      scene.load.on('loaderror', (file: Phaser.Loader.File) => {
        console.error('[AssetManager] Load error:', file.key);
        reject(new Error(`Failed to load asset: ${file.key}`));
      });

      scene.load.start();
    });
  }

  // ========== 热更新预留 ==========

  /**
   * 检查是否有热更新
   * MVP 阶段：直接返回无更新
   */
  async checkForUpdate(): Promise<UpdateResult> {
    // TODO: 联机阶段实现真实版本检查
    // const network = NetworkManager.getInstance();
    // const currentVersion = getVersionString();
    // const result = await network.get('/api/game/version', { currentVersion });
    // return { hasUpdate: result.hasUpdate, patch: result.patch };

    console.log('[AssetManager] Update check skipped (MVP)');
    return { hasUpdate: false };
  }

  /**
   * 下载并应用补丁
   * MVP 阶段：空实现
   */
  async downloadPatch(_patch: PatchInfo): Promise<void> {
    // TODO: 联机阶段实现
    console.warn('[AssetManager] downloadPatch reserved for future');
  }

  // ========== 本地缓存 ==========

  /**
   * 从本地缓存读取资源
   * MVP 阶段：直接返回 null（走 public/ 目录）
   */
  async getCachedAsset(_path: string): Promise<Blob | null> {
    // TODO: 后续替换为 IndexedDB 读取
    return null;
  }

  /**
   * 清除过期缓存
   */
  async cleanCache(_currentVersion: string): Promise<void> {
    // TODO: 后续实现
  }

  // ========== 配置表热更新 ==========

  /**
   * 加载配置表（先读本地兜底，再拉取服务端最新覆盖）
   */
  async loadConfigTables(): Promise<Record<string, unknown>> {
    // MVP 阶段：直接读 public/assets/config/ 下的 JSON
    const tables = ['weapons', 'attachments', 'ammo', 'armor', 'enemies', 'traders'];
    const result: Record<string, unknown> = {};

    for (const name of tables) {
      try {
        const res = await fetch(`/assets/config/${name}.json`);
        if (res.ok) {
          result[name] = await res.json();
        }
      } catch (e) {
        console.warn(`[AssetManager] Failed to load config: ${name}`, e);
      }
    }

    // TODO: 后续拉取服务端最新配置覆盖本地
    // const network = NetworkManager.getInstance();
    // const serverConfigs = await network.get('/api/config/tables');
    // Object.assign(result, serverConfigs);

    return result;
  }
}

export const AssetManager = AssetManagerClass.getInstance();
