import {SaveAPI} from '../api/save.api';
import {EventBus} from './EventBus';
import {TIME} from '../config/constants';
import type {HideoutChanges, HideoutData, PlayerSkills, PlayerStats, RaidResult} from '../data/types/save.types';

/**
 * 存档管理器（全局单例）
 *
 * 职责：
 * 1. 启动时从服务端拉取完整存档
 * 2. 藏身处操作防抖同步（3秒无操作后上传）
 * 3. 战局结束后原子上传结算数据
 * 4. 本地 localStorage 仅作缓存，不做权威存储
 * 5. 乐观锁冲突检测与解决
 *
 * 存档策略：全服务端权威，前端本地缓存只读/临时写入。
 */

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
    try {
      const raw = await SaveAPI.load();
      const data = this.parseHideoutVO(raw);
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

  /** 本地乐观更新（等待防抖同步期间界面立即可见） */
  updateLocalSave(partial: Partial<HideoutData>): void {
    if (!this.saveData) return;
    this.saveData = { ...this.saveData, ...partial };
    void this.cacheSave(this.saveData);
    EventBus.emit('save_synced', this.saveData);
  }

  /**
   * 触发防抖同步（藏身处操作调用）
   */
  debounceSync(changes: HideoutChanges): void {
    this.pendingChanges = { ...this.pendingChanges, ...changes };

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

    try {
      const raw = await SaveAPI.sync({
        changes: JSON.stringify(changes),
        baseVersion: this.saveData?.version || 0,
      });

      const data = this.parseHideoutVO(raw);
      this.saveData = data;
      await this.cacheSave(data);
      EventBus.emit('save_synced', data);
    } catch (error: any) {
      // 版本冲突处理（后端返回 409）
      if (error.code === 409 || error.response?.status === 409) {
        console.warn('[SaveManager] Version conflict detected, resolving...');
        const serverData = error.response?.data?.data;
        if (serverData) {
          this.resolveConflict(this.parseHideoutVO(serverData));
        }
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
    const raw = await SaveAPI.submitRaidResult(result);
    const data = this.parseHideoutVO(raw);
    this.saveData = data;
    await this.cacheSave(data);
    EventBus.emit('raid_result_synced', data);
    return data;
  }

  // ========== 冲突解决 ==========

  private resolveConflict(serverData: HideoutData): void {
    this.saveData = serverData;
    this.pendingChanges = {};
    this.cacheSave(serverData);
    EventBus.emit('save_conflict_resolved', serverData);
    console.log('[SaveManager] Conflict resolved: server data applied');
  }

  // ========== 数据转换（后端 HideoutVO → 前端 HideoutData） ==========

  private parseHideoutVO(raw: any): HideoutData {
    const safeParse = <T>(json: string | null | undefined, fallback: T): T => {
      if (!json || json === 'null') return fallback;
      try {
        return JSON.parse(json) as T;
      } catch {
        return fallback;
      }
    };

    const defaultSkills: PlayerSkills = {
      endurance: 0,
      strength: 0,
      assaultRifle: 0,
      sniper: 0,
      pistol: 0,
      scavenging: 0,
      medical: 0,
    };

    const defaultStats: PlayerStats = {
      totalRaids: 0,
      successfulExtracts: 0,
      deaths: 0,
      totalKillsAi: 0,
      totalKillsPlayer: 0,
      totalLootValue: 0,
    };

    return {
      userCode: raw.userCode || '',
      version: raw.version || 0,
      rubles: Number(raw.rubles) || 0,
      hideoutLevel: raw.hideoutLevel || 1,
      facilityLevels: safeParse(raw.facilityLevels, {}),
      safeBoxSize: raw.safeBoxSize || 1,
      stash: safeParse(raw.stashItems, []),
      loadoutPresets: safeParse(raw.loadoutPresets, []),
      healthMax: raw.healthMax || 100,
      staminaMax: raw.staminaMax || 100,
      carryWeightMax: raw.carryWeightMax || 30,
      skills: safeParse(raw.skills, defaultSkills),
      stats: safeParse(raw.stats, defaultStats),
    };
  }

  // ========== 本地缓存（localStorage） ==========

  private async cacheSave(data: HideoutData): Promise<void> {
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

  // ========== getter ==========

  getSaveData(): HideoutData | null {
    return this.saveData;
  }
}

export const SaveManager = SaveManagerClass.getInstance();
