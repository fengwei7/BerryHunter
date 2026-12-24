import Phaser from 'phaser';
import '../styles/hideout.css';
import {GameManager, SceneKey} from '../core/GameManager';
import {AudioManager} from '../core/AudioManager';
import {SaveManager} from '../core/SaveManager';
import {hideoutStore} from '../stores/hideout.store';
import {playerStore} from '../stores/player.store';
import {
  ACTIVE_PRESET_ID,
  MAX_RAID_WEAPONS,
  buildActivePreset,
  countStashWeapons,
  findAmmoCatalog,
  findWeaponCatalog,
  getWeaponCatalog,
  isWeaponCatalogLoaded,
  selectAutomaticLoadout,
  weaponInstanceCode,
  type AutomaticLoadoutSlot,
} from '../config/weapon.catalog';
import {loadGameClientConfig} from '../config/game-config';
import type {LoadoutPreset} from '../data/types/save.types';
import {
  HideoutFacilityAPI,
  type TraderCatalogVO,
  type WeaponModVO,
  type WorkbenchCatalogVO,
} from '../api/hideout.api';
import {
  getItemCategory,
  getItemStorageSlots,
  isArmorItemId,
  isBackpackItemId,
  resolveItemName,
  type StashDisplayItem,
} from '../config/item.catalog';

interface EquippedState {
  weapons: AutomaticLoadoutSlot[];
  armor: StashDisplayItem | null;
  backpack: StashDisplayItem | null;
}

/**
 * HideoutScene — 藏身处集成指挥台
 * 左侧「身上的装备」（武器槽/护甲胸挂/背包），右侧「仓库」；点击即可穿脱搭配。
 * 工作台、商人以弹窗提供改装/维修与买卖。
 */
export class HideoutScene extends Phaser.Scene {
  private root: HTMLDivElement | null = null;
  private workbenchCatalog: WorkbenchCatalogVO | null = null;
  private traderCatalog: TraderCatalogVO | null = null;
  private workbenchSelectedCode: string | null = null;
  private traderOpen = false;
  private workbenchOpen = false;
  private configLoadPending = false;
  private notice: { text: string; ok: boolean } | null = null;
  private keyHandler: ((event: KeyboardEvent) => void) | null = null;

  constructor() {
    super({ key: SceneKey.HIDEOUT });
  }

  create(): void {
    this.cameras.main.setBackgroundColor('#0b0d10');
    this.destroyUi();
    AudioManager.setScene(this);

    if (!isWeaponCatalogLoaded() && !this.configLoadPending) {
      this.configLoadPending = true;
      void loadGameClientConfig().then(() => {
        this.configLoadPending = false;
        if (this.scene.isActive()) this.renderAll();
      }).catch((e) => {
        console.error('[HideoutScene] Load server game config failed', e);
        this.configLoadPending = false;
        this.setNotice('加载服务端配置失败，请检查后端或重新登录', false);
      });
    }

    const saveData = SaveManager.getSaveData();
    if (saveData) {
      hideoutStore.getState().initFromSave(saveData);
      playerStore.getState().initFromSave(saveData);
    }

    this.keyHandler = (event: KeyboardEvent) => {
      if (event.key !== 'Escape') return;
      if (this.traderOpen) {
        this.traderOpen = false;
        this.renderAll();
      } else if (this.workbenchOpen) {
        this.workbenchOpen = false;
        this.renderAll();
      }
    };
    document.addEventListener('keydown', this.keyHandler);

    this.renderAll();
    void this.ensureWorkbenchCatalog();
  }

  private setNotice(text: string, ok: boolean): void {
    this.notice = { text, ok };
    this.renderAll();
  }

  private async ensureWorkbenchCatalog(): Promise<void> {
    if (this.workbenchCatalog) return;
    try {
      this.workbenchCatalog = await HideoutFacilityAPI.workbenchMods();
      if (this.scene.isActive()) this.renderAll();
    } catch (error: any) {
      if (this.scene.isActive()) {
        this.setNotice(`加载工作台配置失败：${this.errorText(error)}`, false);
      }
    }
  }

  private async ensureTraderCatalog(): Promise<void> {
    if (this.traderCatalog) return;
    try {
      this.traderCatalog = await HideoutFacilityAPI.traderCatalog();
      if (this.scene.isActive()) this.renderAll();
    } catch (error: any) {
      if (this.scene.isActive()) this.setNotice(`加载商人目录失败：${this.errorText(error)}`, false);
    }
  }

  private async reloadSaveAfterAction(): Promise<void> {
    const data = await SaveManager.loadSave();
    hideoutStore.getState().initFromSave(data);
    playerStore.getState().initFromSave(data);
  }

  private errorText(error: any): string {
    return error?.response?.data?.message || error?.message || '请稍后重试';
  }

  private stash(): StashDisplayItem[] {
    return (SaveManager.getSaveData()?.stash ?? []) as StashDisplayItem[];
  }

