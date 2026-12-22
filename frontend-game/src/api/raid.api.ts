import {NetworkManager} from '../core/NetworkManager';

export interface RaidRoom {
  roomId: string;
  mapTemplateId: string;
  mapSeed: string;
  maxPlayers: number;
  aiRatio: number;
  players: RaidPlayer[];
  aiCount: number;
  status: 'waiting' | 'in_progress' | 'ended';
  startTime: number;
  timeLimit: number;
}

export interface RaidPlayer {
  userId: string;
  username: string;
  isReady: boolean;
  isHost: boolean;
}

export interface MatchRequest {
  mapId: string;
  gameMode: 'PMC' | 'SCAV';
  squadSize: number;
}

const network = NetworkManager.getInstance();

export const RaidAPI = {
  // 匹配（联机阶段启用）
  findMatch: (req: MatchRequest) => network.post<RaidRoom>('/api/raid/match', req),

  // 创建房间
  createRoom: (req: MatchRequest) => network.post<RaidRoom>('/api/raid/create', req),

  // 加入房间
  joinRoom: (roomId: string) => network.post<RaidRoom>(`/api/raid/join/${roomId}`),

  // 准备就绪
  ready: (roomId: string) => network.post(`/api/raid/ready/${roomId}`),

  // 开始战局
  start: (roomId: string) => network.post(`/api/raid/start/${roomId}`),

  // 获取地图种子（单机阶段直接生成）
  getMapSeed: (mapId: string) =>
    network.get<{ seed: string; templateId: string }>(`/api/raid/seed`, { mapId }),
};
