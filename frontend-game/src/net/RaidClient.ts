import {NetworkManager} from '../core/NetworkManager';
import {
  GameMessageType,
  InputKeys,
  InteractAction,
  MapGenerationMode,
  RaidStatus,
  type ErrorPayload,
  type GameFrame,
  type RaidEndPayload,
  type RaidChunkPayload,
  type RaidEventPayload,
  type RaidSnapshotPayload,
  type RaidStartPayload,
  type RoomStatePayload,
} from './protocol';
import {SnapshotInterpolator} from './SnapshotInterpolator';

export interface RaidHandlers {
  onRoomState?: (payload: RoomStatePayload) => void;
  onStart?: (payload: RaidStartPayload) => void;
  onSnapshot?: (payload: RaidSnapshotPayload) => void;
  onChunk?: (payload: RaidChunkPayload) => void;
  onEvent?: (payload: RaidEventPayload) => void;
  onEnd?: (payload: RaidEndPayload) => void;
  onError?: (payload: ErrorPayload) => void;
}

/**
 * 游戏局内网络会话（C1）：
 * - 维护当前房间/战局/自身实体编码与输入 seq；
 * - 封装客户端意图上报（输入/开火/换弹/交互/撤离等）；
 * - 维护最新快照与插值器，供渲染层采样。
 *
 * 仅在客户端发送意图；位置/伤害/掉落/随机结果均由服务端判定。
 */
export class RaidClient {
  private static instance: RaidClient;
  private readonly network = NetworkManager.getInstance();
  private readonly interpolator = new SnapshotInterpolator();

  private handlers: RaidHandlers = {};
  private localUserCode = '';
  private roomCode = '';
  private raidCode = '';
  private selfEntityCode = '';
  private tickRate = 60;
  private snapshotEveryTicks = 3;
  private inputSeq = 0;
  private lastProcessedSeq = 0;
  private latestSnapshot: RaidSnapshotPayload | null = null;
  private bound = false;
  private pendingRejoin: { type: GameMessageType; data: unknown } | null = null;

  private constructor() {}

  static getInstance(): RaidClient {
    if (!RaidClient.instance) {
      RaidClient.instance = new RaidClient();
    }
    return RaidClient.instance;
  }

  setHandlers(handlers: RaidHandlers): void {
    this.handlers = handlers;
  }

  connect(): void {
    this.bindListeners();
    this.network.wsConnect();
  }

  disconnect(): void {
    this.pendingRejoin = null;
    this.network.wsDisconnect();
    this.inputSeq = 0;
    this.lastProcessedSeq = 0;
    this.latestSnapshot = null;
    this.interpolator.clear();
  }

  join(userCode: string, options?: {
    mapTemplateCode?: string;
    mapMode?: MapGenerationMode;
    mapSeed?: string;
    durationSeconds?: number;
    roomCode?: string;
    mode?: 'solo' | 'multiplayer' | string;
    maxPlayers?: number;
  }): void {
    this.localUserCode = userCode;
    this.inputSeq = 0;
    this.lastProcessedSeq = 0;
    this.selfEntityCode = '';
    this.interpolator.clear();
    this.bindListeners();
    const data = {
      mapTemplateCode: options?.mapTemplateCode,
      mapMode: options?.mapMode,
      mapSeed: options?.mapSeed,
      durationSeconds: options?.durationSeconds,
      roomCode: options?.roomCode,
      mode: options?.mode ?? 'solo',
      maxPlayers: options?.maxPlayers,
    };
    this.pendingRejoin = { type: GameMessageType.RoomJoin, data };
    this.network.wsSend(GameMessageType.RoomJoin, data);
  }

  match(userCode: string, options?: {
    mapTemplateCode?: string;
    mapSeed?: string;
    durationSeconds?: number;
    maxPlayers?: number;
  }): void {
    this.localUserCode = userCode;
    this.inputSeq = 0;
    this.lastProcessedSeq = 0;
    this.selfEntityCode = '';
    this.interpolator.clear();
    this.bindListeners();
    const data = {
      mapTemplateCode: options?.mapTemplateCode,
      mapSeed: options?.mapSeed,
      durationSeconds: options?.durationSeconds,
      maxPlayers: options?.maxPlayers,
    };
    this.pendingRejoin = { type: GameMessageType.RoomMatch, data };
    this.network.wsSend(GameMessageType.RoomMatch, data);
  }

  setReady(ready: boolean): void {
    this.network.wsSend(GameMessageType.RoomReady, { ready });
  }

  startRaid(): void {
    this.network.wsSend(GameMessageType.RoomStart, {});
  }