  /** 解析当前身上装备：优先 active 配装预设，无预设时展示默认推荐装备 */
  private resolveEquipped(stash: StashDisplayItem[], presets: LoadoutPreset[]): EquippedState {
    const active = presets.find((preset) => preset.id === ACTIVE_PRESET_ID);
    if (active && Array.isArray(active.items)) {
      const weapons: AutomaticLoadoutSlot[] = [];
      let armor: StashDisplayItem | null = null;
      let backpack: StashDisplayItem | null = null;
      const used = new Set<string>();
      for (const grid of active.items) {
        const item = stash.find((candidate) => {
          const candidateCode = weaponInstanceCode(candidate);
          const candidateItemId = candidate.itemId || candidate.id || '';
          return candidateItemId === grid.itemId && (!grid.id || grid.id === candidateCode);
        });
        if (!item) continue;
        const code = weaponInstanceCode(item);
        if (!code || used.has(code)) continue;
        const itemId = item.itemId || '';
        const weapon = findWeaponCatalog(itemId);
        if (weapon && weapons.length < MAX_RAID_WEAPONS) {
          used.add(code);
          weapons.push({ weapon, item });
        } else if (isArmorItemId(itemId) && !armor) {
          used.add(code);
          armor = item;
        } else if (isBackpackItemId(itemId) && !backpack) {
          used.add(code);
          backpack = item;
        }
      }
      return { weapons, armor, backpack };
    }
    const weapons = selectAutomaticLoadout(stash);
    const usedCodes = new Set(weapons.map((slot) => weaponInstanceCode(slot.item)));
    const armor = stash.find((item) =>
      isArmorItemId(item.itemId || '') && !usedCodes.has(weaponInstanceCode(item))) || null;
    const backpack = stash.find((item) =>
      isBackpackItemId(item.itemId || '') && !usedCodes.has(weaponInstanceCode(item))) || null;
    return { weapons, armor, backpack };
  }

  private equippedCodes(equipped: EquippedState): Set<string> {
    const codes = new Set<string>();
    for (const slot of equipped.weapons) codes.add(weaponInstanceCode(slot.item));
    if (equipped.armor) codes.add(weaponInstanceCode(equipped.armor));
    if (equipped.backpack) codes.add(weaponInstanceCode(equipped.backpack));
    return codes;
  }

  private renderAll(): void {
    this.root?.remove();
    this.root = null;
    const container = document.getElementById('game-container') || document.body;
    const saveData = SaveManager.getSaveData();
    const root = document.createElement('div');
    root.id = 'bh-hideout';
    root.className = 'bh-hideout';

    const allStash = this.stash();
    const presets = saveData?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(allStash, presets);
    const equippedCodes = this.equippedCodes(equipped);
    const stashOnly = allStash.filter((item) => !equippedCodes.has(weaponInstanceCode(item)));
    const equippedCount = equipped.weapons.length + (equipped.armor ? 1 : 0) + (equipped.backpack ? 1 : 0);

    // ---------- 顶栏 ----------
    const topbar = document.createElement('header');
    topbar.className = 'bh-topbar';
    const brand = document.createElement('div');
    brand.className = 'bh-brand';
    brand.innerHTML = '<span class="logo">BERRY HUNT</span><span class="sub">HIDEOUT / 藏身处</span>';
    topbar.appendChild(brand);

    const resources = document.createElement('div');
    resources.className = 'bh-resources';
    resources.innerHTML = `
      <span>卢布 <b>₽ ${saveData?.rubles ?? 0}</b></span>
      <span>身上 <b>${equippedCount}</b> 件</span>
      <span>仓库 <b>${stashOnly.length}</b> 件</span>
      <span class="hp">HP <b>${saveData?.healthMax ?? 100}</b></span>
      <span class="sta">STA <b>${saveData?.staminaMax ?? 100}</b></span>`;
    topbar.appendChild(resources);

    const actions = document.createElement('div');
    actions.className = 'bh-actions';
    const workbenchBtn = this.button('🔧 工作台', () => {
      this.workbenchOpen = true;
      this.traderOpen = false;
      if (!this.workbenchCatalog) void this.ensureWorkbenchCatalog();
      this.renderAll();
    });
    const traderBtn = this.button('💰 商人', () => {
      this.traderOpen = true;
      this.workbenchOpen = false;
      if (!this.traderCatalog) void this.ensureTraderCatalog();
      this.renderAll();
    });
    const multiBtn = this.button('👥 多人匹配', () => {
      GameManager.getInstance().switchScene(SceneKey.GAME, {
        mapTemplateCode: 'factory',
        mapSeed: `duo_${Date.now()}`,
        durationSeconds: 1800,
        matchmaking: true,
        maxPlayers: 2,
      });
    });
    const deployBtn = this.button('⚔️ 出发', () => this.openDeploy(), 'primary');
    actions.append(workbenchBtn, traderBtn, multiBtn, deployBtn);
    topbar.appendChild(actions);
    root.appendChild(topbar);

    if (this.notice) {
      const notice = document.createElement('div');
      notice.className = `bh-notice ${this.notice.ok ? 'ok' : 'err'}`;
      notice.textContent = this.notice.text;
      root.appendChild(notice);
      this.notice = null;
    }

    // ---------- 两栏：身上装备 / 仓库 ----------
    const grid = document.createElement('main');
    grid.className = 'bh-grid';
    grid.append(
      this.renderEquipmentColumn(equipped, stashOnly),
      this.renderStashColumn(stashOnly),
    );
    root.appendChild(grid);

    if (this.traderOpen) root.appendChild(this.renderTraderModal());
    if (this.workbenchOpen) root.appendChild(this.renderWorkbenchModal());

    container.appendChild(root);
    this.root = root;
  }

