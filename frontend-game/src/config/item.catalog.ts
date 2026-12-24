/**
 * 物品展示名称与兼容解析（兼容 GridItem 与结算写入的 ItemInstance 结构）。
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
  affixes?: Array<{ name?: string; flavorText?: string }>;
}

export const ITEM_DISPLAY_NAMES: Record<string, string> = {
  ak74m: 'AK-74M',
  pm: 'PM 手枪',
  m4a1: 'M4A1',
  mp5: 'MP5',
  ammo_556: '5.56 弹药',
  ammo_919: '9×19 弹药',
  bandage: '绷带',
  ammo_545: '5.45 弹药',
  ammo_918: '9×18 弹药',
  gold_chain: '金链',
  hard_drive: '硬盘',
  dog_tag_scav: 'Scav 狗牌',
  dog_tag_boss: 'Boss 狗牌',
};

export function resolveItemName(item: StashDisplayItem): string {
  if (item.name) return item.name;
  const code = item.itemId || item.id || '';
  return ITEM_DISPLAY_NAMES[code] || code || '未知物品';
}
