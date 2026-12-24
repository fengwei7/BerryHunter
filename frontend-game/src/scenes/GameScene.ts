import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {InputAction, InputManager} from '../core/InputManager';
import {AudioManager} from '../core/AudioManager';
import {SaveManager} from '../core/SaveManager';
import {NetworkManager} from '../core/NetworkManager';
import {RaidClient} from '../net/RaidClient';
import {LocalPredictor} from '../net/LocalPredictor';
import {
  GameMessageType,
  InputKeys,
  InteractAction,
  type ContainerSnapshot,
  type ExtractPointInfo,
  type ItemInstance,
  type RaidEndPayload,
  type RaidChunkPayload,
  type RaidEventPayload,
  type RaidSnapshotPayload,
  RaidStatus,
  type RaidStartPayload,
  type RoomStatePayload,
  type RoomPlayerInfo,
  type WeaponSnapshot,
} from '../net/protocol';
import {authStore} from '../stores/auth.store';
import {findAmmoCatalog, getAmmoCatalog} from '../config/weapon.catalog';
import {AuthAPI} from '../api/auth.api';

/**
 * GameScene — 服务端权威战斗场景（C1/C2）
 *
 * 服务端负责地图/物理/AI/弹道/搜刮/结算；客户端负责：
 * 1. 采集输入并上报意图（InputKeys 位掩码 + 瞄准角）
 * 2. 自身移动本地预测 + 服务端快照对账
 * 3. 渲染服务端下发的地图几何、玩家/AI 插值、事件表现
 * 4. 接收 raid.start/snapshot/event/end
 */
export class GameScene extends Phaser.Scene {
  private readonly raidClient = RaidClient.getInstance();
  private readonly network = NetworkManager.getInstance();

  private userCode = '';
  private mapTemplateCode = 'factory';
  private mapSeed?: string;
  private durationSeconds?: number;
  private matchmaking = false;
  private maxPlayers?: number;
  private roomCode?: string;
  private readySent = false;
  private roomState: RoomStatePayload | null = null;
  private activeRaidCode: string | null = null;
  private networkStatusHandler: ((connected: boolean) => void) | null = null;

  private predictor = new LocalPredictor();
  private started = false;
  private ended = false;

  private startPayload: RaidStartPayload | null = null;
  private extractPoints: ExtractPointInfo[] = [];
  private mapRows: string[] = [];
  private mapWidthTiles = 0;
  private mapHeightTiles = 24;
  private mapTileSize = 32;
  private latestSnapshot: RaidSnapshotPayload | null = null;
  private selfEntityCode = '';
  private selfHealth = 100;
  private raidStartedAt = 0;
  private containers: ContainerSnapshot[] = [];
  private selfInventory: ItemInstance[] = [];
  private selfWeapons: WeaponSnapshot[] = [];
  private activeWeaponSlot = 0;
  private pendingSwitchSlot: { slot: number; at: number } | null = null;
  private containerRects = new Map<string, Phaser.GameObjects.Rectangle>();
  private panelObjects: Phaser.GameObjects.GameObject[] = [];
  private lootContainerCode: string | null = null;
  private inventoryOpen = false;
  private settlementTimer: Phaser.Time.TimerEvent | null = null;
  private returningToHideout = false;
  private uiClickSuppressFire = false;

  private selfRect!: Phaser.GameObjects.Rectangle;
  private remoteRects = new Map<string, Phaser.GameObjects.Rectangle>();
  private aiRects = new Map<string, Phaser.GameObjects.Rectangle>();
  private effectLayer!: Phaser.GameObjects.Container;
  private hudLayer!: Phaser.GameObjects.Container;
  private hpText!: Phaser.GameObjects.Text;
  private timerText!: Phaser.GameObjects.Text;
  private stateText!: Phaser.GameObjects.Text;
  private latencyText!: Phaser.GameObjects.Text;
  private networkStatusText!: Phaser.GameObjects.Text;
  private hintText!: Phaser.GameObjects.Text;
  private weaponText!: Phaser.GameObjects.Text;

  private lastSentKeys = -1;
  private lastInputSentAt = 0;
  private lastFireSentAt = 0;
  private frameCounter = 0;
  private lastLatencyAt = 0;
  private lastLatencyLabel = '';
  private lastLatencyColor = '';

  constructor() {
    super({ key: SceneKey.GAME });
  }

  init(data: {
    mapTemplateCode?: string; mapId?: string; mapSeed?: string;
    durationSeconds?: number; matchmaking?: boolean; maxPlayers?: number; roomCode?: string;
  }): void {
    InputManager.clearState();
    this.mapTemplateCode = data?.mapTemplateCode || data?.mapId || 'factory';
    this.mapSeed = data?.mapSeed;
    this.durationSeconds = data?.durationSeconds;
    this.matchmaking = !!data?.matchmaking;
    this.maxPlayers = data?.maxPlayers;
    this.roomCode = data?.roomCode;

    // Phaser 会复用同一个 Scene 实例：进入新战局前必须重置全部局内状态，
    // 否则上一局的 returningToHideout/started 等标记残留会导致结算后无法返回藏身处。
    this.readySent = false;
    this.roomState = null;
    this.activeRaidCode = null;
    this.started = false;
    this.ended = false;
    this.startPayload = null;
    this.extractPoints = [];
    this.mapRows = [];
    this.mapWidthTiles = 0;
    this.mapHeightTiles = 24;
    this.mapTileSize = 32;
    this.latestSnapshot = null;
    this.selfEntityCode = '';
    this.selfHealth = 100;
    this.raidStartedAt = 0;
    this.containers = [];
    this.selfInventory = [];
    this.selfWeapons = [];
    this.activeWeaponSlot = 0;
    this.pendingSwitchSlot = null;
    this.lootContainerCode = null;
    this.inventoryOpen = false;
    this.settlementTimer = null;
    this.returningToHideout = false;
    this.uiClickSuppressFire = false;
    this.lastSentKeys = -1;
    this.lastInputSentAt = 0;
    this.lastFireSentAt = 0;
    this.frameCounter = 0;
    this.lastLatencyAt = 0;
    this.lastLatencyLabel = '';
    this.lastLatencyColor = '';
    this.predictor = new LocalPredictor();
    this.containerRects.clear();
    this.remoteRects.clear();
    this.aiRects.clear();
    this.panelObjects = [];
  }

