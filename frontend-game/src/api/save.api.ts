import {NetworkManager} from '../core/NetworkManager';
import type {HideoutChanges, HideoutData, RaidResult} from '../data/types/save.types';

export interface SyncResponse {
  success: boolean;
  version: number;
  data: HideoutData;
}

const network = NetworkManager.getInstance();

export const SaveAPI = {
  load: () => network.get<HideoutData>('/api/save/load'),

  sync: (changes: HideoutChanges & { baseVersion: number }) =>
    network.post<SyncResponse>('/api/save/sync', changes),

  submitRaidResult: (result: RaidResult) =>
    network.post<HideoutData>('/api/save/raidResult', result),
};
