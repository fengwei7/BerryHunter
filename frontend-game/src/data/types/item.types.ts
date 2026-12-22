/**
 * 物品类型定义
 */

export interface ItemDef {
  id: string;
  name: string;
  description: string;
  category: ItemCategory;
  gridSize: { w: number; h: number };
  weight: number;
  value: number;
  icon?: string;
}

export type ItemCategory =
  | 'weapon'
  | 'ammo'
  | 'armor'
  | 'helmet'
  | 'backpack'
  | 'medical'
  | 'food'
  | 'tool'
  | 'material'
  | 'misc';

export interface WeaponDef extends ItemDef {
  category: 'weapon';
  weaponType: WeaponType;
  caliber: string;
  fireRate: number; // RPM
  ergonomics: number;
  recoilVertical: number;
  recoilHorizontal: number;
  velocity: number;
  modSlots: Record<string, ModSlotDef>;
}

export type WeaponType =
  | 'pistol'
  | 'smg'
  | 'rifle'
  | 'sniper'
  | 'shotgun'
  | 'melee';

export interface ModSlotDef {
  compatible: string[]; // 兼容的配件 ID 列表
}

export interface AttachmentDef extends ItemDef {
  category: 'tool'; // 配件归类为 tool
  attachmentType: AttachmentType;
  modifiers: StatModifiers;
}

export type AttachmentType =
  | 'muzzle'
  | 'sight'
  | 'handguard'
  | 'stock'
  | 'magazine'
  | 'grip'
  | 'tactical';

export interface AmmoDef extends ItemDef {
  category: 'ammo';
  caliber: string;
  damage: number;
  penetration: number;
  armorDamage: number;
  fragmentationChance: number;
  subsonic: boolean;
}

export interface ArmorDef extends ItemDef {
  category: 'armor' | 'helmet';
  armorClass: number; // 1 ~ 6
  durability: number;
  coverage: BodyPart[];
  speedPenalty: number;
  turnPenalty: number;
}

export type BodyPart = 'head' | 'thorax' | 'stomach' | 'arms' | 'legs';

export interface StatModifiers {
  ergonomics?: number;
  recoilVertical?: number;
  recoilHorizontal?: number;
  velocity?: number;
  spread?: number;
  damage?: number;
  noise?: number;
}

// 运行时物品实例
export interface ItemInstance {
  id: string; // 运行时唯一 ID
  itemId: string; // 引用 ItemDef.id
  gridPos?: { x: number; y: number; rotation: number };
  installedMods?: Record<string, string>; // slot -> attachmentId
  currentDurability?: number;
  currentAmmo?: number;
}