  create(): void {
    AudioManager.setScene(this);
    this.cameras.main.setBackgroundColor('#101010');
    this.effectLayer = this.add.container(0, 0);
    this.selfRect = this.add.rectangle(0, 0, 24, 48, 0x4a90d9).setOrigin(0, 0).setVisible(false);
    this.createHud();
    this.networkStatusHandler = (connected: boolean) => {
      if (!this.networkStatusText) return;
      this.networkStatusText.setText(connected ? '' : '⚠ 网络断开，正在重连...');
    };
    this.network.wsOnStatus(this.networkStatusHandler);
    this.raidClient.setHandlers({
      onRoomState: (payload) => this.handleRoomState(payload),
      onStart: (payload) => this.handleStart(payload),
      onSnapshot: (payload) => this.handleSnapshot(payload),
      onChunk: (payload) => this.handleChunk(payload),
      onEvent: (payload) => this.handleEvent(payload),
      onEnd: (payload) => this.handleEnd(payload),
      onError: (payload) => {
        console.warn('[GameScene] Server error', payload);
        if (!this.started) {
          this.showStartError(payload.message);
        } else {
          this.hintText.setText(`错误: ${payload.message}`);
        }
      },
    });
    void this.bootstrap();
  }

  private async bootstrap(): Promise<void> {
    const auth = authStore.getState();
    this.userCode = auth.userCode || '';
    if (!this.userCode) {
      try {
        const info = await AuthAPI.info();
        const token = localStorage.getItem('access_token') || '';
        authStore.getState().login(token, info);
        this.userCode = info.code;
      } catch (e) {
        this.hintText.setText('登录状态失效，请重新登录');
        console.error('[GameScene] Load user info failed', e);
        return;
      }
    }
    this.connectAndJoin();
  }

  private connectAndJoin(): void {
    this.raidClient.disconnect();
    this.raidClient.connect();
    if (this.matchmaking) {
      this.raidClient.match(this.userCode, {
        mapTemplateCode: this.mapTemplateCode,
        mapSeed: this.mapSeed,
        durationSeconds: this.durationSeconds,
        maxPlayers: this.maxPlayers ?? 2,
      });
    } else {
      this.raidClient.join(this.userCode, {
        mapTemplateCode: this.mapTemplateCode,
        mapSeed: this.mapSeed,
        durationSeconds: this.durationSeconds,
        roomCode: this.roomCode,
        mode: this.roomCode ? 'multiplayer' : 'solo',
        maxPlayers: this.maxPlayers,
      });
    }
  }

  /** 进入战局失败时的错误面板：提供可点击的重试连接与返回藏身处按钮 */
  private showStartError(message: string): void {
    this.closePanels();
    this.started = false;
    const panelW = 620;
    const panelH = 260;
    const x = (this.scale.width - panelW) / 2;
    const y = (this.scale.height - panelH) / 2;
    this.panelRect(x, y, panelW, panelH);
    this.panelText(x + panelW / 2, y + 28, '无法进入战局', '#d94a4a', '24px', undefined, 0.5, 0);
    this.panelText(x + panelW / 2, y + 82, `错误: ${message}`, '#eeeeee', '17px', undefined, 0.5, 0);
    this.panelText(x + panelW / 2, y + 132, '可点击下方按钮重试连接，或返回藏身处', '#888888', '13px', undefined, 0.5, 0);
    this.panelText(x + panelW / 2 - 120, y + panelH - 48, '[ 重试连接 ]', '#4ad94a', '20px', () => {
      this.retryEnterRaid();
    }, 0.5, 0);
    this.panelText(x + panelW / 2 + 120, y + panelH - 48, '[ 返回藏身处 ]', '#ffaa66', '20px', () => {
      void this.returnToHideout();
    }, 0.5, 0);
    this.hintText.setText('进入战局失败，请重试或返回藏身处');
    this.input.keyboard?.once('keydown-ESC', () => {
      if (!this.started && !this.returningToHideout) void this.returnToHideout();
    });
  }

  private retryEnterRaid(): void {
    if (this.started || this.returningToHideout) return;
    this.closePanels();
    InputManager.clearState();
    this.hintText.setText('正在重新连接并进入战局...');
    // 给服务端一点时间清理上一局残留房间（服务端收到冲突时会主动投递离开命令）
    this.time.delayedCall(400, () => {
      if (this.started || this.returningToHideout) return;
      this.readySent = false;
      this.ended = false;
      this.selfEntityCode = '';
      this.connectAndJoin();
    });
  }

  private createHud(): void {
    const width = this.scale.width;
    this.hpText = this.add.text(24, 20, 'HP: --', {
      fontSize: '22px', fontFamily: 'monospace', color: '#4ad94a',
    }).setScrollFactor(0).setDepth(100);
    this.weaponText = this.add.text(24, 50, '武器: --', {
      fontSize: '16px', fontFamily: 'monospace', color: '#eeeeee',
    }).setScrollFactor(0).setDepth(100);
    this.timerText = this.add.text(width / 2, 20, '00:00', {
      fontSize: '22px', fontFamily: 'monospace', color: '#eeeeee',
    }).setOrigin(0.5, 0).setScrollFactor(0).setDepth(100);
    this.stateText = this.add.text(width - 24, 20, '等待服务端...', {
      fontSize: '16px', fontFamily: 'monospace', color: '#888888',
    }).setOrigin(1, 0).setScrollFactor(0).setDepth(100);
    this.latencyText = this.add.text(width - 24, 44, '延迟 --', {
      fontSize: '14px', fontFamily: 'monospace', color: '#888888',
    }).setOrigin(1, 0).setScrollFactor(0).setDepth(100);
    this.networkStatusText = this.add.text(width / 2, 54, '', {
      fontSize: '16px', fontFamily: 'monospace', color: '#ffaa66',
    }).setOrigin(0.5, 0).setScrollFactor(0).setDepth(110);
    this.hintText = this.add.text(width / 2, this.scale.height - 40, '按 F 在撤离点撤离', {
      fontSize: '16px', fontFamily: 'monospace', color: '#888888',
    }).setOrigin(0.5).setScrollFactor(0).setDepth(100);
  }

