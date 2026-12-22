import {NetworkManager} from './NetworkManager';
import {EventBus} from './EventBus';
import {TIME} from '../config/constants';

/**
 * 存档管理器（全局单例）
 *
 * 职责：
 * 1. 启动时从服务端拉取完整存档
 * 2. 藏身处操作防抖同步（3秒无操作后上传）
 * 3. 战局结束后原子上传结算数据
 * 4. 本地 IndexedDB 仅作缓存，不做权威存储
 * 5. 乐观锁冲突检测与解决
 *
 * 存档策略：全服务端权威，前端本地缓存只读/临时写入。
 */

export interface HideoutData {
  version: number;
  stash: GridItem[];
  rubles: number;
  hideoutLevel: number;
  facilityLevels: Record<string, number>;
  safeBoxSize: number;
  skills: Record<string, number>;
  loadoutPresets: LoadoutPreset[];
}

export interface GridItem {
  id: string;
  itemId: string;
  x: number;
  y: number;
  rotation: number;
}

export interface LoadoutPreset {
  id: string;
  name: string;
  items: GridItem[];
}

export interface RaidResult {
  raidId: string;
  mapId: string;
  mapSeed: string;
  status: 'extracted' | 'died' | 'missing';
  duration: number;
  lootItems: GridItem[];
  lostItems: GridItem[];
  killsAi: number;
  expGained: Record<string, number>;
}

export interface HideoutChanges {
  stash?: GridItem[];
  rubles?: number;
  hideoutLevel?: number;
  facilityLevels?: Record<string, number>;
}

class SaveManagerClass {
  private static instance: SaveManagerClass;
  private saveData: HideoutData | null = null;
  private pendingChanges: HideoutChanges = {};
  private syncTimer: ReturnType<typeof setTimeout> | null = null;
  private isSyncing = false;

  private constructor() {}

  static getInstance(): SaveManagerClass {
    if (!SaveManagerClass.instance) {
      SaveManagerClass.instance = new SaveManagerClass();
    }
    return SaveManagerClass.instance;
  }

  // ========== 存档加载 ==========

  /**
   * 启动时拉取完整存档
   */
  async loadSave(): Promise<HideoutData> {
    const network = NetworkManager.getInstance();
    try {
      const data = await network.get<HideoutData>('/api/save/load');
      this.saveData = data;
      await this.cacheSave(data);
      EventBus.emit('save_loaded', data);
      return data;
    } catch (error) {
      console.error('[SaveManager] Failed to load save, trying cache', error);
      const cached = await this.getCachedSave();
      if (cached) {
        this.saveData = cached;
        return cached;
      }
      throw new Error('Failed to load save from server and cache');
    }
  }

  // ========== 增量同步 ==========

  /**
   * 触发防抖同步（藏身处操作调用）
   */
  debounceSync(changes: HideoutChanges): void {
    // 合并变更
    this.pendingChanges = { ...this.pendingChanges, ...changes };

    // 重置定时器
    if (this.syncTimer) {
      clearTimeout(this.syncTimer);
    }

    this.syncTimer = setTimeout(() => {
      this.flushSync();
    }, TIME.SAVE_DEBOUNCE);
  }

  /**
   * 立即同步（战局前强制保存）
   */
  async forceSync(): Promise<void> {
    if (this.syncTimer) {
      clearTimeout(this.syncTimer);
      this.syncTimer = null;
    }
    await this.flushSync();
  }

  private async flushSync(): Promise<void> {
    if (this.isSyncing || Object.keys(this.pendingChanges).length === 0) {
      return;
    }

    this.isSyncing = true;
    const changes = { ...this.pendingChanges };
    this.pendingChanges = {};

    const network = NetworkManager.getInstance();
    try {
      const result = await network.post<{
        success: boolean;
        version: number;
        data: HideoutData;
      }>('/api/save/sync', {
        changes,
        baseVersion: this.saveData?.version || 0,
      });

      if (result.success) {
        this.saveData = result.data;
        await this.cacheSave(result.data);
        EventBus.emit('save_synced', result.data);
      }
    } catch (error: any) {
      // 版本冲突处理
      if (error.response?.data?.code === 'VERSION_CONFLICT') {
        console.warn('[SaveManager] Version conflict detected, resolving...');
        const serverData = error.response.data.data;
        this.resolveConflict(serverData);
      } else {
        console.error('[SaveManager] Sync failed, retry later', error);
        // 重新放入 pending
        this.pendingChanges = { ...changes, ...this.pendingChanges };
      }
    } finally {
      this.isSyncing = false;
    }
  }

  // ========== 战局结算 ==========

  /**
   * 上传战局结算（原子操作）
   */
  async syncRaidResult(result: RaidResult): Promise<HideoutData> {
    const network = NetworkManager.getInstance();
    const data = await network.post<HideoutData>('/api/save/raidResult', result);
    this.saveData = data;
    await this.cacheSave(data);
    EventBus.emit('raid_result_synced', data);
    return data;
  }

  // ========== 冲突解决 ==========

  private resolveConflict(serverData: HideoutData): void {
    // 策略：服务端优先，本地变更丢弃
    this.saveData = serverData;
    this.pendingChanges = {}; // 清空本地 pending
    this.cacheSave(serverData);
    EventBus.emit('save_conflict_resolved', serverData);
    console.log('[SaveManager] Conflict resolved: server data applied');
  }

  // ========== 本地缓存（IndexedDB） ==========

  private async cacheSave(data: HideoutData): Promise<void> {
    // MVP 阶段：使用 localStorage 简化实现
    // TODO: 后续替换为 IndexedDB（idb 库）
    try {
      localStorage.setItem('bh_save_cache', JSON.stringify(data));
    } catch (e) {
      console.warn('[SaveManager] Failed to cache save', e);
    }
  }

  private async getCachedSave(): Promise<HideoutData | null> {
    try {
      const raw = localStorage.getItem('bh_save_cache');
      if (!raw) return null;
      return JSON.parse(raw) as HideoutData;
    } catch (e) {
      console.warn('[SaveManager] Failed to read cached save', e);
      return null;
    }
  }

  // ==========  getter ==========

  getSaveData(): HideoutData | null {
    return this.saveData;
  }
}

export const SaveManager = SaveManagerClass.getInstance();