  private button(text: string, onClick: () => void, extraClass = ''): HTMLButtonElement {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `bh-btn ${extraClass}`.trim();
    btn.textContent = text;
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      onClick();
    });
    return btn;
  }

  private card(title: string, meta: string, body: HTMLElement): HTMLElement {
    const card = document.createElement('section');
    card.className = 'bh-card';
    const head = document.createElement('div');
    head.className = 'bh-card-head';
    const titleSpan = document.createElement('span');
    titleSpan.textContent = title;
    const metaSpan = document.createElement('span');
    metaSpan.className = 'meta';
    metaSpan.textContent = meta;
    head.append(titleSpan, metaSpan);
    card.append(head, body);
    return card;
  }

  private sectionTitle(text: string): HTMLDivElement {
    const div = document.createElement('div');
    div.className = 'bh-section-title';
    div.textContent = text;
    return div;
  }

  // ==================== 身上的装备 ====================
  private renderEquipmentColumn(equipped: EquippedState, stashOnly: StashDisplayItem[]): HTMLElement {
    const body = document.createElement('div');
    body.className = 'bh-card-body';
    const total = equipped.weapons.length + (equipped.armor ? 1 : 0) + (equipped.backpack ? 1 : 0);
    const summary = document.createElement('div');
    summary.className = 'bh-hint';
    summary.innerHTML = `当前装备 <span class="bh-chip blue">${total} 件</span>`
      + `武器 ${equipped.weapons.length}/${MAX_RAID_WEAPONS} · 点击右侧仓库物品的 [装备] 穿上，点击左侧 [卸下] 放回仓库`;
    body.appendChild(summary);

    // 武器槽
    body.appendChild(this.sectionTitle(`武器槽位（${equipped.weapons.length}/${MAX_RAID_WEAPONS}）`));
    for (let i = 0; i < MAX_RAID_WEAPONS; i++) {
      const slot = equipped.weapons[i];
      if (!slot) {
        const empty = document.createElement('div');
        empty.className = 'bh-slot-empty';
        empty.textContent = `槽位 ${i + 1} · 空（从右侧仓库装备武器）`;
        body.appendChild(empty);
        continue;
      }
      const item = slot.item;
      const weapon = slot.weapon;
      const row = document.createElement('div');
      row.className = 'bh-row green-border';
      const main = document.createElement('div');
      main.className = 'main';
      const durability = item.durability != null ? ` · 耐久 ${Number(item.durability).toFixed(1)}` : '';
      const mods = this.extractItemMods(item);
      main.innerHTML = `<div>槽位 ${i + 1} · ${this.escape(weapon.name)}${durability}</div>`
        + `<div class="sub">[${this.escape(weaponInstanceCode(item))}] ${this.escape(weapon.weaponType)}`
        + ` · ${this.escape(weapon.caliber)} · 伤害 ${weapon.damage} · ${weapon.magazineSize} 发弹匣`
        + `${mods.length > 0 ? ` · 配件 ${mods.length}` : ''}</div>`;
      row.appendChild(main);
      row.appendChild(this.button('卸下', () => this.unequipWeapon(weaponInstanceCode(item)), 'small danger'));
      body.appendChild(row);
    }

    // 护甲 / 胸挂
    body.appendChild(this.sectionTitle('护甲 / 胸挂'));
    if (equipped.armor) {
      const item = equipped.armor;
      const slots = getItemStorageSlots(item.itemId || '');
      const row = document.createElement('div');
      row.className = 'bh-row green-border';
      const main = document.createElement('div');
      main.className = 'main';
      const durability = item.durability != null ? ` · 耐久 ${Number(item.durability).toFixed(1)}` : '';
      main.innerHTML = `<div>${this.escape(resolveItemName(item))}${durability}</div>`
        + `<div class="sub">[${this.escape(weaponInstanceCode(item))}]`
        + ` · 胸挂存储 ${slots} 格${slots > 0 ? '（后续开放）' : ''}</div>`;
      row.appendChild(main);
      row.appendChild(this.button('卸下', () => this.unequipArmor(), 'small danger'));
      body.appendChild(row);
    } else {
      const empty = document.createElement('div');
      empty.className = 'bh-slot-empty';
      empty.textContent = '未装备护甲 / 胸挂（后续胸挂将提供存储空间）';
      body.appendChild(empty);
    }

    // 背包
    body.appendChild(this.sectionTitle('背包'));
    if (equipped.backpack) {
      const item = equipped.backpack;
      const slots = getItemStorageSlots(item.itemId || '');
      const row = document.createElement('div');
      row.className = 'bh-row green-border';
      const main = document.createElement('div');
      main.className = 'main';
      main.innerHTML = `<div>${this.escape(resolveItemName(item))}</div>`
        + `<div class="sub">[${this.escape(weaponInstanceCode(item))}] · 背包存储 ${slots} 格</div>`;
      row.appendChild(main);
      row.appendChild(this.button('卸下', () => this.unequipBackpack(), 'small danger'));
      body.appendChild(row);
    } else {
      const empty = document.createElement('div');
      empty.className = 'bh-slot-empty';
      empty.textContent = '未装备背包（从右侧仓库装备）';
      body.appendChild(empty);
    }

    // 随身存储空间
    body.appendChild(this.sectionTitle('随身存储空间'));
    const armorSlots = equipped.armor ? getItemStorageSlots(equipped.armor.itemId || '') : 0;
    const backpackSlots = equipped.backpack ? getItemStorageSlots(equipped.backpack.itemId || '') : 0;
    const storage = document.createElement('div');
    storage.className = 'bh-hint';
    storage.innerHTML = `胸挂存储 <b>${armorSlots}</b> 格 · 背包存储 <b>${backpackSlots}</b> 格`
      + `（共 ${armorSlots + backpackSlots} 格，局内携带空间后续开放）`;
    body.appendChild(storage);

    // 随行物资
    body.appendChild(this.sectionTitle('出击随行物资（自动从仓库携带）'));
    const calibers = new Set(equipped.weapons.map((slot) => slot.weapon.caliber));
    const supplyParts: string[] = [];
    for (const item of stashOnly) {
      const itemId = item.itemId || '';
      const ammo = findAmmoCatalog(itemId);
      const compatibleAmmo = !!ammo && calibers.has(ammo.caliber);
      const medical = getItemCategory(itemId) === 'MEDICAL';
      if (!compatibleAmmo && !medical) continue;
      supplyParts.push(`${resolveItemName(item)} ×${item.count ?? 1}`);
    }
    const supply = document.createElement('div');
    supply.className = 'bh-hint';
    supply.textContent = supplyParts.length > 0
      ? supplyParts.join('、')
      : '仓库中没有可自动携带的同口径弹药或医疗物品';
    body.appendChild(supply);

    body.appendChild(this.sectionTitle('损耗规则'));
    const rules = document.createElement('div');
    rules.className = 'bh-hint';
    rules.textContent = '阵亡/迷失会丢失带入武器、护甲与弹药；撤离/中止保留装备并回写耐久与剩余弹药。';
    body.appendChild(rules);

    return this.card('🪖 身上的装备 EQUIPMENT', `${total} 件装备`, body);
  }

  // ==================== 仓库 ====================
  private renderStashColumn(stash: StashDisplayItem[]): HTMLElement {
    const body = document.createElement('div');
    body.className = 'bh-card-body';
    const weapons = countStashWeapons(stash);
    const armorCount = stash.filter((i) => isArmorItemId(i.itemId || '')).length;
    const backpackCount = stash.filter((i) => isBackpackItemId(i.itemId || '')).length;
    const ammoRounds = stash.filter((i) => (i.itemId || '').startsWith('ammo_'))
      .reduce((sum, i) => sum + (i.count || 1), 0);
    const summary = document.createElement('div');
    summary.className = 'bh-hint';
    summary.textContent = `武器 ${Object.values(weapons).reduce((a, b) => a + b, 0)} · 护甲 ${armorCount}`
      + ` · 背包 ${backpackCount} · 弹药 ${ammoRounds} 发 · 总物品 ${stash.length}`;
    body.appendChild(summary);

    body.appendChild(this.sectionTitle('仓库物品（未装备）'));
    if (stash.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库为空。战局带出物品会自动存入这里。';
      body.appendChild(empty);
      return this.card('📦 仓库 STASH', `${stash.length} 件物品`, body);
    }
    const list = document.createElement('div');
    for (const item of stash) {
      const row = document.createElement('div');
      row.className = 'bh-row';
      const main = document.createElement('div');
      main.className = 'main';
      const itemId = item.itemId || '';
      const name = resolveItemName(item);
      const count = item.count && item.count > 1 ? ` ×${item.count}` : '';
      const mods = this.extractItemMods(item);
      const durability = item.durability != null ? ` · 耐久 ${Number(item.durability).toFixed(1)}` : '';
      const storageSlots = getItemStorageSlots(itemId);
      const storage = storageSlots > 0 ? ` · 存储 ${storageSlots} 格` : '';
      main.innerHTML = `<div>${this.escape(name)}${count}${durability}${storage}</div>`
        + `<div class="sub">[${this.escape(weaponInstanceCode(item))}]`
        + `${mods.length > 0 ? ` · 配件 ${mods.length}` : ''}</div>`;
      row.appendChild(main);

      if (item.category === 'DOG_TAG' || itemId.startsWith('dog_tag')) {
        const tag = document.createElement('span');
        tag.className = 'bh-chip gold';
        tag.textContent = '狗牌纪念';
        row.appendChild(tag);
      } else if (findWeaponCatalog(itemId)) {
        row.appendChild(this.button('装备', () => this.equipWeapon(item), 'small green'));
      } else if (isArmorItemId(itemId)) {
        row.appendChild(this.button('装备', () => this.equipArmor(item), 'small green'));
      } else if (isBackpackItemId(itemId)) {
        row.appendChild(this.button('装备', () => this.equipBackpack(item), 'small green'));
      } else if (getItemCategory(itemId) === 'MEDICAL') {
        const tag = document.createElement('span');
        tag.className = 'bh-chip';
        tag.textContent = '医疗';
        row.appendChild(tag);
      } else if (findAmmoCatalog(itemId)) {
        const tag = document.createElement('span');
        tag.className = 'bh-chip';
        tag.textContent = '弹药';
        row.appendChild(tag);
      }
      list.appendChild(row);
    }
    body.appendChild(list);
    return this.card('📦 仓库 STASH', `${stash.length} 件物品`, body);
  }

  private equipWeapon(item: StashDisplayItem): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(stash, presets);
    const code = weaponInstanceCode(item);
    if (equipped.weapons.some((slot) => weaponInstanceCode(slot.item) === code)) return;
    if (equipped.weapons.length >= MAX_RAID_WEAPONS) {
      this.setNotice(`武器槽已满（最多 ${MAX_RAID_WEAPONS} 把），请先卸下一把`, false);
      return;
    }
    const weapon = findWeaponCatalog(item.itemId || '');
    if (!weapon) return;
    equipped.weapons.push({ weapon, item });
    this.saveEquipment(equipped);
  }

  private equipArmor(item: StashDisplayItem): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(stash, presets);
    equipped.armor = item;
    this.saveEquipment(equipped);
  }

  private equipBackpack(item: StashDisplayItem): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(stash, presets);
    equipped.backpack = item;
    this.saveEquipment(equipped);
  }

  private unequipWeapon(instanceCode: string): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(stash, presets);
    equipped.weapons = equipped.weapons.filter((slot) => weaponInstanceCode(slot.item) !== instanceCode);
    this.saveEquipment(equipped);
  }

  private unequipArmor(): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(stash, presets);
    equipped.armor = null;
    this.saveEquipment(equipped);
  }

  private unequipBackpack(): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const equipped = this.resolveEquipped(stash, presets);
    equipped.backpack = null;
    this.saveEquipment(equipped);
  }

  private saveEquipment(equipped: EquippedState): void {
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const next = presets.filter((p) => p.id !== ACTIVE_PRESET_ID);
    next.push(buildActivePreset(equipped.weapons, equipped.armor, equipped.backpack));
    hideoutStore.getState().setLoadoutPresets(next);
    this.renderAll();
  }

  // ==================== 工作台 ====================
  private renderWorkbenchModal(): HTMLElement {
    const backdrop = document.createElement('div');
    backdrop.className = 'bh-modal-backdrop';
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) {
        this.workbenchOpen = false;
        this.renderAll();
      }
    });
    const modal = document.createElement('div');
    modal.className = 'bh-modal';
    const head = document.createElement('div');
    head.className = 'bh-modal-head';
    const title = document.createElement('span');
    title.textContent = '🔧 工作台 WORKBENCH';
    head.appendChild(title);
    head.appendChild(this.button('关闭 [Esc]', () => {
      this.workbenchOpen = false;
      this.renderAll();
    }, 'small'));
    const modalBody = document.createElement('div');
    modalBody.className = 'bh-modal-body';
    modalBody.appendChild(this.renderWorkbenchBody(this.stash()));
    modal.append(head, modalBody);
    backdrop.appendChild(modal);
    return backdrop;
  }

  private renderWorkbenchBody(stash: StashDisplayItem[]): HTMLElement {
    const body = document.createElement('div');
    body.className = 'bh-card-body';
    if (!this.workbenchCatalog) {
      const loading = document.createElement('div');
      loading.className = 'bh-empty';
      loading.textContent = '正在加载工作台配置...';
      body.appendChild(loading);
      return body;
    }
    const catalog = this.workbenchCatalog;
    const allWeaponCodes = new Set<string>();
    for (const mod of catalog.mods) for (const code of mod.allowedWeapons) allWeaponCodes.add(code);
    for (const rule of catalog.weapons) allWeaponCodes.add(rule.weaponCode);
    const weapons = stash.filter((item) => allWeaponCodes.has(item.itemId || ''));
    const modsById = new Map(catalog.mods.map((m) => [m.id, m]));

    if (weapons.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库中没有可改装的武器。';
      body.appendChild(empty);
    } else {
      let selectedCode = this.workbenchSelectedCode;
      if (!selectedCode || !weapons.some((w) => weaponInstanceCode(w) === selectedCode)) {
        selectedCode = weaponInstanceCode(weapons[0]);
        this.workbenchSelectedCode = selectedCode;
      }
      const selectedWeapon = weapons.find((w) => weaponInstanceCode(w) === selectedCode)!;
      const weaponCode = selectedWeapon.itemId || '';
      const installedIds = this.extractItemMods(selectedWeapon);
      const rule = catalog.weapons.find((r) => r.weaponCode === weaponCode);
      const maxDurability = rule?.maxDurability ?? findWeaponCatalog(weaponCode)?.maxDurability ?? 100;
      const currentDurability = this.extractItemDurability(selectedWeapon, maxDurability);
      const repairCost = rule ? Math.max(0, Math.ceil((maxDurability - currentDurability) * rule.repairCostPerPoint)) : 0;
      const mods = catalog.mods.filter((m) => m.allowedWeapons.includes(weaponCode));
      const installedMods = installedIds.map((id) => modsById.get(id)).filter((m): m is WeaponModVO => !!m);
      const occupiedSlots = new Map(installedMods.map((m) => [m.slot, m.id]));

      body.appendChild(this.sectionTitle('当前改装武器'));
      for (const item of weapons) {
        const code = weaponInstanceCode(item);
        const selected = code === selectedCode;
        const row = document.createElement('div');
        row.className = `bh-row selectable${selected ? ' selected' : ''}`;
        const modsCount = this.extractItemMods(item).length;
        row.innerHTML = `<div class="main">${selected ? '▶ ' : ''}${this.escape(resolveItemName(item))} [${this.escape(code)}]</div>`
          + `<span class="bh-chip">${modsCount} 配件</span>`;
        row.addEventListener('click', () => {
          this.workbenchSelectedCode = code;
          this.renderAll();
        });
        body.appendChild(row);
      }

      const durBox = document.createElement('div');
      durBox.className = 'bh-durability';
      const pct = maxDurability > 0 ? Math.max(0, Math.min(100, (currentDurability / maxDurability) * 100)) : 100;
      durBox.innerHTML = `<div>武器耐久 ${currentDurability.toFixed(1)} / ${maxDurability}`
        + (repairCost > 0 ? ` · 维修 <span class="price">₽ ${repairCost}</span>` : ' · 已满') + `</div>`
        + `<div class="bh-bar"><div style="width:${pct}%"></div></div>`;
      if (repairCost > 0) {
        const repairBtn = this.button('维修', async () => {
          try {
            await HideoutFacilityAPI.repairWeapon(selectedCode!);
            await this.reloadSaveAfterAction();
            this.setNotice(`已维修 ${resolveItemName(selectedWeapon)}`, true);
          } catch (e: any) {
            this.setNotice(`维修失败：${this.errorText(e)}`, false);
          }
        }, 'small green');
        repairBtn.style.marginTop = '6px';
        durBox.appendChild(repairBtn);
      }
      body.appendChild(durBox);

      body.appendChild(this.sectionTitle('配件改装'));
      if (mods.length === 0) {
        const empty = document.createElement('div');
        empty.className = 'bh-empty';
        empty.textContent = '该武器暂无可用配件。';
        body.appendChild(empty);
      }
      for (const mod of mods) {
        const isInstalled = installedIds.includes(mod.id);
        const occupiedBy = occupiedSlots.get(mod.slot);
        const slotBlocked = !isInstalled && occupiedBy != null && occupiedBy !== mod.id;
        const modEl = document.createElement('div');
        modEl.className = `bh-mod${isInstalled ? ' installed' : ''}`;
        const title = document.createElement('div');
        title.className = 'bh-mod-title';
        title.innerHTML = `<span>${this.escape(mod.name)}</span><span>${this.escape(mod.slot)} · ₽ ${mod.costRubles}</span>`;
        const desc = document.createElement('div');
        desc.className = 'bh-mod-desc';
        desc.textContent = `${mod.description} | ${this.formatModEffects(mod)}`;
        modEl.append(title, desc);
        const action = this.button(isInstalled ? '拆卸' : (slotBlocked ? '槽位占用' : '安装'), async () => {
          try {
            if (isInstalled) {
              await HideoutFacilityAPI.removeMod(selectedCode!, mod.id);
              await this.reloadSaveAfterAction();
              this.setNotice(`已拆卸 ${mod.name}`, true);
            } else {
              await HideoutFacilityAPI.installMod(selectedCode!, mod.id);
              await this.reloadSaveAfterAction();
              this.setNotice(`已安装 ${mod.name}`, true);
            }
          } catch (e: any) {
            this.setNotice(`操作失败：${this.errorText(e)}`, false);
          }
        }, `small ${isInstalled ? 'danger' : 'green'}`);
        action.disabled = slotBlocked;
        modEl.appendChild(action);
        body.appendChild(modEl);
      }
    }

    // 护甲维修
    const armorItems = stash.filter((item) => isArmorItemId(item.itemId || ''));
    body.appendChild(this.sectionTitle('护甲维修'));
    if (armorItems.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库中没有护甲。';
      body.appendChild(empty);
    }
    for (const item of armorItems) {
      const itemId = item.itemId || '';
      const rule = catalog.armors.find((a) => a.armorCode === itemId);
      if (!rule) continue;
      const code = weaponInstanceCode(item);
      const current = this.extractItemDurability(item, rule.maxDurability);
      const cost = Math.max(0, Math.ceil((rule.maxDurability - current) * rule.repairCostPerPoint));
      const row = document.createElement('div');
      row.className = 'bh-row';
      const main = document.createElement('div');
      main.className = 'main';
      main.innerHTML = `<div>${this.escape(rule.name)} [${this.escape(code)}] · 等级 ${rule.armorClass}</div>`
        + `<div class="sub">耐久 ${current.toFixed(1)}/${rule.maxDurability}`
        + `${cost > 0 ? ` · 维修 <span class="price">₽ ${cost}</span>` : ' · 已满'}</div>`;
      row.appendChild(main);
      if (cost > 0) {
        row.appendChild(this.button('维修', async () => {
          try {
            await HideoutFacilityAPI.repairWeapon(code);
            await this.reloadSaveAfterAction();
            this.setNotice(`已维修 ${rule.name}`, true);
          } catch (e: any) {
            this.setNotice(`维修失败：${this.errorText(e)}`, false);
          }
        }, 'small green'));
      }
      body.appendChild(row);
    }

    return body;
  }

  // ==================== 商人弹窗 ====================
  private renderTraderModal(): HTMLElement {
    const backdrop = document.createElement('div');
    backdrop.className = 'bh-modal-backdrop';
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) {
        this.traderOpen = false;
        this.renderAll();
      }
    });
    const modal = document.createElement('div');
    modal.className = 'bh-modal';
    const head = document.createElement('div');
    head.className = 'bh-modal-head';
    const title = document.createElement('span');
    title.textContent = '💰 机械师商人';
    head.appendChild(title);
    head.appendChild(this.button('关闭 [Esc]', () => {
      this.traderOpen = false;
      this.renderAll();
    }, 'small'));
    const body = document.createElement('div');
    body.className = 'bh-modal-body';
    modal.append(head, body);
    backdrop.appendChild(modal);

    if (!this.traderCatalog) {
      const loading = document.createElement('div');
      loading.className = 'bh-empty';
      loading.textContent = '正在加载商人目录...';
      body.appendChild(loading);
      return backdrop;
    }
    const catalog = this.traderCatalog;
    const saveData = SaveManager.getSaveData();
    const allStash = this.stash();
    const equippedCodes = this.equippedCodes(this.resolveEquipped(allStash, saveData?.loadoutPresets ?? []));
    const stashItems = allStash.filter((item) => !equippedCodes.has(weaponInstanceCode(item)));
    const rubles = saveData?.rubles ?? catalog.rubles;
    const goodsById = new Map(catalog.goods.map((g) => [g.itemId, g]));
    const info = document.createElement('div');
    info.className = 'bh-hint';
    info.textContent = `当前卢布：₽ ${rubles}；左侧为商人商品（购买后立即入库），右侧为仓库物品（出售立即获得卢布，已装备物品需先卸下）。`;
    body.appendChild(info);

    const grid = document.createElement('div');
    grid.className = 'bh-trader-grid';
    const buyCol = document.createElement('div');
    buyCol.appendChild(this.sectionTitle('商人列表（购买）'));
    for (const good of catalog.goods.filter((g) => g.buyPrice > 0)) {
      const row = document.createElement('div');
      row.className = 'bh-row';
      const main = document.createElement('div');
      main.className = 'main';
      main.innerHTML = `<div>${this.escape(good.name)}</div><div class="sub">${this.escape(good.itemId)} · 售价 <span class="price">₽ ${good.buyPrice}</span></div>`;
      row.appendChild(main);
      row.appendChild(this.button('购买', async () => {
        try {
          await HideoutFacilityAPI.buyFromTrader(good.itemId);
          await this.reloadSaveAfterAction();
          this.setNotice(`已购买 ${good.name}`, true);
        } catch (e: any) {
          this.setNotice(`购买失败：${this.errorText(e)}`, false);
        }
      }, 'small green'));
      buyCol.appendChild(row);
    }

    const sellCol = document.createElement('div');
    sellCol.appendChild(this.sectionTitle('仓库（出售）'));
    if (stashItems.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库中没有可出售的物品。';
      sellCol.appendChild(empty);
    }
    for (const item of stashItems) {
      const code = weaponInstanceCode(item);
      const good = goodsById.get(item.itemId || '');
      const sellable = !!good && good.sellPrice > 0;
      const row = document.createElement('div');
      row.className = 'bh-row';
      const main = document.createElement('div');
      main.className = 'main';
      const count = item.count && item.count > 1 ? ` ×${item.count}` : '';
      main.innerHTML = `<div>${this.escape(resolveItemName(item))}${count}</div>`
        + `<div class="sub">[${this.escape(code)}] · `
        + (sellable ? `收购价 <span class="price">₽ ${good!.sellPrice}</span>` : '商人不收购') + `</div>`;
      row.appendChild(main);
      if (sellable) {
        row.appendChild(this.button('出售', async () => {
          try {
            await HideoutFacilityAPI.sellToTrader(code);
            await this.reloadSaveAfterAction();
            this.setNotice(`已出售 ${resolveItemName(item)}`, true);
          } catch (e: any) {
            this.setNotice(`出售失败：${this.errorText(e)}`, false);
          }
        }, 'small danger'));
      } else {
        const tag = document.createElement('span');
        tag.className = 'bh-chip';
        tag.textContent = '不收购';
        row.appendChild(tag);
      }
      sellCol.appendChild(row);
    }
    grid.append(buyCol, sellCol);
    body.appendChild(grid);
    return backdrop;
  }

  // ==================== 工具 ====================
  private escape(text: string): string {
    return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  private extractItemDurability(item: StashDisplayItem, maxDurability: number): number {
    const raw = item.durability;
    if (typeof raw !== 'number' || !Number.isFinite(raw)) return maxDurability;
    return Math.max(0, Math.min(raw, maxDurability));
  }

  private extractItemMods(item: StashDisplayItem): string[] {
    const raw = item.mods;
    if (!Array.isArray(raw)) return [];
    return raw.filter((entry): entry is string => typeof entry === 'string');
  }

  private formatModEffects(mod: WeaponModVO): string {
    const effects: string[] = [];
    if (mod.damageDelta !== 0) effects.push(`伤害${mod.damageDelta > 0 ? '+' : ''}${mod.damageDelta}`);
    if (mod.magazineSizeDelta !== 0) effects.push(`弹匣${mod.magazineSizeDelta > 0 ? '+' : ''}${mod.magazineSizeDelta}`);
    if (mod.reloadTicksDelta !== 0) effects.push(`换弹${mod.reloadTicksDelta > 0 ? '+' : ''}${(mod.reloadTicksDelta / 60).toFixed(2)}s`);
    if (mod.spreadDegreesDelta !== 0) effects.push(`首发散布${mod.spreadDegreesDelta > 0 ? '+' : ''}${mod.spreadDegreesDelta}°`);
    if (mod.spreadPerShotDegreesDelta !== 0) effects.push(`连发散布${mod.spreadPerShotDegreesDelta > 0 ? '+' : ''}${mod.spreadPerShotDegreesDelta}°/发`);
    if (mod.maxSpreadDegreesDelta !== 0) effects.push(`散射上限${mod.maxSpreadDegreesDelta > 0 ? '+' : ''}${mod.maxSpreadDegreesDelta}°`);
    if (mod.recoilPerShotDegreesDelta !== 0) effects.push(`后坐力${mod.recoilPerShotDegreesDelta > 0 ? '+' : ''}${mod.recoilPerShotDegreesDelta}°/发`);
    if (mod.maxRecoilDegreesDelta !== 0) effects.push(`后坐力上限${mod.maxRecoilDegreesDelta > 0 ? '+' : ''}${mod.maxRecoilDegreesDelta}°`);
    return effects.length > 0 ? effects.join('，') : '无属性变化';
  }

  private destroyUi(): void {
    if (this.keyHandler) {
      document.removeEventListener('keydown', this.keyHandler);
      this.keyHandler = null;
    }
    this.root?.remove();
    this.root = null;
    document.getElementById('bh-hideout')?.remove();
  }

  private openDeploy(): void {
    GameManager.getInstance().switchScene(SceneKey.GAME, {
      mapTemplateCode: 'factory',
      mapSeed: `mvp_${Date.now()}`,
      durationSeconds: 1800,
    });
  }

  async onLeave(): Promise<void> {
    this.destroyUi();
    await SaveManager.forceSync();
  }
}