  /** 上报输入状态（建议每帧采样、按网络节流调用；seq 自动递增） */
  sendInput(keys: number, mouseAngle: number, mouseButtons: number, clientTick: number): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidInput, { seq, keys, mouseAngle, mouseButtons, clientTick });
    return seq;
  }

  sendFire(weaponSlot: number, aimAngle: number): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidFire, { seq, weaponSlot, aimAngle });
    return seq;
  }

  sendReload(weaponSlot: number): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidReload, { seq, weaponSlot });
    return seq;
  }

  sendInteract(targetCode: string | null, action: InteractAction): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidInteract, { seq, targetCode, action });
    return seq;
  }

  sendUseItem(slot: number, targetCode?: string): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidUseItem, { seq, slot, targetCode });
    return seq;
  }

  sendSwitchSlot(slot: number): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidSwitch, { seq, slot });
    return seq;
  }

  sendSelectAmmo(weaponSlot: number, ammoId: string): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidSelectAmmo, { seq, weaponSlot, ammoId });
    return seq;
  }

  sendExtract(extractPointCode: string): number {
    const seq = ++this.inputSeq;
    this.network.wsSend(GameMessageType.RaidExtract, { seq, extractPointCode });
    return seq;
  }

  leaveRoom(): void {
    this.pendingRejoin = null;
    this.network.wsSend(GameMessageType.RoomLeave, {});
  }

  get currentRoomCode(): string {
    return this.roomCode;
  }

  get currentRaidCode(): string {
    return this.raidCode;
  }

  get currentSelfEntityCode(): string {
    return this.selfEntityCode;
  }

  get currentTickRate(): number {
    return this.tickRate;
  }

  get currentSnapshotEveryTicks(): number {
    return this.snapshotEveryTicks;
  }

  get latestProcessedSeq(): number {
    return this.lastProcessedSeq;
  }

  get latestSnapshotData(): RaidSnapshotPayload | null {
    return this.latestSnapshot;
  }

  /** 按服务端时间采样插值后的玩家位置；renderServerTime 建议为 Date.now() + NetworkManager.serverTimeDelta */
  samplePlayers(renderServerTime = Date.now() + this.network.serverTimeDelta) {
    return this.interpolator.sample(renderServerTime);
  }

  sampleAi(renderServerTime = Date.now() + this.network.serverTimeDelta) {
    return this.interpolator.sampleAi(renderServerTime);
  }

  private bindListeners(): void {
    if (this.bound) return;
    this.bound = true;
    this.network.wsOnOpen((reconnected) => {
      if (reconnected && this.pendingRejoin) {
        this.network.wsSend(this.pendingRejoin.type, this.pendingRejoin.data);
      }
    });
    this.network.wsOn<RoomStatePayload>(GameMessageType.RoomState, (payload) => {
      this.roomCode = payload.roomCode;
      const self = payload.players.find((p) => p.userCode === this.localUserCode);
      if (self) {
        this.selfEntityCode = self.entityCode;
      }
      this.handlers.onRoomState?.(payload);
    });
    this.network.wsOn<RaidStartPayload>(GameMessageType.RaidStart, (payload) => {
      this.roomCode = payload.roomCode;
      this.raidCode = payload.raidCode;
      this.tickRate = payload.tickRate;
      this.snapshotEveryTicks = payload.snapshotEveryTicks;
      this.handlers.onStart?.(payload);
    });
    this.network.wsOn<RaidSnapshotPayload>(GameMessageType.RaidSnapshot, (payload) => {
      this.latestSnapshot = payload;
      this.interpolator.push(payload);
      const self = payload.players.find((p) => p.userCode === this.localUserCode);
      if (self) {
        this.selfEntityCode = self.entityCode;
        this.lastProcessedSeq = Math.max(this.lastProcessedSeq, self.lastProcessedSeq);
      }
      this.handlers.onSnapshot?.(payload);
    });
    this.network.wsOn<RaidChunkPayload>(GameMessageType.RaidChunk, (payload) => {
      this.handlers.onChunk?.(payload);
    });
    this.network.wsOn<RaidEventPayload>(GameMessageType.RaidEvent, (payload) => {
      this.handlers.onEvent?.(payload);
    });
    this.network.wsOn<RaidEndPayload>(GameMessageType.RaidEnd, (payload) => {
      this.handlers.onEnd?.(payload);
    });
    this.network.wsOn<ErrorPayload>(GameMessageType.Error, (payload) => {
      this.handlers.onError?.(payload);
    });
    this.network.wsOn<GameFrame>('*', () => {
      // 预留通配监听（调试/日志）
    });
  }
}

export {InputKeys, RaidStatus};