  private handleRoomState(payload: RoomStatePayload): void {
    this.roomState = payload;
    this.stateText.setText(`房间 ${payload.roomCode.slice(0, 12)}: ${payload.status} (${payload.players.length}/${payload.maxPlayers})`);
    const self = payload.players.find((p) => p.userCode === this.userCode);
    if (self) this.selfEntityCode = self.entityCode;
    if (!this.started && payload.status === 'waiting') {
      this.renderWaitingRoom(payload);
    }
  }

  private renderWaitingRoom(payload: RoomStatePayload): void {
    this.closePanels();
    const self = payload.players.find((p) => p.userCode === this.userCode);
    const isHost = payload.players.length > 0 && payload.players[0].userCode === this.userCode;
    const panelW = 640;
    const panelH = 360;
    const x = (this.scale.width - panelW) / 2;
    const y = (this.scale.height - panelH) / 2;
    this.panelRect(x, y, panelW, panelH);
    this.panelText(x + panelW / 2, y + 22, '多人房间等待中', '#4a90d9', '24px', undefined, 0.5, 0);
    this.panelText(x + panelW / 2, y + 58,
      `房间编码: ${payload.roomCode.slice(0, 16)}    ${payload.players.length}/${payload.maxPlayers}`,
      '#888888', '13px', undefined, 0.5, 0);
    payload.players.forEach((player: RoomPlayerInfo, index: number) => {
      const label = `${index === 0 ? '房主' : '队员'}  ${player.userCode.slice(0, 8)}`
        + `${player.userCode === this.userCode ? '（你）' : ''}  ·  ${player.ready ? '已准备' : '未准备'}`;
      this.panelText(x + 48, y + 96 + index * 32, label,
        player.ready ? '#4ad94a' : '#eeeeee', '16px');
    });
    const selfReady = !!self?.ready;
    this.panelText(x + panelW / 2 - 130, y + panelH - 116,
      selfReady ? '[ 取消准备 ]' : '[ 准备 ]', selfReady ? '#ffaa66' : '#4ad94a', '20px',
      () => {
        if (this.roomState) {
          const currentSelf = this.roomState.players.find((p) => p.userCode === this.userCode);
          this.raidClient.setReady(!(currentSelf?.ready ?? false));
        }
      }, 0.5, 0);
    if (isHost) {
      this.panelText(x + panelW / 2 + 100, y + panelH - 116,
        '[ 开始战局 ]', '#4ad94a', '20px', () => this.raidClient.startRaid(), 0.5, 0);
    }
    this.panelText(x + panelW / 2, y + panelH - 58,
      '[ 离开房间 ]', '#ffaa66', '18px', () => {
        this.raidClient.leaveRoom();
        void this.returnToHideout();
      }, 0.5, 0);
    this.hintText.setText(`等待房间开始... (${payload.players.length}/${payload.maxPlayers})  —  准备后由房主开始或全员准备自动开始`);
  }

  private handleStart(payload: RaidStartPayload): void {
    if (this.started && this.activeRaidCode === payload.raidCode) {
      // 断线重连后服务端会补发 raid.start：不重复绘制地图/预测器，仅恢复倒计时基准
      this.startPayload = payload;
      this.hintText.setText('已重新连接当前战局');
      return;
    }
    this.closePanels();
    this.activeRaidCode = payload.raidCode;
    this.startPayload = payload;
    this.extractPoints = payload.extractPoints ?? [];
    this.raidStartedAt = Date.now();
    this.started = true;
    this.ended = false;
    this.mapRows = (payload.mapGeometry.rows ?? []).slice();
    this.mapWidthTiles = payload.mapGeometry.widthTiles;
    this.mapHeightTiles = payload.mapGeometry.heightTiles;
    this.mapTileSize = payload.mapGeometry.tileSize || 32;
    // 重连时重新创建预测器，等待第一帧权威快照把自身位置对齐，避免沿用旧预测状态产生回退抽搐
    this.predictor = new LocalPredictor();
    this.predictor.setMap(payload.mapGeometry);
    this.buildMapGraphics(payload);
    this.stateText.setText(`战局 ${payload.mapMode} / ${payload.mapSeed.slice(0, 8)}`);
    this.selfRect.setVisible(true);
    console.log('[GameScene] Raid started', payload.mapTemplateCode, payload.chunks.length, 'chunks');
  }

  private buildMapGraphics(payload: RaidStartPayload): void {
    const map = payload.mapGeometry;
    if (!map) return;
    const tile = map.tileSize || 32;
    const worldWidth = map.widthTiles * tile;
    const worldHeight = map.heightTiles * tile;
    this.cameras.main.setBounds(0, 0, worldWidth, worldHeight);
    this.physics?.world?.setBounds(0, 0, worldWidth, worldHeight);
    const g = this.add.graphics().setDepth(-10);
    this.drawChunkGraphic(g, 0, map.rows);
    this.renderExtractPoints(this.extractPoints);
  }

  private drawChunkGraphic(g: Phaser.GameObjects.Graphics, originTileX: number, rows: string[]): void {
    const tile = this.mapTileSize;
    for (let y = 0; y < rows.length; y++) {
      const row = rows[y];
      for (let x = 0; x < row.length; x++) {
        const ch = row[x];
        const wx = (originTileX + x) * tile;
        const wy = y * tile;
        if (ch === '#') {
          g.fillStyle(0x3a3a3a, 1);
          g.fillRect(wx, wy, tile, tile);
        } else if (ch === '=') {
          g.fillStyle(0x8a6a3a, 1);
          g.fillRect(wx, wy, tile, 8);
        } else if (ch === 'L') {
          g.fillStyle(0x8a7a20, 0.9);
          g.fillRect(wx + tile / 2 - 3, wy, 6, tile);
        }
      }
    }
  }

  private renderExtractPoints(extracts: ExtractPointInfo[]): void {
    for (const extract of extracts) {
      this.add.rectangle(extract.x, extract.y, 80, 96, 0x4ad94a, 0.25)
        .setOrigin(0, 0).setDepth(-5);
      this.add.text(extract.x + 40, extract.y - 8, extract.code, {
        fontSize: '12px', fontFamily: 'monospace', color: '#4ad94a',
      }).setOrigin(0.5, 1).setDepth(50);
    }
  }

