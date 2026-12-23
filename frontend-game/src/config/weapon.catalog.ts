import type {StashDisplayItem} from './item.catalog';

/**
 * 客户端武器展示目录（与服务端 CombatConfig 默认值保持一致）。
 * 注意：数值/武器的权威来源在服务端，新增武器时需同步更新本目录用于藏身处展示。
 */
export interface WeaponCatalogEntry {
  code: string;
  name: string;
  caliber: string;
  weaponType: string;
  damage: number;
  fireRateRpm: number;
  magazineSize: number;
  reserveAmmo: number;
  reloadSeconds: number;
  spreadPerShotDegrees: number;
  maxSpreadDegrees: number;
  recoilPerShotDegrees: number;
  maxRecoilDegrees: number;
  description: string;
  defaultCarried: boolean;
}

export const WEAPON_CATALOG: WeaponCatalogEntry[] = [
  {
    code: 'ak74m',
    name: 'AK-74M',
    caliber: '5.45×39',
    weaponType: '突击步枪',
    damage: 36,
    fireRateRpm: 650,
    magazineSize: 30,
    reserveAmmo: 90,
    reloadSeconds: 1.5,
    spreadPerShotDegrees: 0.12,
    maxSpreadDegrees: 1.2,
    recoilPerShotDegrees: 0.5,
    maxRecoilDegrees: 4.0,
    description: '默认主武器，首发完全精准；连续开火以向上后坐力抬升为主，随机散射仅轻微增大，停火约 0.6 秒后恢复首发精度。',
    defaultCarried: true,
  },
  {
    code: 'pm',
    name: 'PM 手枪',
    caliber: '9×18',
    weaponType: '手枪',
    damage: 18,
    fireRateRpm: 300,
    magazineSize: 8,
    reserveAmmo: 24,
    reloadSeconds: 1.0,
    spreadPerShotDegrees: 0.45,
    maxSpreadDegrees: 3.0,
    recoilPerShotDegrees: 0.3,
    maxRecoilDegrees: 1.8,
    description: '默认副武器，轻便自卫手枪，主武器换弹或近距离应急时使用。',
    defaultCarried: true,
  },
];

export const DEFAULT_WEAPON_LOADOUT = WEAPON_CATALOG
  .filter((weapon) => weapon.defaultCarried)
  .map((weapon) => weapon.name);

/** 战局最多自动带入武器数量（与后端 GameSaveServiceImpl.MAX_DEPLOYED_WEAPONS 一致） */
export const MAX_RAID_WEAPONS = 2;

export interface AutomaticLoadoutSlot {
  weapon: WeaponCatalogEntry;
  item: StashDisplayItem;
}

/** 统计仓库里的武器数量（按 itemId 匹配武器目录） */
export function countStashWeapons(stash: StashDisplayItem[]): Record<string, number> {
  const counts: Record<string, number> = {};
  for (const item of stash) {
    const code = item.itemId || item.id || '';
    if (!WEAPON_CATALOG.some((weapon) => weapon.code === code)) continue;
    counts[code] = (counts[code] || 0) + 1;
  }
  return counts;
}

/**
 * 按服务端规则模拟本次出击自动从仓库带入的武器：
 * 按目录顺序（AK-74M → PM 手枪）各取第一把未占用的仓库物品，最多 2 把。
 */
export function selectAutomaticLoadout(stash: StashDisplayItem[]): AutomaticLoadoutSlot[] {
  const usedCodes = new Set<string>();
  const result: AutomaticLoadoutSlot[] = [];
  for (const weapon of WEAPON_CATALOG) {
    if (result.length >= MAX_RAID_WEAPONS) break;
    const item = stash.find((candidate) => {
      const code = candidate.itemId || candidate.id || '';
      const instanceCode = candidate.itemInstanceCode || candidate.id || '';
      return code === weapon.code && !usedCodes.has(instanceCode);
    });
    if (!item) continue;
    const instanceCode = item.itemInstanceCode || item.id || weapon.code;
    usedCodes.add(instanceCode);
    result.push({ weapon, item });
  }
  return result;
}

export function findWeaponCatalog(code: string): WeaponCatalogEntry | undefined {
  return WEAPON_CATALOG.find((weapon) => weapon.code === code);
}
