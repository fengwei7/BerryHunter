import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {AudioManager} from '../core/AudioManager';
import {SaveManager} from '../core/SaveManager';
import {hideoutStore} from '../stores/hideout.store';
import {playerStore} from '../stores/player.store';
import {
  MAX_RAID_WEAPONS,
  WEAPON_CATALOG,
  countStashWeapons,
  selectAutomaticLoadout,
  type WeaponCatalogEntry,
} from '../config/weapon.catalog';
import {resolveItemName, type StashDisplayItem} from '../config/item.catalog';

/**
 * HideoutScene — 藏身处场景
 *
 * 职责：
 * 1. 渲染藏身处背景（像素风侧视房间）
 * 2. 提供设施入口：仓库、装备台、工作台、商人（DOM 信息面板，可点击/可关闭）
 * 3. 显示玩家货币、仓库容量、角色属性与当前默认武器
 * 4. 提供"出发"/多人匹配入口进入地图
 */

type FacilityKind = 'stash' | 'loadout' | 'workbench' | 'trader';

const FACILITY_TITLES: Record<FacilityKind, string> = {
  stash: '📦 仓库 Stash',
  loadout: '🔫 装备台 Loadout',
  workbench: '🔧 工作台 Workbench',
  trader: '💰 商人 Trader',
};

const FACILITY_PANEL_STYLE = [
  'position:fixed',
  'left:50%',
  'top:50%',
  'transform:translate(-50%,-50%)',
  'width:min(620px,90vw)',
  'max-height:78vh',
  'overflow-y:auto',
  'padding:20px 24px',
  'background:#151515f5',
  'border:1px solid #4a90d9',
  'border-radius:8px',
  'font-family:monospace',
  'color:#eeeeee',
  'z-index:40',
  'box-shadow:0 12px 40px #000c',
].join(';');

export class HideoutScene extends Phaser.Scene {
  private rublesText!: Phaser.GameObjects.Text;
  private stashCountText!: Phaser.GameObjects.Text;
  private healthText!: Phaser.GameObjects.Text;
  private staminaText!: Phaser.GameObjects.Text;
  private facilityPanel: HTMLDivElement | null = null;
  private facilityKeyHandler: ((event: KeyboardEvent) => void) | null = null;

  constructor() {
    super({ key: SceneKey.HIDEOUT });
  }

  create(): void {
    const { width, height } = this.scale;
    const saveData = SaveManager.getSaveData();

    this.destroyFacilityPanel();

    // 同步到 Store（供各面板使用）
    if (saveData) {
      hideoutStore.getState().initFromSave(saveData);
      playerStore.getState().initFromSave(saveData);
    }

    // 背景
    this.cameras.main.setBackgroundColor('#1a1a1a');

    // 标题
    this.add.text(width / 2, 40, 'HIDEOUT', {
      fontSize: '36px',
      fontFamily: 'monospace',
      color: '#4a90d9',
      fontStyle: 'bold',
    }).setOrigin(0.5);

    // 货币显示
    this.rublesText = this.add.text(30, 30, `₽ ${saveData?.rubles ?? 0}`, {
      fontSize: '20px',
      fontFamily: 'monospace',
      color: '#4ad94a',
    });

    // 仓库容量
    const stashCount = saveData?.stash?.length ?? 0;
    this.stashCountText = this.add.text(30, 60, `Stash: ${stashCount} items`, {
      fontSize: '14px',
      fontFamily: 'monospace',
      color: '#888888',
    });

    const automaticLoadout = selectAutomaticLoadout((saveData?.stash ?? []) as StashDisplayItem[]);
    const loadoutSummary = automaticLoadout.length > 0
      ? automaticLoadout.map((slot) => slot.weapon.name).join(' / ')
      : '无可用武器';
    this.add.text(30, 86, `Raid loadout: ${loadoutSummary}`, {
      fontSize: '14px',
      fontFamily: 'monospace',
      color: automaticLoadout.length > 0 ? '#4a90d9' : '#d94a4a',
    });

    // 角色属性（右上角）
    this.healthText = this.add.text(width - 30, 30, `HP ${saveData?.healthMax ?? 100}`, {
      fontSize: '14px',
      fontFamily: 'monospace',
      color: '#d94a4a',
    }).setOrigin(1, 0);

    this.staminaText = this.add.text(width - 30, 55, `STA ${saveData?.staminaMax ?? 100}`, {
      fontSize: '14px',
      fontFamily: 'monospace',
      color: '#4a90d9',
    }).setOrigin(1, 0);

    // 设施按钮
    const startY = height / 3;
    const gap = 60;

    this.createFacilityButton(width / 2, startY, '📦 Stash (仓库)', () => {
      this.openFacility('stash');
    });

    this.createFacilityButton(width / 2, startY + gap, '🔫 Loadout (装备台)', () => {
      this.openFacility('loadout');
    });

    this.createFacilityButton(width / 2, startY + gap * 2, '🔧 Workbench (工作台)', () => {
      this.openFacility('workbench');
    });

    this.createFacilityButton(width / 2, startY + gap * 3, '💰 Trader (商人)', () => {
      this.openFacility('trader');
    });

    // 出发按钮
    this.createPrimaryButton(width / 2, height - 130, '⚔️ DEPLOY (出发)', () => {
      this.openDeploy();
    });

    this.createFacilityButton(width / 2, height - 60, '👥 多人匹配 (2人测试)', () => {
      GameManager.getInstance().switchScene(SceneKey.GAME, {
        mapTemplateCode: 'factory',
        mapSeed: `duo_${Date.now()}`,
        durationSeconds: 1800,
        matchmaking: true,
        maxPlayers: 2,
      });
    });

    // 绑定音频
    AudioManager.setScene(this);
    // AudioManager.playBGM('hideout_bgm');
  }

