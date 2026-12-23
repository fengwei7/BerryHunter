import type {EntitySnapshot, PlayerSnapshot, RaidSnapshotPayload} from './protocol';

export interface SampledEntity {
  entityCode: string;
  entityType: string;
  x: number;
  y: number;
  vx: number;
  vy: number;
  state: string;
  onGround: boolean;
  health: number;
}

interface SampledPlayer {
  entityCode: string;
  userCode: string;
  x: number;
  y: number;
  vx: number;
  vy: number;
  state: string;
  onGround: boolean;
  lastProcessedSeq: number;
}

/**
 * 快照插值器：按服务端时间在两个 20Hz 快照之间线性插值。
 * 其他实体以 1~2 个快照间隔延迟平滑渲染；自身由预测/纠正逻辑覆盖。
 */
export class SnapshotInterpolator {
  private readonly delayMs: number;
  private readonly maxSnapshots: number;
  private snapshots: RaidSnapshotPayload[] = [];

  constructor(delayMs = 100, maxSnapshots = 20) {
    this.delayMs = delayMs;
    this.maxSnapshots = maxSnapshots;
  }

  push(snapshot: RaidSnapshotPayload): void {
    if (!snapshot || typeof snapshot.serverTime !== 'number') return;
    this.snapshots.push(snapshot);
    this.snapshots.sort((a, b) => a.serverTime - b.serverTime || a.tick - b.tick);
    while (this.snapshots.length > this.maxSnapshots) {
      this.snapshots.shift();
    }
  }

  clear(): void {
    this.snapshots = [];
  }

  sample(renderServerTimeMs: number): Map<string, SampledPlayer> {
    const result = new Map<string, SampledPlayer>();
    if (this.snapshots.length === 0) return result;

    const renderTime = renderServerTimeMs - this.delayMs;
    let older: RaidSnapshotPayload | null = null;
    let newer: RaidSnapshotPayload | null = null;
    for (const snapshot of this.snapshots) {
      if (snapshot.serverTime <= renderTime) {
        older = snapshot;
      } else if (!newer) {
        newer = snapshot;
        break;
      }
    }
    const baseSnapshot = older ?? newer ?? this.snapshots[this.snapshots.length - 1];
    if (!newer || baseSnapshot === newer) {
      this.putAll(result, baseSnapshot.players);
      return result;
    }

    const span = Math.max(1, newer.serverTime - baseSnapshot.serverTime);
    const alpha = Math.min(1, Math.max(0, (renderTime - baseSnapshot.serverTime) / span));
    const newerByCode = new Map(newer.players.map((p) => [p.entityCode, p]));

    for (const from of baseSnapshot.players) {
      const to = newerByCode.get(from.entityCode);
      if (!to) {
        result.set(from.entityCode, this.toSampled(from));
        continue;
      }
      result.set(from.entityCode, {
        entityCode: from.entityCode,
        userCode: from.userCode,
        x: from.x + (to.x - from.x) * alpha,
        y: from.y + (to.y - from.y) * alpha,
        vx: from.vx + (to.vx - from.vx) * alpha,
        vy: from.vy + (to.vy - from.vy) * alpha,
        state: to.state,
        onGround: to.onGround,
        lastProcessedSeq: to.lastProcessedSeq,
      });
    }
    for (const to of newer.players) {
      if (!baseSnapshot.players.some((p) => p.entityCode === to.entityCode)) {
        result.set(to.entityCode, this.toSampled(to));
      }
    }
    return result;
  }

  sampleAi(renderServerTimeMs: number): Map<string, SampledEntity> {
    const result = new Map<string, SampledEntity>();
    if (this.snapshots.length === 0) return result;
    const renderTime = renderServerTimeMs - this.delayMs;
    let older: RaidSnapshotPayload | null = null;
    let newer: RaidSnapshotPayload | null = null;
    for (const snapshot of this.snapshots) {
      if (snapshot.serverTime <= renderTime) {
        older = snapshot;
      } else if (!newer) {
        newer = snapshot;
        break;
      }
    }
    const base = older ?? newer ?? this.snapshots[this.snapshots.length - 1];
    const baseAi = base.ai ?? [];
    if (!newer || base === newer) {
      for (const e of baseAi) result.set(e.entityCode, this.toSampledEntity(e));
      return result;
    }
    const newerAi = newer.ai ?? [];
    const span = Math.max(1, newer.serverTime - base.serverTime);
    const alpha = Math.min(1, Math.max(0, (renderTime - base.serverTime) / span));
    const newerByCode = new Map(newerAi.map((e) => [e.entityCode, e]));
    for (const from of baseAi) {
      const to = newerByCode.get(from.entityCode);
      if (!to) {
        result.set(from.entityCode, this.toSampledEntity(from));
        continue;
      }
      result.set(from.entityCode, {
        entityCode: from.entityCode,
        entityType: from.entityType,
        x: from.x + (to.x - from.x) * alpha,
        y: from.y + (to.y - from.y) * alpha,
        vx: from.vx + (to.vx - from.vx) * alpha,
        vy: from.vy + (to.vy - from.vy) * alpha,
        state: to.state,
        onGround: to.onGround,
        health: to.health,
      });
    }
    return result;
  }

  private toSampledEntity(e: EntitySnapshot): SampledEntity {
    return {
      entityCode: e.entityCode,
      entityType: e.entityType,
      x: e.x,
      y: e.y,
      vx: e.vx,
      vy: e.vy,
      state: e.state,
      onGround: e.onGround,
      health: e.health,
    };
  }

  private putAll(target: Map<string, SampledPlayer>, players: PlayerSnapshot[]): void {
    for (const player of players) {
      target.set(player.entityCode, this.toSampled(player));
    }
  }

  private toSampled(player: PlayerSnapshot): SampledPlayer {
    return {
      entityCode: player.entityCode,
      userCode: player.userCode,
      x: player.x,
      y: player.y,
      vx: player.vx,
      vy: player.vy,
      state: player.state,
      onGround: player.onGround,
      lastProcessedSeq: player.lastProcessedSeq,
    };
  }
}
