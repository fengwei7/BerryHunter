/**
 * 物品展示目录：由服务端 loot 配置表动态填充，不在前端复制物品数值/名称来源。
 */
export interface StashDisplayItem {
  id?: string;
  itemId?: string;
  itemInstanceCode?: string;
  name?: string;
  category?: string;
  weight?: number;
  gridWidth?: number;
  gridHeight?: number;
  count?: number;
  durability?: number;
  mods?: string[];
  affixes?: Array<{ name?: string; flavorText?: string }>;
}

export interface ItemCatalogEntry {
  id: string;
  name: string;
  category: string;
  tags: string[];
  storageSlots: number;
}

const itemCatalog = new Map<string, ItemCatalogEntry>();

export function applyServerLootConfig(loot: any): void {
  itemCatalog.clear();
  const items = loot?.items ?? {};
  for (const [itemId, raw] of Object.entries<any>(items)) {
    itemCatalog.set(itemId, {
      id: itemId,
      name: raw?.name ?? itemId,
      category: raw?.category ?? '',
      tags: Array.isArray(raw?.tags) ? raw.tags : [],
      storageSlots: Number(raw?.storageSlots ?? 0),
    });
  }
}

export function getItemCatalogEntry(itemId: string): ItemCatalogEntry | undefined {
  return itemCatalog.get(itemId);
}

export function isArmorItemId(itemId: string | undefined): boolean {
  if (!itemId) return false;
  const entry = itemCatalog.get(itemId);
  return entry?.category === 'ARMOR';
}

export function getItemCategory(itemId: string | undefined): string {
  if (!itemId) return '';
  return itemCatalog.get(itemId)?.category ?? '';
}

export function isBackpackItemId(itemId: string | undefined): boolean {
  return getItemCategory(itemId) === 'BACKPACK';
}

export function getItemStorageSlots(itemId: string | undefined): number {
  if (!itemId) return 0;
  return itemCatalog.get(itemId)?.storageSlots ?? 0;
}

export function resolveItemName(item: StashDisplayItem): string {
  const code = item.itemId || item.id || '';
  const catalogName = itemCatalog.get(code)?.name;
  if (catalogName) return catalogName;
  if (item.name) return item.name;
  return code || '未知物品';
}