  private handleChunk(payload: RaidChunkPayload): void {
    const newWidth = payload.originTileX + payload.widthTiles;
    for (let y = 0; y < this.mapRows.length; y++) {
      const extra = payload.rows[y] ?? '.'.repeat(payload.widthTiles);
      this.mapRows[y] = (this.mapRows[y] ?? '') + extra;
    }
    this.mapWidthTiles = newWidth;
    this.mapHeightTiles = payload.heightTiles;
    this.mapTileSize = payload.tileSize || this.mapTileSize;
    this.predictor.appendChunk(payload.rows, newWidth);
    const g = this.add.graphics().setDepth(-10);
    this.drawChunkGraphic(g, payload.originTileX, payload.rows);
    if (payload.extractPoints && payload.extractPoints.length > 0) {
      this.extractPoints.push(...payload.extractPoints);
      this.renderExtractPoints(payload.extractPoints);
    }
    this.cameras.main.setBounds(0, 0,
      newWidth * this.mapTileSize, this.mapHeightTiles * this.mapTileSize);
  }

  private handleSnapshot(payload: RaidSnapshotPayload): void {
    this.latestSnapshot = payload;
    const self = payload.players.find((p) => p.userCode === this.userCode);
    if (self) {
      this.selfEntityCode = self.entityCode;
      this.selfHealth = self.health ?? this.selfHealth;
      this.predictor.setMoveStats(self.walkSpeed, self.sprintSpeed, self.crouchSpeed, self.jumpSpeed);
      if (!this.predictor.isInitialized()) {
        this.predictor.reset(self.x, self.y, self.vx, self.vy, self.onGround);
      } else {
        this.predictor.reconcile(self.x, self.y, self.vx, self.vy, self.onGround);
      }
      this.hpText.setText(`HP: ${self.health ?? '--'} / 100`);
      if (self.inventory) {
        this.selfInventory = self.inventory;
      }
      if (self.weapons && self.weapons.length > 0) {
        this.selfWeapons = self.weapons;
        const serverSlot = self.activeWeaponSlot ?? 0;
        if (this.pendingSwitchSlot) {
          if (serverSlot === this.pendingSwitchSlot.slot || Date.now() - this.pendingSwitchSlot.at > 1000) {
            this.pendingSwitchSlot = null;
            this.activeWeaponSlot = Phaser.Math.Clamp(serverSlot, 0, this.selfWeapons.length - 1);
          }
        } else {
          this.activeWeaponSlot = Phaser.Math.Clamp(serverSlot, 0, this.selfWeapons.length - 1);
        }
        this.updateWeaponHud();
      }
    }
    this.containers = payload.containers ?? [];
    this.renderContainers();
    if (this.lootContainerCode) this.renderLootPanel();
    if (this.inventoryOpen) this.renderInventoryPanel();
    this.renderOtherEntities();
  }

  private updateWeaponHud(): void {
    if (this.selfWeapons.length === 0) {
      this.weaponText.setText('武器: --');
      return;
    }
    const text = this.selfWeapons.map((weapon, index) => {
      const marker = index === this.activeWeaponSlot ? '▶' : ' ';
      const durabilityPct = weapon.maxDurability > 0
        ? Math.round((weapon.durability / weapon.maxDurability) * 100) : 100;
      const ammoLabel = weapon.loadedAmmoName
        ? `[${weapon.loadedAmmoName}${weapon.selectedAmmoId && weapon.selectedAmmoId !== weapon.loadedAmmoId ? `→${weapon.selectedAmmoName}` : ''}]`
        : '';
      return `${marker} [${index + 1}] ${weapon.name} ${weapon.ammoInMag}/${weapon.reserveAmmo}${ammoLabel} 耐久${durabilityPct}%`;
    }).join('   ');
    this.weaponText.setText(text);
  }

  private requestSwitchSlot(slot: number): void {
    if (slot < 0 || slot >= this.selfWeapons.length || slot === this.activeWeaponSlot) {
      return;
    }
    this.activeWeaponSlot = slot;
    this.pendingSwitchSlot = { slot, at: Date.now() };
    this.raidClient.sendSwitchSlot(slot);
    this.updateWeaponHud();
  }

  private renderContainers(): void {
    const seen = new Set<string>();
    for (const c of this.containers) {
      seen.add(c.containerCode);
      let rect = this.containerRects.get(c.containerCode);
      const isCorpse = c.containerType === 'corpse';
      const hasLoot = (c.items?.length ?? 0) > 0;
      const color = isCorpse
        ? (hasLoot ? 0xd97a4a : 0x555555)
        : (c.state === 'searched' ? 0x4ad94a : (c.state === 'searching' ? 0xd9b04a : 0x777777));
      if (!rect) {
        rect = this.add.rectangle(c.x, c.y, 30, 24, color).setOrigin(0, 0).setDepth(3)
          .setStrokeStyle(1, 0xeeeeee);
        this.containerRects.set(c.containerCode, rect);
      }
      rect.setPosition(c.x, c.y);
      rect.setFillStyle(color, 0.85);
    }
    for (const [code, rect] of this.containerRects) {
      if (!seen.has(code)) {
        rect.destroy();
        this.containerRects.delete(code);
      }
    }
  }

  private closePanels(): void {
    for (const obj of this.panelObjects) obj.destroy();
    this.panelObjects = [];
    this.lootContainerCode = null;
    this.inventoryOpen = false;
  }

  private panelText(x: number, y: number, text: string, color = '#eeeeee', size = '15px',
    onClick?: () => void, originX = 0, originY = 0): Phaser.GameObjects.Text {
    const t = this.add.text(x, y, text, {
      fontSize: size, fontFamily: 'monospace', color,
    }).setOrigin(originX, originY).setScrollFactor(0).setDepth(210);
    if (onClick) {
      t.setInteractive({ useHandCursor: true });
      t.on('pointerdown', () => {
        this.uiClickSuppressFire = true;
        onClick();
      });
    }
    this.panelObjects.push(t);
    return t;
  }

  private panelRect(x: number, y: number, w: number, h: number): void {
    const r = this.add.rectangle(x, y, w, h, 0x111111, 0.92).setOrigin(0, 0)
      .setScrollFactor(0).setDepth(200).setStrokeStyle(1, 0x4a90d9);
    this.panelObjects.push(r);
  }