  private createFacilityButton(x: number, y: number, text: string, onClick: () => void): void {
    const btn = this.add.text(x, y, text, {
      fontSize: '20px',
      fontFamily: 'monospace',
      color: '#eeeeee',
      backgroundColor: '#2a2a2a',
      padding: { x: 30, y: 12 },
    })
      .setOrigin(0.5)
      .setInteractive({ useHandCursor: true });

    btn.on('pointerover', () => {
      btn.setColor('#4a90d9');
      btn.setBackgroundColor('#3a3a3a');
    });
    btn.on('pointerout', () => {
      btn.setColor('#eeeeee');
      btn.setBackgroundColor('#2a2a2a');
    });
    btn.on('pointerdown', onClick);
  }

  private createPrimaryButton(x: number, y: number, text: string, onClick: () => void): void {
    const btn = this.add.text(x, y, text, {
      fontSize: '24px',
      fontFamily: 'monospace',
      color: '#1a1a1a',
      backgroundColor: '#4a90d9',
      padding: { x: 40, y: 15 },
      fontStyle: 'bold',
    })
      .setOrigin(0.5)
      .setInteractive({ useHandCursor: true });

    btn.on('pointerover', () => {
      btn.setBackgroundColor('#5aa0e9');
    });
    btn.on('pointerout', () => {
      btn.setBackgroundColor('#4a90d9');
    });
    btn.on('pointerdown', onClick);
  }

  private openFacility(kind: FacilityKind): void {
    this.destroyFacilityPanel();
    const container = document.getElementById('game-container') || document.body;

    const panel = document.createElement('div');
    panel.id = 'bh-facility-panel';
    panel.style.cssText = FACILITY_PANEL_STYLE;

    const header = document.createElement('div');
    header.style.cssText = 'display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:14px;';
    const title = document.createElement('div');
    title.textContent = FACILITY_TITLES[kind];
    title.style.cssText = 'font-size:20px;font-weight:bold;color:#4a90d9;';
    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.textContent = '关闭 [Esc]';
    closeBtn.style.cssText = 'padding:5px 10px;background:#222;border:1px solid #444;color:#ffaa66;cursor:pointer;font-family:monospace;font-size:13px;';
    closeBtn.addEventListener('click', () => this.destroyFacilityPanel());
    header.appendChild(title);
    header.appendChild(closeBtn);
    panel.appendChild(header);

    const body = document.createElement('div');
    body.style.cssText = 'display:flex;flex-direction:column;gap:14px;';
    panel.appendChild(body);

    if (kind === 'stash') this.renderStash(body);
    else if (kind === 'loadout') this.renderLoadout(body);
    else if (kind === 'workbench') this.renderWorkbench(body);
    else this.renderTrader(body);

    const hint = document.createElement('div');
    hint.textContent = '点击其他设施按钮可切换面板，按 Esc 或点关闭退出';
    hint.style.cssText = 'margin-top:14px;font-size:12px;color:#777777;';
    panel.appendChild(hint);

    container.appendChild(panel);
    this.facilityPanel = panel;
    this.facilityKeyHandler = (event: KeyboardEvent) => {
      if (event.key === 'Escape') this.destroyFacilityPanel();
    };
    document.addEventListener('keydown', this.facilityKeyHandler);
  }

