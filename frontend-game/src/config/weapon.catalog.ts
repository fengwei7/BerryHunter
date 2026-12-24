import type {StashDisplayItem} from './item.catalog';
import {isArmorItemId, isBackpackItemId, resolveItemName} from './item.catalog';
import type {GridItem, LoadoutPreset} from '../data/types/save.types';

/**
 * 客户端武器目录：运行时由服务端 combat + loot 配置构建，不再在代码内维护第二份数值。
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
  maxDurability: number;
  repairCostPerPoint: number;
  ammoId: string;
  description: string;
}

export interface AmmoCatalogEntry {
  id: string;
  name: string;
  caliber: string;
  damageMultiplier: number;
  penetration: number;
  armorDamageMultiplier: number;
  fragmentationChance: number;
  fragmentationDamageMultiplier: number;
  spreadModifier: number;
  recoilModifier: number;
  noiseMultiplier: number;
  description: string;
}

let weaponCatalog: WeaponCatalogEntry[] = [];
let ammoCatalog: AmmoCatalogEntry[] = [];
let defaultLoadoutCodes: string[] = [];
let catalogLoaded = false;

export const MAX_RAID_WEAPONS = 2;
export const ACTIVE_PRESET_ID = 'active';

export function isWeaponCatalogLoaded(): boolean {
  return catalogLoaded;
}

export function getWeaponCatalog(): WeaponCatalogEntry[] {
  return weaponCatalog;
}

export function getDefaultLoadoutCodes(): string[] {
  return defaultLoadoutCodes;
}

export function getAmmoCatalog(): AmmoCatalogEntry[] {
  return ammoCatalog;
}

export function findAmmoCatalog(code: string): AmmoCatalogEntry | undefined {
  return ammoCatalog.find((ammo) => ammo.id === code);
}

export function compatibleAmmoForCaliber(caliber: string): AmmoCatalogEntry[] {
  return ammoCatalog.filter((ammo) => ammo.caliber === caliber);
}

export function findWeaponCatalog(code: string): WeaponCatalogEntry | undefined {
  return weaponCatalog.find((weapon) => weapon.code === code);
}

export function applyServerCombatConfig(combat: any, loot: any): void {
  const weapons = combat?.weapons ?? {};
  const ammos = combat?.ammos ?? {};
  const lootItems = loot?.items ?? {};
  const ammoEntries: AmmoCatalogEntry[] = [];
  for (const [id, raw] of Object.entries<any>(ammos)) {
    ammoEntries.push({
      id,
      name: raw?.name ?? id,
      caliber: raw?.caliber ?? '',
      damageMultiplier: Number(raw?.damageMultiplier ?? 1),
      penetration: Number(raw?.penetration ?? 0),
      armorDamageMultiplier: Number(raw?.armorDamageMultiplier ?? 1),
      fragmentationChance: Number(raw?.fragmentationChance ?? 0),
      fragmentationDamageMultiplier: Number(raw?.fragmentationDamageMultiplier ?? 1),
      spreadModifier: Number(raw?.spreadModifier ?? 1),
      recoilModifier: Number(raw?.recoilModifier ?? 1),
      noiseMultiplier: Number(raw?.noiseMultiplier ?? 1),
      description: raw?.description ?? '',
    });
  }
  ammoCatalog = ammoEntries;
  const ammoById = new Map(ammoEntries.map((ammo) => [ammo.id, ammo]));
  const entries: WeaponCatalogEntry[] = [];
  for (const [code, raw] of Object.entries<any>(weapons)) {
    const item = lootItems[code] ?? {};
    const tags: string[] = Array.isArray(item.tags) ? item.tags : [];
    let weaponType = '武器';
    if (tags.includes('rifle')) weaponType = '突击步枪';
    else if (tags.includes('smg')) weaponType = '冲锋枪';
    else if (tags.includes('pistol')) weaponType = '手枪';
    else if (tags.includes('sniper')) weaponType = '狙击步枪';
    else if (tags.includes('shotgun')) weaponType = '霰弹枪';
    const ammoId = raw?.ammoId ?? '';
    const ammoConfig = ammoById.get(ammoId);
    const ammoName: string = ammoConfig?.name ?? lootItems[ammoId]?.name ?? ammoId;
    entries.push({
      code,
      name: raw?.name ?? code,
      caliber: ammoConfig?.caliber ?? ammoName,
      weaponType,
      damage: Number(raw?.damage ?? 0),
      fireRateRpm: Number(raw?.fireRateRpm ?? 0),
      magazineSize: Number(raw?.magazineSize ?? 0),
      reserveAmmo: Number(raw?.reserveAmmo ?? 0),
      reloadSeconds: Number(raw?.reloadTicks ?? 0) / 60,
      spreadPerShotDegrees: Number(raw?.spreadPerShotDegrees ?? 0),
      maxSpreadDegrees: Number(raw?.maxSpreadDegrees ?? 0),
      recoilPerShotDegrees: Number(raw?.recoilPerShotDegrees ?? 0),
      maxRecoilDegrees: Number(raw?.maxRecoilDegrees ?? 0),
      maxDurability: Number(raw?.maxDurability ?? 100),
      repairCostPerPoint: Number(raw?.repairCostPerPoint ?? 0),
      ammoId,
      description: item.name ? `${item.name}（服务端配置）` : '',
    });
  }
  weaponCatalog = entries;
  defaultLoadoutCodes = Array.isArray(combat?.defaultLoadout) ? combat.defaultLoadout : [];
  catalogLoaded = true;
}

export function weaponInstanceCode(item: StashDisplayItem): string {
  return item.itemInstanceCode || item.id || item.itemId || '';
}

export interface AutomaticLoadoutSlot {
  weapon: WeaponCatalogEntry;
  item: StashDisplayItem;
}

export function countStashWeapons(stash: StashDisplayItem[]): Record<string, number> {
  const counts: Record<string, number> = {};
  for (const item of stash) {
    const code = item.itemId || item.id || '';
    if (!findWeaponCatalog(code)) continue;
    counts[code] = (counts[code] || 0) + 1;
  }
  return counts;
}

/** 按服务端 defaultLoadout 顺序自动挑选仓库武器（与后端 selectAutoByPriority 一致） */
export function selectAutomaticLoadout(stash: StashDisplayItem[]): AutomaticLoadoutSlot[] {
  const usedCodes = new Set<string>();
  const result: AutomaticLoadoutSlot[] = [];
  for (const weaponCode of defaultLoadoutCodes) {
    if (result.length >= MAX_RAID_WEAPONS) break;
    const weapon = findWeaponCatalog(weaponCode);
    if (!weapon) continue;
    const item = stash.find((candidate) => {
      const code = candidate.itemId || candidate.id || '';
      const instanceCode = weaponInstanceCode(candidate);
      return code === weapon.code && instanceCode && !usedCodes.has(instanceCode);
    });
    if (!item) continue;
    const instanceCode = weaponInstanceCode(item);
    usedCodes.add(instanceCode);
    result.push({ weapon, item });
  }
  return result;
}