  private renderLootPanel(): void {
    if (!this.lootContainerCode) return;
    const container = this.containers.find((c) => c.containerCode === this.lootContainerCode);
    for (const obj of this.panelObjects) obj.destroy();
    this.panelObjects = [];
    const x = this.scale.width - 480;
    const y = 90;
    this.panelRect(x, y, 450, 360);
    const isCorpse = container?.containerType === 'corpse';
    this.panelText(x + 15, y + 12, isCorpse ? '尸体（点击拾取）' : `容器 ${this.lootContainerCode}`, '#4a90d9', '18px');
    this.panelText(x + 380, y + 12, '[关闭]', '#ffaa66', '14px', () => this.closePanels());
    if (!container) {
      this.panelText(x + 15, y + 50, '离开范围或等待同步...', '#888888');
      return;
    }
    if (container.state !== 'searched') {
      this.panelText(x + 15, y + 50, container.state === 'searching' ? '搜索中...' : '未搜索', '#d9b04a');
      return;
    }
    if (!container.items || container.items.length === 0) {
      this.panelText(x + 15, y + 50, '空空如也', '#888888');
      return;
    }
    let lineY = y + 50;
    for (const item of container.items) {
      const affixNames = item.affixes.map((a) => a.name).join(' / ');
      const label = `${item.name}${item.count && item.count > 1 ? ` x${item.count}` : ''} [${affixNames || '无词条'}]  点击拾取`;
      this.panelText(x + 15, lineY, label, item.category === 'DOG_TAG' ? '#ffd34a' : '#eeeeee', '14px', () => {
        this.raidClient.sendInteract(item.itemInstanceCode, InteractAction.Pickup);
      });
      lineY += 24;
      for (const affix of item.affixes) {
        this.panelText(x + 30, lineY, `  ${affix.name}: ${affix.flavorText}`, '#999999', '12px');
        lineY += 18;
      }
      lineY += 6;
      if (lineY > y + 330) break;
    }
  }

  private renderInventoryPanel(): void {
    for (const obj of this.panelObjects) obj.destroy();
    this.panelObjects = [];
    const x = this.scale.width - 480;
    const y = 90;
    this.panelRect(x, y, 450, 380);
    this.panelText(x + 15, y + 12, '背包 / 狗牌收藏（局内）', '#4ad94a', '18px');
    this.panelText(x + 380, y + 12, '[关闭]', '#ffaa66', '14px', () => this.closePanels());
    const weight = this.selfInventory.reduce((sum, i) => sum + (i.weight || 0), 0);
    this.panelText(x + 15, y + 40, `物品数: ${this.selfInventory.length}  重量: ${weight.toFixed(2)}`, '#888888', '13px');
    if (this.selfInventory.length === 0) {
      this.panelText(x + 15, y + 72, '背包为空', '#888888');
      return;
    }
    let lineY = y + 72;
    for (const item of this.selfInventory) {
      const affixNames = item.affixes.map((a) => a.name).join(' / ');
      const isMedical = item.category === 'MEDICAL' || item.itemId === 'bandage' || item.itemId === 'medkit';
      const activeWeapon = this.selfWeapons[this.activeWeaponSlot];
      const ammoConfig = item.itemId ? findAmmoCatalog(item.itemId) : undefined;
      const compatibleAmmo = !!(activeWeapon && ammoConfig && ammoConfig.caliber === activeWeapon.caliber);
      const selectedAmmo = !!(activeWeapon && item.itemId === activeWeapon.selectedAmmoId);
      const label = `${item.category === 'DOG_TAG' ? '[狗牌] ' : ''}${item.name}${item.count && item.count > 1 ? ` x${item.count}` : ''} [${affixNames || '无词条'}]`;
      this.panelText(x + 15, lineY, label, item.category === 'DOG_TAG' ? '#ffd34a' : '#eeeeee', '13px');
      if (isMedical) {
        this.panelText(x + 300, lineY, '[使用]', '#4ad94a', '13px', () => {
          this.raidClient.sendUseItem(3, item.itemInstanceCode);
        });
        this.panelText(x + 365, lineY, '[丢弃]', '#ffaa66', '13px', () => {
          this.raidClient.sendInteract(item.itemInstanceCode, InteractAction.Drop);
        });
      } else if (compatibleAmmo && item.itemId) {
        if (selectedAmmo) {
          this.panelText(x + 300, lineY, '[当前弹种]', '#7ee787', '12px');
        } else {
          this.panelText(x + 300, lineY, '[选用]', '#4ad94a', '13px', () => {
            this.raidClient.sendSelectAmmo(this.activeWeaponSlot, item.itemId!);
          });
        }
        this.panelText(x + 380, lineY, '[丢弃]', '#ffaa66', '12px', () => {
          this.raidClient.sendInteract(item.itemInstanceCode, InteractAction.Drop);
        });
      } else {
        this.panelText(x + 365, lineY, '[丢弃]', '#ffaa66', '13px', () => {
          this.raidClient.sendInteract(item.itemInstanceCode, InteractAction.Drop);
        });
      }
      lineY += 22;
      for (const affix of item.affixes) {
        this.panelText(x + 30, lineY, `  ${affix.name}: ${affix.flavorText}`, '#999999', '12px');
        lineY += 17;
      }
      lineY += 5;
      if (lineY > y + 355) break;
    }
  }

  private findNearbyContainer(): ContainerSnapshot | null {
    let best: ContainerSnapshot | null = null;
    let bestDist = 100;
    for (const c of this.containers) {
      const dist = Math.hypot(c.x + 15 - this.predictor.centerX, c.y + 12 - this.predictor.centerY);
      if (dist < bestDist) {
        best = c;
        bestDist = dist;
      }
    }
    return best;
  }

