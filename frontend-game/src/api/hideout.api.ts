import {NetworkManager} from '../core/NetworkManager';

export interface TraderGoodVO {
  itemId: string;
  name: string;
  category: string;
  buyPrice: number;
  sellPrice: number;
}

export interface TraderCatalogVO {
  rubles: number;
  goods: TraderGoodVO[];
}

export interface WeaponModVO {
  id: string;
  name: string;
  description: string;
  slot: string;
  allowedWeapons: string[];
  costRubles: number;
  damageDelta: number;
  magazineSizeDelta: number;
  reloadTicksDelta: number;
  spreadDegreesDelta: number;
  spreadPerShotDegreesDelta: number;
  maxSpreadDegreesDelta: number;
  recoilPerShotDegreesDelta: number;
  maxRecoilDegreesDelta: number;
}

export interface WeaponDurabilityVO {
  weaponCode: string;
  name: string;
  maxDurability: number;
  repairCostPerPoint: number;
}

export interface ArmorDurabilityVO {
  armorCode: string;
  name: string;
  armorClass: number;
  maxDurability: number;
  headProtection: boolean;
  torsoProtection: boolean;
  repairCostPerPoint: number;
}

export interface WorkbenchCatalogVO {
  rubles: number;
  mods: WeaponModVO[];
  weapons: WeaponDurabilityVO[];
  armors: ArmorDurabilityVO[];
}

const network = NetworkManager.getInstance();

export const HideoutFacilityAPI = {
  traderCatalog: () => network.get<TraderCatalogVO>('/api/game/trader/catalog'),
  buyFromTrader: (itemId: string) => network.post<unknown>('/api/game/trader/buy', {itemId}),
  sellToTrader: (itemInstanceCode: string) => network.post<unknown>('/api/game/trader/sell', {itemInstanceCode}),

  workbenchMods: () => network.get<WorkbenchCatalogVO>('/api/game/workbench/mods'),
  installMod: (itemInstanceCode: string, modId: string) =>
    network.post<unknown>('/api/game/workbench/install', {itemInstanceCode, modId}),
  removeMod: (itemInstanceCode: string, modId: string) =>
    network.post<unknown>('/api/game/workbench/remove', {itemInstanceCode, modId}),
  repairWeapon: (itemInstanceCode: string) =>
    network.post<unknown>('/api/game/workbench/repair', {itemInstanceCode}),
};
