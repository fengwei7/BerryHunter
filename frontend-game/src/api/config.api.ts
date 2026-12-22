import {NetworkManager} from '../core/NetworkManager';

export interface ConfigVersionResponse {
  [tableName: string]: string;
}

const network = NetworkManager.getInstance();

export const ConfigAPI = {
  /** 获取所有配置表版本号 */
  getVersion: () => network.get<ConfigVersionResponse>('/api/game/config/version'),

  /** 获取单张配置表 */
  getByName: (name: string) => network.get<unknown>(`/api/game/config/${name}`),
};