  private renderOtherEntities(): void {
    if (!this.started) return;
    const renderTime = Date.now() + this.network.serverTimeDelta;
    const players = this.raidClient.samplePlayers(renderTime);
    const selfCode = this.selfEntityCode;
    const seenPlayers = new Set<string>();
    for (const [entityCode, p] of players) {
      if (entityCode === selfCode || p.userCode === this.userCode) continue;
      seenPlayers.add(entityCode);
      let rect = this.remoteRects.get(entityCode);
      if (!rect) {
        rect = this.add.rectangle(0, 0, 24, 48, 0xd9b04a).setOrigin(0, 0).setDepth(5);
        this.remoteRects.set(entityCode, rect);
      }
      rect.setPosition(p.x, p.y);
    }
    for (const [code, rect] of this.remoteRects) {
      if (!seenPlayers.has(code)) {
        rect.destroy();
        this.remoteRects.delete(code);
      }
    }
    const aiEntities = this.raidClient.sampleAi(renderTime);
    const seenAi = new Set<string>();
    for (const [code, e] of aiEntities) {
      seenAi.add(code);
      let rect = this.aiRects.get(code);
      if (!rect) {
        rect = this.add.rectangle(0, 0, 24, 48, 0xd94a4a).setOrigin(0, 0).setDepth(4);
        this.aiRects.set(code, rect);
      }
      rect.setPosition(e.x, e.y);
      rect.setAlpha(e.health > 0 ? 1 : 0.25);
    }
    for (const [code, rect] of this.aiRects) {
      if (!seenAi.has(code)) {
        rect.destroy();
        this.aiRects.delete(code);
      }
    }
  }

  private handleEvent(payload: RaidEventPayload): void {
    for (const event of payload.events) {
      if (event.type === 'explosion') {
        const data = event.data as { x: number; y: number; radius: number };
        const circle = this.add.circle(data.x, data.y, 10, 0xffaa33, 0.5).setDepth(6);
        this.tweens.add({
          targets: circle,
          radius: data.radius,
          alpha: 0,
          duration: 350,
          onComplete: () => circle.destroy(),
        });
      } else if (event.type === 'hit') {
        const data = event.data as { x: number; y: number; damage: number };
        const text = this.add.text(data.x, data.y, `-${data.damage}`, {
          fontSize: '16px', fontFamily: 'monospace', color: '#ff6666',
        }).setOrigin(0.5).setDepth(60);
        this.tweens.add({
          targets: text,
          y: data.y - 30,
          alpha: 0,
          duration: 500,
          onComplete: () => text.destroy(),
        });
      } else if (event.type === 'projectile_fired') {
        const data = event.data as {
          entityCode?: string;
          weaponId?: string;
          originX: number;
          originY: number;
          angle: number;
        };
        const maxDistance = 1200;
        const distance = this.raycastBulletDistance(data.originX, data.originY, data.angle, maxDistance);
        const endX = data.originX + Math.cos(data.angle) * distance;
        const endY = data.originY + Math.sin(data.angle) * distance;
        const tracer = this.add.graphics().setDepth(8);
        tracer.lineStyle(2, 0xffd34a, 0.9);
        tracer.lineBetween(data.originX, data.originY, endX, endY);
        const flash = this.add.circle(data.originX, data.originY, 4, 0xfff0b0, 0.9).setDepth(8);
        this.tweens.add({
          targets: [tracer, flash],
          alpha: 0,
          duration: 120,
          onComplete: () => {
            tracer.destroy();
            flash.destroy();
          },
        });
      } else if (event.type === 'item_used') {
        const data = event.data as { userCode?: string; healAmount?: number; healthAfter?: number };
        if (data.userCode === this.userCode) {
          const text = this.add.text(this.scale.width / 2, 150,
            `使用医疗物品 +${data.healAmount ?? 0} HP`, {
              fontSize: '18px', fontFamily: 'monospace', color: '#4ad94a',
            }).setOrigin(0.5).setScrollFactor(0).setDepth(120);
          this.time.delayedCall(1200, () => text.destroy());
        }
      } else if (event.type === 'entity_died') {
        const data = event.data as { entityCode?: string; killerCode?: string; cause?: string };
        if (data.entityCode && data.entityCode !== this.selfEntityCode) {
          const player = this.latestSnapshot?.players.find((p) => p.entityCode === data.entityCode);
          const label = player ? `玩家 ${player.userCode.slice(0, 8)}` : `敌人 ${data.entityCode.slice(-4)}`;
          const text = this.add.text(this.scale.width / 2, 180, `${label} 已阵亡`, {
            fontSize: '18px', fontFamily: 'monospace', color: '#ffaa66',
          }).setOrigin(0.5).setScrollFactor(0).setDepth(120);
          this.time.delayedCall(1800, () => text.destroy());
        }
      } else if (event.type === 'dog_tag_drawn') {
        const data = event.data as { itemId: string; userCode?: string };
        if (data.userCode === this.userCode) {
          const text = this.add.text(this.scale.width / 2, 140, `获得狗牌: ${data.itemId}`, {
            fontSize: '20px', fontFamily: 'monospace', color: '#ffd34a',
          }).setOrigin(0.5).setScrollFactor(0).setDepth(120);
          this.time.delayedCall(1800, () => text.destroy());
        }
      }
    }
  }

  /** 客户端仅用于曳光显示的地图射线检测：返回子弹碰到墙体/地图边界前的视觉距离 */
  private raycastBulletDistance(x: number, y: number, angle: number, maxDistance: number): number {
    const step = 4;
    const cos = Math.cos(angle);
    const sin = Math.sin(angle);
    const tile = this.mapTileSize;
    for (let d = step; d <= maxDistance; d += step) {
      const tileX = Math.floor((x + cos * d) / tile);
      const tileY = Math.floor((y + sin * d) / tile);
      if (tileY < 0 || tileY >= this.mapRows.length) {
        return d;
      }
      const row = this.mapRows[tileY] ?? '';
      if (tileX < 0 || tileX >= row.length) {
        continue;
      }
      if (row[tileX] === '#') {
        return d;
      }
    }
    return maxDistance;
  }

  private handleEnd(payload: RaidEndPayload): void {
    if (this.ended) return;
    this.ended = true;
    this.closePanels();
    this.stateText.setText(`战局结束: ${payload.status}`);
    this.showSettlementPanel(payload);
  }