  private renderStash(body: HTMLDivElement): void {
    const saveData = SaveManager.getSaveData();
    const stash = (saveData?.stash ?? []) as StashDisplayItem[];

    body.appendChild(this.createPanelSection('角色资产', [
      `卢布: ₽ ${saveData?.rubles ?? 0}`,
      `仓库物品: ${stash.length} 件`,
      `藏身处等级: Lv.${saveData?.hideoutLevel ?? 1}`,
      `安全箱: ${saveData?.safeBoxSize ?? 1}×${saveData?.safeBoxSize ?? 1}`,
    ]));

    const weaponCounts = countStashWeapons(stash);
    const automatic = selectAutomaticLoadout(stash);
    const weaponSummary = WEAPON_CATALOG
      .map((weapon) => `${weapon.name} ×${weaponCounts[weapon.code] ?? 0}`)
      .join(' / ');
    const carrySummary = automatic.length > 0
      ? automatic.map((slot, index) => `槽位 ${index + 1}: ${slot.weapon.name}`).join('；')
      : '无（仓库没有可用武器，无法出击）';
    body.appendChild(this.createPanelSection('出击武器规则', [
      `仓库武器: ${weaponSummary}`,
      `自动带入: ${carrySummary}（最多 ${MAX_RAID_WEAPONS} 把）`,
      '阵亡/迷失会丢失带入武器；撤离保留带入武器，并把带出物品存入仓库。',
    ]));

    const section = document.createElement('div');
    const sectionTitle = document.createElement('div');
    sectionTitle.textContent = `仓库物品（${stash.length}）`;
    sectionTitle.style.cssText = 'margin-bottom:8px;font-size:15px;color:#4ad94a;font-weight:bold;';
    section.appendChild(sectionTitle);

    if (stash.length === 0) {
      const empty = document.createElement('div');
      empty.textContent = '仓库为空：战局撤离带出的物品会自动存入这里，狗牌会作为纪念收藏保留。';
      empty.style.cssText = 'padding:12px;border:1px dashed #444;color:#888888;font-size:13px;line-height:1.6;';
      section.appendChild(empty);
    } else {
      const list = document.createElement('div');
      list.style.cssText = 'display:flex;flex-direction:column;gap:6px;';
      for (const raw of stash) {
        const item = raw;
        const row = document.createElement('div');
        const isDogTag = item.category === 'DOG_TAG' || (item.itemId || '').startsWith('dog_tag');
        row.style.cssText = `padding:8px 10px;border:1px solid #333;background:#1b1b1b;color:${isDogTag ? '#ffd34a' : '#dddddd'};font-size:13px;`;
        const weight = item.weight != null ? ` · ${item.weight}kg` : '';
        const affixText = item.affixes && item.affixes.length > 0
          ? ` · 词条: ${item.affixes.map((affix) => affix.name || affix.flavorText || '').filter(Boolean).join(' / ')}`
          : '';
        row.textContent = `- ${resolveItemName(item)}${weight}${affixText}`;
        list.appendChild(row);
      }
      section.appendChild(list);
    }
    body.appendChild(section);
  }

  private renderLoadout(body: HTMLDivElement): void {
    const saveData = SaveManager.getSaveData();
    const stash = (saveData?.stash ?? []) as StashDisplayItem[];
    const counts = countStashWeapons(stash);
    const automatic = selectAutomaticLoadout(stash);
    const carriedSlotByCode = new Map<string, number>();
    automatic.forEach((slot, index) => carriedSlotByCode.set(slot.weapon.code, index));

    const intro = document.createElement('div');
    intro.textContent = '出击时服务端会从仓库自动带入最多 2 把武器（优先 AK-74M，其次 PM 手枪）；进入战局后按 1 / 2 切换武器，按 R 换弹。';
    intro.style.cssText = 'font-size:13px;color:#aaaaaa;line-height:1.6;';
    body.appendChild(intro);

    const stockLines = WEAPON_CATALOG.map((weapon) => {
      const carriedSlot = carriedSlotByCode.get(weapon.code);
      const count = counts[weapon.code] ?? 0;
      return `${weapon.name} ×${count}${carriedSlot != null ? ` — 本次带入槽位 ${carriedSlot + 1}` : ''}`;
    });
    stockLines.push(automatic.length > 0
      ? '阵亡/迷失：本次带入武器从仓库扣除；撤离：保留带入武器并存入战利品。'
      : '仓库中没有可用武器，当前无法出击（后续开放商人购买补货）。');
    body.appendChild(this.createPanelSection('仓库武器库存', stockLines));

    WEAPON_CATALOG.forEach((weapon) => {
      body.appendChild(this.createWeaponCard(weapon, carriedSlotByCode.get(weapon.code)));
    });

    const presets = saveData?.loadoutPresets ?? [];
    body.appendChild(this.createPanelSection('自定义配装预设', [
      `已保存预设: ${presets.length} 个`,
      '自定义配装/仓库手动选择将在后续版本开放（当前按仓库库存自动带入）。',
    ]));
  }

