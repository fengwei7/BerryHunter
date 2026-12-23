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
    description: '默认主武器，中近距离火力稳定，30 发弹匣搭配 90 发备弹。',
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
    description: '默认副武器，轻便自卫手枪，主武器换弹或近距离应急时使用。',
    defaultCarried: true,
  },
];

export const DEFAULT_WEAPON_LOADOUT = WEAPON_CATALOG
  .filter((weapon) => weapon.defaultCarried)
  .map((weapon) => weapon.name);

export function findWeaponCatalog(code: string): WeaponCatalogEntry | undefined {
  return WEAPON_CATALOG.find((weapon) => weapon.code === code);
}