  private showSettlementPanel(payload: RaidEndPayload): void {
    const result = payload.result;
    const statusLabel = payload.status === RaidStatus.Extracted ? '撤离成功'
      : payload.status === RaidStatus.Died ? '阵亡'
      : payload.status === RaidStatus.Missing ? '迷失'
      : '中止';
    const panelW = 680;
    const panelH = 500;
    const x = (this.scale.width - panelW) / 2;
    const y = (this.scale.height - panelH) / 2;
    this.panelRect(x, y, panelW, panelH);
    this.panelText(x + 24, y + 18, `战局结算 — ${statusLabel}`, '#4a90d9', '24px');
    this.panelText(x + 24, y + 58,
      `战局编码: ${payload.raidCode}`, '#888888', '13px');
    this.panelText(x + 24, y + 80,
      `时长: ${formatDuration(result?.durationSeconds ?? 0)}   击杀 AI: ${result?.killsAi ?? 0}`,
      '#eeeeee', '15px');
    const extracted = result?.extractedItems ?? [];
    const lost = result?.lostItems ?? [];
    const dogTags = result?.dogTags ?? [];
    let lineY = y + 112;
    if (extracted.length > 0) {
      this.panelText(x + 24, lineY, `带出物品 (${extracted.length})`, '#4ad94a', '16px');
      lineY += 22;
      for (const item of extracted.slice(0, 6)) {
        const affixNames = item.affixes?.map((a) => a.name).join(' / ') || '无词条';
        this.panelText(x + 34, lineY,
          `${item.category === 'DOG_TAG' ? '[狗牌] ' : ''}${item.name}  [${affixNames}]`,
          item.category === 'DOG_TAG' ? '#ffd34a' : '#eeeeee', '13px');
        lineY += 19;
      }
      if (extracted.length > 6) {
        this.panelText(x + 34, lineY, `... 共 ${extracted.length} 件`, '#888888', '12px');
        lineY += 19;
      }
    } else {
      this.panelText(x + 24, lineY, '带出物品: 无', '#888888', '14px');
      lineY += 22;
    }
    if (dogTags.length > 0) {
      this.panelText(x + 24, lineY, `狗牌纪念收藏: ${dogTags.length} 张（不提供永久属性成长）`, '#ffd34a', '14px');
      lineY += 24;
    }
    if (lost.length > 0) {
      this.panelText(x + 24, lineY, `遗失物品 (${lost.length})`, '#d94a4a', '16px');
      lineY += 22;
      for (const item of lost.slice(0, 5)) {
        this.panelText(x + 34, lineY, `${item.name}`, '#bbbbbb', '13px');
        lineY += 18;
      }
    }
    this.panelText(x + panelW / 2, y + panelH - 48, '[ 返回藏身处 ]', '#4ad94a', '20px', () => {
      void this.returnToHideout();
    }, 0.5, 0);
    this.settlementTimer = this.time.delayedCall(10_000, () => {
      if (!this.returningToHideout) void this.returnToHideout();
    });
  }

  private async returnToHideout(): Promise<void> {
    if (this.returningToHideout) return;
    this.returningToHideout = true;
    this.settlementTimer?.remove();
    this.settlementTimer = null;
    try {
      await SaveManager.loadSave();
    } catch (e) {
      console.warn('[GameScene] Reload save failed after raid end', e);
    }
    // 主动离场（含多人阵亡后离开）：先通知服务端离开，阵亡槽位保留尸体并释放用户房间映射
    if (this.started) {
      this.raidClient.leaveRoom();
    }
    this.raidClient.disconnect();
    try {
      await GameManager.getInstance().switchScene(SceneKey.HIDEOUT);
    } catch (e) {
      console.error('[GameScene] Return to hideout failed', e);
      this.returningToHideout = false;
      this.hintText.setText('返回藏身处失败，请重试');
    }
  }

  update(time: number, delta: number): void {
    const input = InputManager;
    if (this.started && !this.ended) {
      this.frameCounter++;
      const keys = this.buildInputKeys();
      const dt = Math.min(delta / 1000, 0.1);
      if (this.selfRect.visible) {
        this.predictor.applyInput(keys, dt);
      }
      const pointer = this.input.activePointer;
      const worldPoint = this.cameras.main.getWorldPoint(pointer.x, pointer.y);
      const aimAngle = Math.atan2(worldPoint.y - this.predictor.centerY, worldPoint.x - this.predictor.centerX);
      const mouseButtons = (pointer.leftButtonDown() ? 1 : 0) | (pointer.rightButtonDown() ? 2 : 0);

      if (keys !== this.lastSentKeys || time - this.lastInputSentAt >= 33) {
        this.raidClient.sendInput(keys, aimAngle, mouseButtons, Math.floor(time / 16.67));
        this.lastSentKeys = keys;
        this.lastInputSentAt = time;
      }
      if (input.isPressed(InputAction.QUICK_SLOT_1)) this.requestSwitchSlot(0);
      if (input.isPressed(InputAction.QUICK_SLOT_2)) this.requestSwitchSlot(1);
      if (input.isPressed(InputAction.QUICK_SLOT_3)) this.useFirstMedicalItem();
      if (input.isPressed(InputAction.QUICK_SLOT_4)) this.cycleActiveAmmo();
      // 打开搜刮/背包面板或点击面板 UI 时，左键点击不应触发射击；松开鼠标后才恢复开火
      const panelOpen = this.lootContainerCode !== null || this.inventoryOpen;
      if (panelOpen && input.isMouseDown(0)) {
        this.uiClickSuppressFire = true;
      }
      if (!input.isMouseDown(0)) {
        this.uiClickSuppressFire = false;
      }
      if (!panelOpen && !this.uiClickSuppressFire && input.isDown(InputAction.FIRE)
        && time - this.lastFireSentAt >= 90) {
        this.raidClient.sendFire(this.activeWeaponSlot, aimAngle);
        this.lastFireSentAt = time;
      }
      if (input.isPressed(InputAction.RELOAD)) {
        this.raidClient.sendReload(this.activeWeaponSlot);
      }
      if (input.isPressed(InputAction.INVENTORY)) {
        if (this.inventoryOpen || this.lootContainerCode) {
          this.closePanels();
        } else {
          this.inventoryOpen = true;
          this.renderInventoryPanel();
        }
      }
      if (input.isPressed(InputAction.INTERACT)) {
        const extract = this.findNearbyExtract();
        if (extract) {
          this.raidClient.sendExtract(extract.code);
        } else {
          const container = this.findNearbyContainer();
          if (container) {
            if (container.state === 'unsearched') {
              this.raidClient.sendInteract(container.containerCode, InteractAction.Search);
            } else if (container.state === 'searched') {
              this.lootContainerCode = container.containerCode;
              this.inventoryOpen = false;
              this.renderLootPanel();
            }
          }
        }
      }

      this.selfRect.setPosition(this.predictor.x, this.predictor.y);
      this.cameras.main.scrollX = Phaser.Math.Clamp(
        this.predictor.centerX - this.scale.width / 2, 0,
        Math.max(0, this.mapWidthTiles * this.mapTileSize - this.scale.width));
      this.cameras.main.scrollY = Phaser.Math.Clamp(
        this.predictor.centerY - this.scale.height / 2, 0,
        Math.max(0, this.mapHeightTiles * this.mapTileSize - this.scale.height));
      this.updateTimer();
    }
    this.updateLatencyHud();
    input.update();
  }

