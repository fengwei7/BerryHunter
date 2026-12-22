import {NetworkManager} from '../core/NetworkManager';

export interface TraderGoodsResponse {
  traderId: string;
  goods: TraderGood[];
  resetTime: number;
}

export interface TraderGood {
  id: string;
  itemId: string;
  price: number;
  currency: 'rubles' | 'dollars' | 'euros';
  stock: number; // -1 = 无限
  loyaltyLevel: number;
  barter?: BarterRequirement[];
}

export interface BarterRequirement {
  itemId: string;
  count: number;
}

export interface Quest {
  id: string;
  traderId: string;
  title: string;
  description: string;
  objectives: QuestObjective[];
  rewards: QuestReward[];
  loyaltyLevel: number;
}

export interface QuestObjective {
  type: 'kill' | 'collect' | 'locate' | 'survive';
  target: string;
  count: number;
  current: number;
}

export interface QuestReward {
  type: 'exp' | 'rubles' | 'item' | 'reputation';
  value: number | string;
}

const network = NetworkManager.getInstance();

export const TraderAPI = {
  getGoods: (traderId: string) =>
    network.get<TraderGoodsResponse>(`/api/trader/${traderId}/goods`),

  getQuests: (traderId: string) =>
    network.get<Quest[]>(`/api/trader/${traderId}/quests`),

  completeQuest: (traderId: string, questId: string) =>
    network.post(`/api/trader/${traderId}/quests/${questId}/complete`),

  buyItem: (traderId: string, goodId: string, count: number) =>
    network.post(`/api/trader/${traderId}/buy`, { goodId, count }),

  barterItem: (traderId: string, goodId: string, items: { itemId: string; count: number }[]) =>
    network.post(`/api/trader/${traderId}/barter`, { goodId, items }),
};