/**
 * 按玩家选择 active 配装决定带入武器；预设失效时回退默认优先级自动带入。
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
      selected.push({ weapon, item });
    }
    if (selected.length > 0) return selected;
  }
  return selectAutomaticLoadout(stash);
}

/** 当前配装预设中的护甲（active 预设未指定护甲则不带；无 active 预设时自动选第一件可用护甲） */
export function selectRequestedArmor(stash: StashDisplayItem[], presets: LoadoutPreset[]): StashDisplayItem | null {
  const active = Array.isArray(presets) ? presets.find((preset) => preset.id === ACTIVE_PRESET_ID) : undefined;
  if (active && Array.isArray(active.items)) {
    for (const grid of active.items) {
      if (!isArmorItemId(grid.itemId)) continue;
      const item = stash.find((candidate) => {
        const candidateCode = weaponInstanceCode(candidate);
        const candidateItemId = candidate.itemId || candidate.id || '';
        return candidateItemId === grid.itemId && (!grid.id || grid.id === candidateCode);
      });
      if (item) return item;
    }
    return null;
  }
  return stash.find((item) => isArmorItemId(item.itemId || '')) || null;
}

/** 当前配装预设中的背包（active 预设未指定背包则不带；无 active 预设时自动选第一件可用背包） */
export function selectRequestedBackpack(stash: StashDisplayItem[], presets: LoadoutPreset[]): StashDisplayItem | null {
  const active = Array.isArray(presets) ? presets.find((preset) => preset.id === ACTIVE_PRESET_ID) : undefined;
  if (active && Array.isArray(active.items)) {
    for (const grid of active.items) {
      if (!isBackpackItemId(grid.itemId)) continue;
      const item = stash.find((candidate) => {
        const candidateCode = weaponInstanceCode(candidate);
        const candidateItemId = candidate.itemId || candidate.id || '';
        return candidateItemId === grid.itemId && (!grid.id || grid.id === candidateCode);
      });
      if (item) return item;
    }
    return null;
  }
  return stash.find((item) => isBackpackItemId(item.itemId || '')) || null;
}

export function buildActivePreset(
  selected: AutomaticLoadoutSlot[],
  armorItem?: StashDisplayItem | null,
  backpackItem?: StashDisplayItem | null,
): LoadoutPreset {
  const items: GridItem[] = selected.map((slot) => ({
    id: weaponInstanceCode(slot.item),
    itemId: slot.weapon.code,
    x: 0,
    y: 0,
    rotation: 0,
  }));
  if (armorItem) {
    items.push({
      id: weaponInstanceCode(armorItem),
      itemId: armorItem.itemId || '',
      x: 0,
      y: 0,
      rotation: 0,
    });
  }
  if (backpackItem) {
    items.push({
      id: weaponInstanceCode(backpackItem),
      itemId: backpackItem.itemId || '',
      x: 0,
      y: 0,
      rotation: 0,
    });
  }
  return { id: ACTIVE_PRESET_ID, name: '出击配装', items };
}

export function describeArmorSelection(stash: StashDisplayItem[], presets: LoadoutPreset[]): string {
  const armor = selectRequestedArmor(stash, presets);
  return armor ? resolveItemName(armor) : '';
}