  private updateLatencyHud(): void {
    if (!this.latencyText) return;
    const now = Date.now();
    if (now - this.lastLatencyAt < 500) return;
    this.lastLatencyAt = now;
    let label: string;
    let color: string;
    if (!this.network.wsIsConnected) {
      label = '延迟 --';
      color = '#888888';
    } else {
      const latency = Math.round(this.network.latency);
      label = `延迟 ${latency}ms`;
      color = latency <= 60 ? '#4ad94a' : (latency <= 120 ? '#d9b04a' : '#ff7b72');
    }
    if (label !== this.lastLatencyLabel) {
      this.latencyText.setText(label);
      this.lastLatencyLabel = label;
    }
    if (color !== this.lastLatencyColor) {
      this.latencyText.setColor(color);
      this.lastLatencyColor = color;
    }
  }

  private cycleActiveAmmo(): void {
    const weapon = this.selfWeapons[this.activeWeaponSlot];
    if (!weapon) return;
    const compatible = getAmmoCatalog().filter((ammo) =>
      ammo.caliber === weapon.caliber
      && this.selfInventory.some((item) => item.itemId === ammo.id && (item.count ?? 1) > 0));
    if (compatible.length === 0) {
      this.hintText.setText('背包中没有该口径的备用弹药');
      return;
    }
    const currentIndex = compatible.findIndex((ammo) => ammo.id === weapon.selectedAmmoId);
    const next = compatible[(currentIndex + 1) % compatible.length];
    this.raidClient.sendSelectAmmo(this.activeWeaponSlot, next.id);
    this.hintText.setText(`已选择弹种：${next.name}，按 R 换弹`);
  }

  private useFirstMedicalItem(): void {
    const item = this.selfInventory.find((entry) =>
      entry.category === 'MEDICAL' || entry.itemId === 'bandage' || entry.itemId === 'medkit');
    if (!item) {
      this.hintText.setText('背包中没有可使用的医疗物品');
      return;
    }
    this.raidClient.sendUseItem(3, item.itemInstanceCode);
  }

  private buildInputKeys(): number {
    const input = InputManager;
    let keys = 0;
    if (input.isDown(InputAction.MOVE_LEFT)) keys |= InputKeys.Left;
    if (input.isDown(InputAction.MOVE_RIGHT)) keys |= InputKeys.Right;
    if (input.isDown(InputAction.MOVE_UP)) keys |= InputKeys.Up;
    if (input.isDown(InputAction.MOVE_DOWN)) keys |= InputKeys.Down;
    if (input.isDown(InputAction.JUMP)) keys |= InputKeys.Jump;
    if (input.isDown(InputAction.CROUCH)) keys |= InputKeys.Crouch;
    if (input.isDown(InputAction.SPRINT)) keys |= InputKeys.Sprint;
    return keys;
  }

  private findNearbyExtract(): ExtractPointInfo | null {
    for (const extract of this.extractPoints) {
      const dist = Math.hypot(extract.x + 40 - this.predictor.centerX, extract.y + 48 - this.predictor.centerY);
      if (dist <= 90) return extract;
    }
    return null;
  }

  private updateTimer(): void {
    if (!this.startPayload) return;
    const elapsed = Math.max(0, (Date.now() + this.network.serverTimeDelta - this.startPayload.serverTime) / 1000);
    const remaining = Math.max(0, Math.floor(this.startPayload.durationSeconds - elapsed));
    const m = Math.floor(remaining / 60);
    const s = remaining % 60;
    this.timerText.setText(`${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`);
    const nearExtract = this.findNearbyExtract();
    const nearContainer = this.findNearbyContainer();
    if (nearExtract) {
      this.hintText.setText(`按 F 撤离 (${nearExtract.code})`);
    } else if (nearContainer) {
      const action = nearContainer.containerType === 'corpse'
        ? '搜刮尸体'
        : (nearContainer.state === 'unsearched' ? '搜索容器'
          : (nearContainer.state === 'searching' ? '搜索中...' : '查看/拾取'));
      this.hintText.setText(`按 F ${action}  |  1/2 切枪  3 医疗  4 切弹种  |  Tab 背包`);
    } else {
      this.hintText.setText('1/2 切枪  3 用绷带  4 切弹种  |  Tab 背包  |  靠近容器/尸体按 F  |  撤离点按 F 撤离');
    }
  }

  async onLeave(): Promise<void> {
    if (this.networkStatusHandler) {
      this.network.wsOffStatus(this.networkStatusHandler);
      this.networkStatusHandler = null;
    }
    this.settlementTimer?.remove();
    this.settlementTimer = null;
    if (!this.ended && this.started) {
      this.raidClient.leaveRoom();
    }
    this.raidClient.disconnect();
    this.remoteRects.forEach((r) => r.destroy());
    this.aiRects.forEach((r) => r.destroy());
    this.remoteRects.clear();
    this.aiRects.clear();
    this.containerRects.forEach((r) => r.destroy());
    this.containerRects.clear();
    this.closePanels();
  }
}

function formatDuration(seconds: number): string {
  const m = Math.floor(seconds / 60);
  const s = Math.floor(seconds % 60);
  return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
}

// 保留类型引用，防止未使用告警（EventBus/GameMessageType 供后续事件扩展）
void GameMessageType;
