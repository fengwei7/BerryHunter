import {ConfigAPI} from '../api/config.api';
import {applyServerLootConfig} from './item.catalog';
import {applyServerCombatConfig, isWeaponCatalogLoaded} from './weapon.catalog';

let loading: Promise<void> | null = null;

function parseContent(row: any): any {
  const content = row?.content ?? row;
  if (typeof content === 'string') {
    return JSON.parse(content);
  }
  return content;
}

/** 拉取服务端 combat/loot 配置并刷新客户端展示目录（武器、物品、护甲分类等） */
export async function loadGameClientConfig(force = false): Promise<void> {
  if (!force && isWeaponCatalogLoaded()) return;
  if (!force && loading) return loading;
  loading = (async () => {
    const [combatRow, lootRow] = await Promise.all([
      ConfigAPI.getByName('combat'),
      ConfigAPI.getByName('loot'),
    ]);
    const combat = parseContent(combatRow);
    const loot = parseContent(lootRow);
    applyServerLootConfig(loot);
    applyServerCombatConfig(combat, loot);
  })().catch((error) => {
    loading = null;
    throw error;
  });
  await loading;
}
