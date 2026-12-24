import type {StashDisplayItem} from './item.catalog';
import type {GridItem, LoadoutPreset} from '../data/types/save.types';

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
    code: 'm4a1',
    name: 'M4A1',
    caliber: '5.56×45',
    weaponType: '突击步枪',
    damage: 32,
    fireRateRpm: 750,
    magazineSize: 30,
    reserveAmmo: 120,
    reloadSeconds: 1.33,
    spreadPerShotDegrees: 0.08,
    maxSpreadDegrees: 0.9,
    recoilPerShotDegrees: 0.35,
    maxRecoilDegrees: 2.8,
    description: '高射速 5.56 步枪，首发精准，连发后坐力与散射增长较温和。',
    defaultCarried: false,
  },
  {
    code: 'mp5',
    name: 'MP5',
    caliber: '9×19',
    weaponType: '冲锋枪',
    damage: 22,
    fireRateRpm: 800,
    magazineSize: 30,
    reserveAmmo: 120,
    reloadSeconds: 1.25,
    spreadPerShotDegrees: 0.18,
    maxSpreadDegrees: 2.2,
    recoilPerShotDegrees: 0.22,
    maxRecoilDegrees: 1.6,
    description: '高射速冲锋枪，30 发弹匣，中近距离压制力强但单发伤害偏低。',
    defaultCarried: false,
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
export const ACTIVE_PRESET_ID = 'active';

export function weaponInstanceCode(item: StashDisplayItem): string {
  return item.itemInstanceCode || item.id || item.itemId || '';
}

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
    if (!weapon.defaultCarried) continue;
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

/**
 * 按玩家选择的“active”配装预设决定带入武器；没有预设或预设失效时回退到默认优先级自动带入。
 */
export function selectRequestedLoadout(stash: StashDisplayItem[], presets: LoadoutPreset[]): AutomaticLoadoutSlot[] {
  const active = Array.isArray(presets) ? presets.find((preset) => preset.id === ACTIVE_PRESET_ID) : undefined;
  if (active && Array.isArray(active.items)) {
    const selected: AutomaticLoadoutSlot[] = [];
    const usedCodes = new Set<string>();
    for (const grid of active.items) {
      if (selected.length >= MAX_RAID_WEAPONS) break;
      const item = stash.find((candidate) => {
        const candidateCode = weaponInstanceCode(candidate);
        const candidateItemId = candidate.itemId || candidate.id || '';
        return candidateItemId === grid.itemId && (!grid.id || grid.id === candidateCode);
      });
      if (!item) continue;
      const weapon = findWeaponCatalog(item.itemId || '');
      if (!weapon) continue;
      const instanceCode = weaponInstanceCode(item);
      if (!instanceCode || usedCodes.has(instanceCode)) continue;
      usedCodes.add(instanceCode);
      selected.push({weapon, item});
    }
    if (selected.length > 0) return selected;
  }
  return selectAutomaticLoadout(stash);
}

/** 将界面选择结果转为保存到 loadoutPresets 的 active 预设 */
export function buildActivePreset(selected: AutomaticLoadoutSlot[]): LoadoutPreset {
  const items: GridItem[] = selected.map((slot) => ({
    id: weaponInstanceCode(slot.item),
    itemId: slot.weapon.code,
    x: 0,
    y: 0,
    rotation: 0,
  }));
  return { id: ACTIVE_PRESET_ID, name: '出击配装', items };
}
