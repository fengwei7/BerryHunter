/**
 * 游戏服务端协议契约（与后端 simulation/protocol 枚举/字段保持一致）。
 * 注意：客户端只使用 *Code 标识（userCode/roomCode/raidCode/entityCode 等），
 * 禁止出现数据库主键 id / 内部 userId。
 */

export const PROTOCOL_VERSION = 1;
export const DEFAULT_MAP_TEMPLATE_CODE = 'factory';
export const DEFAULT_EXTRACT_POINT_CODE = 'extract-default';
export const DEFAULT_RAID_DURATION_SECONDS = 1800;

export enum GameMessageType {
  // 客户端 -> 服务端
  RoomJoin = 'room.join',
  RoomMatch = 'room.match',
  RoomStart = 'room.start',
  RoomReady = 'room.ready',
  RoomLeave = 'room.leave',
  RaidInput = 'raid.input',
  RaidFire = 'raid.fire',
  RaidReload = 'raid.reload',
  RaidInteract = 'raid.interact',
  RaidExtract = 'raid.extract',
  RaidAck = 'raid.ack',
  RaidSwitch = 'raid.switch',
  RaidSelectAmmo = 'raid.selectAmmo',
  RaidUseItem = 'raid.useItem',

  // 服务端 -> 客户端
  RoomState = 'room.state',
  RaidStart = 'raid.start',
  RaidSnapshot = 'raid.snapshot',
  RaidChunk = 'raid.chunk',
  RaidEvent = 'raid.event',
  RaidCorrection = 'raid.correction',
  RaidEnd = 'raid.end',

  // 通用
  Ping = 'ping',
  Pong = 'pong',
  Error = 'error',
  Kick = 'kick',
}

export enum RaidStatus {
  Extracted = 'extracted',
  Died = 'died',
  Missing = 'missing',
  Aborted = 'aborted',
}

export enum MapGenerationMode {
  Standard = 'standard',
  Endless = 'endless',
}

export enum PlayerState {
  Idle = 'idle',
  Walk = 'walk',
  Run = 'run',
  Crouch = 'crouch',
  Jump = 'jump',
  Fall = 'fall',
  Ladder = 'ladder',
  Dead = 'dead',
}

export enum InteractAction {
  Open = 'open',
  Close = 'close',
  Search = 'search',
  Pickup = 'pickup',
  Drop = 'drop',
  Unlock = 'unlock',
  Use = 'use',
}

export enum InputKeys {
  Left = 1 << 0,
  Right = 1 << 1,
  Up = 1 << 2,
  Down = 1 << 3,
  Jump = 1 << 4,
  Crouch = 1 << 5,
  Sprint = 1 << 6,
  Interact = 1 << 7,
}

export interface GameFrame<T = unknown> {
  type: GameMessageType | string;
  data: T;
}

export interface RoomPlayerInfo {
  userCode: string;
  entityCode: string;
  ready: boolean;
}

export interface RoomStatePayload {
  roomCode: string;
  status: string;
  maxPlayers: number;
  players: RoomPlayerInfo[];
}

export interface ChunkPlacement {
  chunkCode: string;
  x: number;
  y: number;
}

export interface ExtractPointInfo {
  code: string;
  x: number;
  y: number;
  type: string;
}

export interface MapGeometryPayload {
  widthTiles: number;
  heightTiles: number;
  tileSize: number;
  rows: string[];
}

export interface RaidStartPayload {
  protocolVersion: number;
  roomCode: string;
  raidCode: string;
  mapTemplateCode: string;
  mapMode: string;
  mapSeed: string;
  layoutHash: string;
  chunks: ChunkPlacement[];
  extractPoints: ExtractPointInfo[];
  mapGeometry: MapGeometryPayload;
  configVersion: string;
  startTick: number;
  tickRate: number;
  snapshotEveryTicks: number;
  durationSeconds: number;
  serverTime: number;
}

export interface WeaponSnapshot {
  weaponCode: string;
  name: string;
  ammoInMag: number;
  reserveAmmo: number;
  durability: number;
  maxDurability: number;
  caliber: string;
  loadedAmmoId: string;
  loadedAmmoName: string;
  selectedAmmoId: string;
  selectedAmmoName: string;
}

export interface PlayerSnapshot {
  entityCode: string;
  userCode: string;
  x: number;
  y: number;
  vx: number;
  vy: number;
  state: PlayerState | string;
  onGround: boolean;
  lastProcessedSeq: number;
  health: number;
  inventory: ItemInstance[];
  activeWeaponSlot: number;
  weapons: WeaponSnapshot[];
  walkSpeed: number;
  sprintSpeed: number;
  crouchSpeed: number;
  jumpSpeed: number;
}

export interface EntitySnapshot {
  entityCode: string;
  entityType: string;
  x: number;
  y: number;
  vx: number;
  vy: number;
  state: PlayerState | string;
  onGround: boolean;
  health: number;
}

export interface ContainerSnapshot {
  containerCode: string;
  containerType: string;
  x: number;
  y: number;
  state: string;
  searchTicksRemaining: number;
  items: ItemInstance[];
}

export interface RaidSnapshotPayload {
  tick: number;
  serverTime: number;
  players: PlayerSnapshot[];
  ai: EntitySnapshot[];
  containers: ContainerSnapshot[];
}

export interface RaidChunkPayload {
  chunkIndex: number;
  chunkCode: string;
  originTileX: number;
  widthTiles: number;
  heightTiles: number;
  tileSize: number;
  rows: string[];
  extractPoints: ExtractPointInfo[];
}

export interface RaidEventPayload {
  eventCode: number;
  tick: number;
  events: Array<{ type: string; data: unknown }>;
}

export interface RaidResultSummary {
  raidCode: string;
  status: RaidStatus | string;
  durationSeconds: number;
  killsAi: number;
  extractedItems: ItemInstance[];
  lostItems: ItemInstance[];
  dogTags: ItemInstance[];
}

export interface ItemInstance {
  itemInstanceCode: string;
  itemId: string;
  name: string;
  category: string;
  weight: number;
  gridWidth: number;
  gridHeight: number;
  count?: number;
  durability?: number;
  mods?: string[];
  affixes: AffixInstance[];
}

export interface AffixInstance {
  affixId: string;
  name: string;
  flavorText: string;
  slot: string;
  tier: number;
  stats: AffixStatValue[];
}

export interface AffixStatValue {
  statKey: string;
  op: string;
  group: string;
  value: number;
}

export interface RaidEndPayload {
  roomCode: string;
  raidCode: string;
  status: RaidStatus | string;
  result: RaidResultSummary;
}

export interface ErrorPayload {
  code: number;
  message: string;
}

export interface PongPayload {
  serverTime: number;
}

export function isGameMessageType(value: string): value is GameMessageType {
  return Object.values(GameMessageType).includes(value as GameMessageType);
}
