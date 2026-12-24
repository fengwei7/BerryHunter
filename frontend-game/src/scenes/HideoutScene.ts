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
  findWeaponCatalog,
  getWeaponCatalog,
  isWeaponCatalogLoaded,
  selectRequestedArmor,
  selectRequestedLoadout,
  weaponInstanceCode,
  type AutomaticLoadoutSlot,
  type WeaponCatalogEntry,
} from '../config/weapon.catalog';
import {loadGameClientConfig} from '../config/game-config';
import type {LoadoutPreset} from '../data/types/save.types';
import {
  HideoutFacilityAPI,
  type TraderCatalogVO,
  type WeaponModVO,
  type WorkbenchCatalogVO,
} from '../api/hideout.api';
import {isArmorItemId, resolveItemName, type StashDisplayItem} from '../config/item.catalog';

/**
 * HideoutScene — 藏身处集成指挥台
 * 仓库 / 装备台 / 工作台三栏集成在同一界面；商人以抽屉弹窗提供买卖；支持出发/多人匹配。
 */
export class HideoutScene extends Phaser.Scene {
  private root: HTMLDivElement | null = null;
  private workbenchCatalog: WorkbenchCatalogVO | null = null;
  private traderCatalog: TraderCatalogVO | null = null;
  private workbenchSelectedCode: string | null = null;
  private traderOpen = false;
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
      if (event.key === 'Escape' && this.traderOpen) {
        this.traderOpen = false;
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

  private renderAll(): void {
    this.root?.remove();
    this.root = null;
    const container = document.getElementById('game-container') || document.body;
    const saveData = SaveManager.getSaveData();
    const root = document.createElement('div');
    root.id = 'bh-hideout';
    root.className = 'bh-hideout';

    // ---------- 顶栏 ----------
    const topbar = document.createElement('header');
    topbar.className = 'bh-topbar';
    const brand = document.createElement('div');
    brand.className = 'bh-brand';
    brand.innerHTML = '<span class="logo">BERRY HUNT</span><span class="sub">HIDEOUT / 藏身处</span>';
    topbar.appendChild(brand);

    const resources = document.createElement('div');
    resources.className = 'bh-resources';
    const stash = this.stash();
    resources.innerHTML = `
      <span>卢布 <b>₽ ${saveData?.rubles ?? 0}</b></span>
      <span>仓库 <b>${stash.length}</b> 件</span>
      <span class="hp">HP <b>${saveData?.healthMax ?? 100}</b></span>
      <span class="sta">STA <b>${saveData?.staminaMax ?? 100}</b></span>`;
    topbar.appendChild(resources);

    const actions = document.createElement('div');
    actions.className = 'bh-actions';
    const traderBtn = this.button('💰 商人', () => {
      this.traderOpen = true;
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
    actions.append(traderBtn, multiBtn, deployBtn);
    topbar.appendChild(actions);
    root.appendChild(topbar);

    if (this.notice) {
      const notice = document.createElement('div');
      notice.className = `bh-notice ${this.notice.ok ? 'ok' : 'err'}`;
      notice.textContent = this.notice.text;
      root.appendChild(notice);
      this.notice = null;
    }

    // ---------- 三栏 ----------
    const grid = document.createElement('main');
    grid.className = 'bh-grid';
    grid.append(this.renderStashColumn(stash), this.renderLoadoutColumn(stash), this.renderWorkbenchColumn(stash));
    root.appendChild(grid);

    if (this.traderOpen) root.appendChild(this.renderTraderModal());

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

  // ==================== 仓库 ====================
  private renderStashColumn(stash: StashDisplayItem[]): HTMLElement {
    const body = document.createElement('div');
    body.className = 'bh-card-body';
    const weapons = countStashWeapons(stash);
    const armorCount = stash.filter((i) => isArmorItemId(i.itemId || '')).length;
    const ammoRounds = stash.filter((i) => (i.itemId || '').startsWith('ammo_'))
      .reduce((sum, i) => sum + (i.count || 1), 0);
    const summary = document.createElement('div');
    summary.className = 'bh-hint';
    summary.textContent = `武器 ${Object.values(weapons).reduce((a, b) => a + b, 0)} · 护甲 ${armorCount} · 弹药 ${ammoRounds} 发 · 总物品 ${stash.length}`;
    body.appendChild(summary);

    body.appendChild(this.sectionTitle('仓库物品'));
    if (stash.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库为空。战局带出物品会自动存入这里。';
      body.appendChild(empty);
      return this.card('📦 仓库 STASH', '全部物资', body);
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
      main.innerHTML = `<div>${this.escape(name)}${count}${durability}</div>`
        + `<div class="sub">[${this.escape(weaponInstanceCode(item))}] ${this.escape(itemId)}`
        + `${mods.length > 0 ? ` · 配件 ${mods.length}` : ''}</div>`;
      row.appendChild(main);
      if (item.category === 'DOG_TAG' || itemId.startsWith('dog_tag')) {
        const tag = document.createElement('span');
        tag.className = 'bh-chip gold';
        tag.textContent = '狗牌纪念';
        row.appendChild(tag);
      } else if (isArmorItemId(itemId)) {
        const tag = document.createElement('span');
        tag.className = 'bh-chip blue';
        tag.textContent = '护甲';
        row.appendChild(tag);
      }
      list.appendChild(row);
    }
    body.appendChild(list);
    return this.card('📦 仓库 STASH', `${stash.length} 件物品`, body);
  }

  // ==================== 装备台 ====================
  private renderLoadoutColumn(stash: StashDisplayItem[]): HTMLElement {
    const saveData = SaveManager.getSaveData();
    const presets: LoadoutPreset[] = saveData?.loadoutPresets ?? [];
    const requested = selectRequestedLoadout(stash, presets);
    const selectedArmor = selectRequestedArmor(stash, presets);
    const activePreset = presets.find((p) => p.id === ACTIVE_PRESET_ID);
    const body = document.createElement('div');
    body.className = 'bh-card-body';

    if (!isWeaponCatalogLoaded()) {
      const loading = document.createElement('div');
      loading.className = 'bh-empty';
      loading.textContent = '正在加载服务端武器配置...';
      body.appendChild(loading);
      return this.card('🔫 装备台 LOADOUT', '配置同步中', body);
    }

    const currentSummary = [...requested.map((s) => s.weapon.name), ...(selectedArmor ? [resolveItemName(selectedArmor)] : [])];
    const summary = document.createElement('div');
    summary.className = 'bh-hint';
    summary.innerHTML = `当前出击：${currentSummary.length ? `<span class="bh-chip blue">${this.escape(currentSummary.join(' + '))}</span>` : '<span style="color:#ff7b72">无可用装备</span>'}`
      + ` · ${activePreset ? '自定义配装' : '自动推荐'}`;
    body.appendChild(summary);

    body.appendChild(this.sectionTitle(`选择武器（最多 ${MAX_RAID_WEAPONS} 把，点击排序）`));
    const catalog = getWeaponCatalog();
    const weaponInstances = stash.filter((item) => !!findWeaponCatalog(item.itemId || ''));
    const selectedWeaponCodes = requested.map((s) => weaponInstanceCode(s.item));
    if (weaponInstances.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库中没有可用武器，无法出击。可在商人处购买或等待新账号初始装备。';
      body.appendChild(empty);
    } else {
      for (const item of weaponInstances) {
        const weapon = findWeaponCatalog(item.itemId || '')!;
        const code = weaponInstanceCode(item);
        const idx = selectedWeaponCodes.indexOf(code);
        const selected = idx >= 0;
        const row = document.createElement('div');
        row.className = `bh-row selectable${selected ? ' selected' : ''}`;
        const main = document.createElement('div');
        main.className = 'main';
        const durability = item.durability != null ? ` · 耐久 ${Number(item.durability).toFixed(1)}` : '';
        main.innerHTML = `<div>${selected ? `☑ 槽位 ${idx + 1} · ` : '☐ '}${this.escape(weapon.name)}${durability}</div>`
          + `<div class="sub">[${this.escape(code)}] ${this.escape(weapon.weaponType)} · ${this.escape(weapon.caliber)} · 伤害 ${weapon.damage} · ${weapon.magazineSize} 发弹匣 · 备弹 ${weapon.reserveAmmo}</div>`;
        row.appendChild(main);
        row.addEventListener('click', () => this.toggleWeapon(item));
        body.appendChild(row);
      }
    }

    const armorInstances = stash.filter((item) => isArmorItemId(item.itemId || ''));
    body.appendChild(this.sectionTitle('选择护甲（最多 1 件，阵亡/迷失会丢失）'));
    if (armorInstances.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库中没有护甲，可在商人处购买。';
      body.appendChild(empty);
    } else {
      const selectedArmorCode = selectedArmor ? weaponInstanceCode(selectedArmor) : '';
      for (const item of armorInstances) {
        const code = weaponInstanceCode(item);
        const selected = code === selectedArmorCode;
        const row = document.createElement('div');
        row.className = `bh-row selectable${selected ? ' green-border' : ''}`;
        const main = document.createElement('div');
        main.className = 'main';
        const durability = item.durability != null ? ` · 耐久 ${Number(item.durability).toFixed(1)}` : '';
        main.innerHTML = `<div>${selected ? '☑ 已装备 · ' : '☐ '}${this.escape(resolveItemName(item))}${durability}</div>`
          + `<div class="sub">[${this.escape(code)}] 点击${selected ? '卸下' : '装备'}</div>`;
        row.appendChild(main);
        row.addEventListener('click', () => this.toggleArmor(item, selected));
        body.appendChild(row);
      }
    }

    if (activePreset) {
      const resetRow = document.createElement('div');
      resetRow.style.marginTop = '8px';
      const resetBtn = this.button('恢复自动推荐配装', () => {
        const next = (SaveManager.getSaveData()?.loadoutPresets ?? []).filter((p) => p.id !== ACTIVE_PRESET_ID);
        hideoutStore.getState().setLoadoutPresets(next);
        this.renderAll();
      }, 'small');
      resetRow.appendChild(resetBtn);
      body.appendChild(resetRow);
    }

    body.appendChild(this.sectionTitle('损耗规则'));
    const rules = document.createElement('div');
    rules.className = 'bh-hint';
    rules.textContent = '阵亡/迷失会丢失带入武器、护甲与弹药；撤离/中止保留装备并回写耐久与剩余弹药。';
    body.appendChild(rules);

    return this.card('🔫 装备台 LOADOUT', `${requested.length + (selectedArmor ? 1 : 0)} 件出击装备`, body);
  }

  private toggleWeapon(item: StashDisplayItem): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const requested = selectRequestedLoadout(stash, presets);
    const code = weaponInstanceCode(item);
    const current = requested.map((s) => weaponInstanceCode(s.item));
    let nextCodes: string[];
    if (current.includes(code)) {
      nextCodes = current.filter((c) => c !== code);
    } else {
      if (current.length >= MAX_RAID_WEAPONS) {
        this.setNotice(`最多携带 ${MAX_RAID_WEAPONS} 把武器，请先取消一把`, false);
        return;
      }
      nextCodes = [...current, code];
    }
    const nextSlots: AutomaticLoadoutSlot[] = [];
    for (const c of nextCodes) {
      const matched = stash.find((candidate) => weaponInstanceCode(candidate) === c);
      if (!matched) continue;
      const weapon = findWeaponCatalog(matched.itemId || '');
      if (weapon) nextSlots.push({weapon, item: matched});
    }
    this.savePreset(nextSlots, selectRequestedArmor(stash, presets));
  }

  private toggleArmor(item: StashDisplayItem, currentlySelected: boolean): void {
    const stash = this.stash();
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const weapons = selectRequestedLoadout(stash, presets);
    this.savePreset(weapons, currentlySelected ? null : item);
  }

  private savePreset(weapons: AutomaticLoadoutSlot[], armorItem: StashDisplayItem | null): void {
    const presets = SaveManager.getSaveData()?.loadoutPresets ?? [];
    const next = presets.filter((p) => p.id !== ACTIVE_PRESET_ID);
    if (weapons.length > 0 || armorItem) {
      next.push(buildActivePreset(weapons, armorItem));
    }
    hideoutStore.getState().setLoadoutPresets(next);
    this.renderAll();
  }

  // ==================== 工作台 ====================
  private renderWorkbenchColumn(stash: StashDisplayItem[]): HTMLElement {
    const body = document.createElement('div');
    body.className = 'bh-card-body';
    if (!this.workbenchCatalog) {
      const loading = document.createElement('div');
      loading.className = 'bh-empty';
      loading.textContent = '正在加载工作台配置...';
      body.appendChild(loading);
      return this.card('🔧 工作台 WORKBENCH', '加载中', body);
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

    return this.card('🔧 工作台 WORKBENCH', `${weapons.length} 把武器 · ${armorItems.length} 件护甲`, body);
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
    const stash = this.stash();
    const rubles = saveData?.rubles ?? catalog.rubles;
    const goodsById = new Map(catalog.goods.map((g) => [g.itemId, g]));
    const info = document.createElement('div');
    info.className = 'bh-hint';
    info.textContent = `当前卢布：₽ ${rubles}；买入立即入库，出售立即获得卢布。`;
    body.appendChild(info);

    const grid = document.createElement('div');
    grid.className = 'bh-trader-grid';
    const buyCol = document.createElement('div');
    buyCol.appendChild(this.sectionTitle('购买'));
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
    sellCol.appendChild(this.sectionTitle('出售'));
    const sellable = stash.filter((item) => {
      const good = goodsById.get(item.itemId || '');
      return good && good.sellPrice > 0;
    });
    if (sellable.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'bh-empty';
      empty.textContent = '仓库中没有商人收购的物品。';
      sellCol.appendChild(empty);
    }
    for (const item of sellable) {
      const code = weaponInstanceCode(item);
      const good = goodsById.get(item.itemId || '')!;
      const row = document.createElement('div');
      row.className = 'bh-row';
      const main = document.createElement('div');
      main.className = 'main';
      const count = item.count && item.count > 1 ? ` ×${item.count}` : '';
      main.innerHTML = `<div>${this.escape(resolveItemName(item))}${count}</div>`
        + `<div class="sub">[${this.escape(code)}] · 收购价 <span class="price">₽ ${good.sellPrice}</span></div>`;
      row.appendChild(main);
      row.appendChild(this.button('出售', async () => {
        try {
          await HideoutFacilityAPI.sellToTrader(code);
          await this.reloadSaveAfterAction();
          this.setNotice(`已出售 ${resolveItemName(item)}`, true);
        } catch (e: any) {
          this.setNotice(`出售失败：${this.errorText(e)}`, false);
        }
      }, 'small danger'));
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
