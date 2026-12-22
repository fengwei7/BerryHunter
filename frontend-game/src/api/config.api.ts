import {NetworkManager} from '../core/NetworkManager';

export interface ConfigVersionResponse {
  version: string;
  tables: string[];
}

const network = NetworkManager.getInstance();

export const ConfigAPI = {
  getVersion: () => network.get<ConfigVersionResponse>('/api/config/version'),

  getTables: () => network.get<Record<string, unknown>>('/api/config/tables'),

  getGameVersion: (params: { platform: string; currentVersion: string; channel: string }) =>
    network.get('/api/game/version', params),
};