  private createWeaponCard(weapon: WeaponCatalogEntry, carriedSlot?: number): HTMLDivElement {
    const isCarried = carriedSlot != null;
    const card = document.createElement('div');
    card.style.cssText = `padding:12px 14px;border:1px solid ${isCarried ? '#4a90d9' : '#333'};background:#1b1b1b;`;
    const title = document.createElement('div');
    title.textContent = `${weapon.name}（${weapon.weaponType}）${isCarried ? ` · 本次带入槽位 ${carriedSlot + 1}` : ''}`;
    title.style.cssText = 'font-size:16px;color:#4a90d9;font-weight:bold;margin-bottom:6px;';
    card.appendChild(title);

    const stats = document.createElement('div');
    stats.textContent = [
      `口径: ${weapon.caliber}`,
      `单发伤害: ${weapon.damage}`,
      `射速: ${weapon.fireRateRpm} RPM`,
      `弹匣: ${weapon.magazineSize} 发`,
      `备弹: ${weapon.reserveAmmo} 发`,
      `换弹: ${weapon.reloadSeconds.toFixed(1)}s`,
      `连发散布: +${weapon.spreadPerShotDegrees}°/发（上限 ${weapon.maxSpreadDegrees}°）`,
      `后坐力: ${weapon.recoilPerShotDegrees}°/发（上限 ${weapon.maxRecoilDegrees}°）`,
    ].join('  |  ');
    stats.style.cssText = 'font-size:13px;color:#dddddd;line-height:1.6;margin-bottom:6px;';
    card.appendChild(stats);

    const desc = document.createElement('div');
    desc.textContent = weapon.description;
    desc.style.cssText = 'font-size:12px;color:#999999;line-height:1.5;';
    card.appendChild(desc);
    return card;
  }

  private renderWorkbench(body: HTMLDivElement): void {
    body.appendChild(this.createPanelSection('工作台状态', [
      '⚠️ 功能建设中：当前仅提供信息展示，改装/维修操作暂未开放。',
      '可用武器: AK-74M、PM 手枪',
    ]));
    body.appendChild(this.createPanelSection('后续开放内容', [
      '武器改装：枪口 / 瞄具 / 护木 / 弹匣 / 握把 / 枪托槽位',
      '武器耐久与维修（消耗材料与卢布）',
      '配件兼容表与改装后属性预览',
    ]));
  }

  private renderTrader(body: HTMLDivElement): void {
    body.appendChild(this.createPanelSection('机械师（Mechanic）', [
      '沉默寡言的老兵械匠，经营武器、配件、改装与护甲。',
      '交易功能筹备中：当前商品目录只读展示，不会扣除卢布；后续开放可用卢布购买武器/弹药补货。',
    ]));

    const goods: string[] = [
      'AK-74M 突击步枪 — ₽ 32,000 — 筹备中',
      '5.45×39 弹药 ×30 — ₽ 900 — 筹备中',
      'PM 手枪 — ₽ 6,500 — 筹备中',
      '9×18 弹药 ×24 — ₽ 480 — 筹备中',
    ];
    body.appendChild(this.createPanelSection('商品目录', goods));
  }

  private createPanelSection(title: string, lines: string[]): HTMLDivElement {
    const section = document.createElement('div');
    const heading = document.createElement('div');
    heading.textContent = title;
    heading.style.cssText = 'margin-bottom:6px;font-size:15px;color:#4ad94a;font-weight:bold;';
    section.appendChild(heading);
    for (const line of lines) {
      const row = document.createElement('div');
      row.textContent = line;
      row.style.cssText = 'padding:3px 0;font-size:13px;color:#dddddd;line-height:1.5;';
      section.appendChild(row);
    }
    return section;
  }

  private destroyFacilityPanel(): void {
    if (this.facilityKeyHandler) {
      document.removeEventListener('keydown', this.facilityKeyHandler);
      this.facilityKeyHandler = null;
    }
    if (this.facilityPanel) {
      this.facilityPanel.remove();
      this.facilityPanel = null;
    }
    document.getElementById('bh-facility-panel')?.remove();
  }

  private openDeploy(): void {
    GameManager.getInstance().switchScene(SceneKey.GAME, {
      mapTemplateCode: 'factory',
      mapSeed: `mvp_${Date.now()}`,
      durationSeconds: 1800,
    });
  }

  async onLeave(): Promise<void> {
    this.destroyFacilityPanel();
    await SaveManager.forceSync();
  }
}
