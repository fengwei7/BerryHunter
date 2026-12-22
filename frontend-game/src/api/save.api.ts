import {NetworkManager} from '../core/NetworkManager';
import type {HideoutData, RaidResult} from '../data/types/save.types';

export interface SyncPayload {
  changes: string; // JSON string
  baseVersion: number;
}

export interface SyncResponse {
  version: number;
  data: HideoutData;
}

const network = NetworkManager.getInstance();

export const SaveAPI = {
  /** 拉取完整存档 */
  load: () => network.get<HideoutData>('/api/game/save/load'),

  /** 增量同步藏身处（乐观锁） */
  sync: (payload: SyncPayload) =>
    network.post<HideoutData>('/api/game/save/sync', payload),

  /** 上传战局结算 */
  submitRaidResult: (result: RaidResult) =>
    network.post<HideoutData>('/api/game/save/raidResult', result),
};
