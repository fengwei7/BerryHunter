/**
 * 存档类型定义
 *
 * 后端 HideoutVO 返回 JSON 字符串字段（stashItems / facilityLevels / loadoutPresets / skills / stats），
 * SaveManager 负责 parse 后存入前端状态。
 */

export interface HideoutData {
  userCode: string;
  version: number;
  rubles: number;
  hideoutLevel: number;
  facilityLevels: Record<string, number>;
  safeBoxSize: number;
  stash: GridItem[];
  loadoutPresets: LoadoutPreset[];
  healthMax: number;
  staminaMax: number;
  carryWeightMax: number;
  skills: PlayerSkills;
  stats: PlayerStats;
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
  loadoutPresets?: LoadoutPreset[];
  safeBoxSize?: number;
}

export interface PlayerSkills {
  endurance: number;
  strength: number;
  assaultRifle: number;
  sniper: number;
  pistol: number;
  scavenging: number;
  medical: number;
}

export interface PlayerStats {
  totalRaids: number;
  successfulExtracts: number;
  deaths: number;
  totalKillsAi: number;
  totalKillsPlayer: number;
  totalLootValue: number;
}
