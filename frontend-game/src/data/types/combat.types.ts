/**
 * 战斗类型定义
 */

export interface DamageEvent {
  sourceId: string;
  targetId: string;
  damage: number;
  limb: Limb;
  ammoId: string;
  penetration: number;
  isCritical: boolean;
  hitPosition: { x: number; y: number };
}

export type Limb = 'head' | 'thorax' | 'stomach' | 'left_arm' | 'right_arm' | 'left_leg' | 'right_leg';

export interface HitResult {
  hit: boolean;
  limb?: Limb;
  damageDealt: number;
  damageAbsorbed: number;
  armorDamage: number;
  penetration: boolean;
  ricochet: boolean;
}

export interface FireEvent {
  originId: string;
  weaponId: string;
  ammoId: string;
  originPosition: { x: number; y: number };
  angle: number;
  spread: number;
}

export interface RecoilPattern {
  vertical: number[];
  horizontal: number[];
}

export interface BallisticsResult {
  hitPoint: { x: number; y: number };
  distance: number;
  penetratedObjects: string[];
  finalDamage: number;
  finalPenetration: number;
}
