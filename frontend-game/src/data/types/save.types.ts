/**
 * 存档类型定义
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
