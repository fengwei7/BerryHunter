/**
 * 实体类型定义
 */

export interface Position {
  x: number;
  y: number;
}

export interface EntityData {
  id: string;
  type: EntityType;
  position: Position;
  rotation: number;
}

export type EntityType = 'player' | 'enemy' | 'container' | 'projectile' | 'item';

export interface PlayerData extends EntityData {
  type: 'player';
  health: number;
  maxHealth: number;
  limbHealth: Record<string, number>;
  stamina: number;
  maxStamina: number;
  speed: number;
  state: PlayerState;
  inventory: ItemInstanceData[];
  equippedWeapon?: string;
}

export type PlayerState = 'idle' | 'walk' | 'run' | 'crouch' | 'jump' | 'fall' | 'ads' | 'reload';

export interface EnemyData extends EntityData {
  type: 'enemy';
  enemyType: EnemyType;
  health: number;
  maxHealth: number;
  aiState: AIState;
  targetId?: string;
  equipment: ItemInstanceData[];
}

export type EnemyType = 'scav' | 'raider' | 'sniper' | 'boss';

export type AIState = 'idle' | 'patrol' | 'alerted' | 'investigate' | 'combat' | 'flee' | 'dead';

export interface ContainerData extends EntityData {
  type: 'container';
  containerType: ContainerType;
  items: ItemInstanceData[];
  isLooted: boolean;
  isLocked: boolean;
  lockDifficulty?: number;
}

export type ContainerType =
  | 'drawer'
  | 'weapon_box'
  | 'safe'
  | 'body'
  | 'crate'
  | 'medical_box'
  | 'ammo_box';

export interface ProjectileData extends EntityData {
  type: 'projectile';
  originId: string;
  ammoId: string;
  damage: number;
  penetration: number;
  distanceTraveled: number;
  maxDistance: number;
}

export interface ItemInstanceData {
  id: string;
  itemId: string;
  gridPos?: { x: number; y: number; rotation: number };
}
