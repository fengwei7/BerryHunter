import {InputKeys, type MapGeometryPayload} from './protocol';

/**
 * 客户端本地移动预测：与服务端 MovementPhysicsSystem 相同的固定步长/碰撞参数。
 * 服务端快照通过 reconcile 做权威纠正；预测仅用于自身移动手感。
 */

const TILE_SIZE = 32;
const PLAYER_WIDTH = 24;
const PLAYER_HEIGHT = 48;
const WALK_SPEED = 180;
const SPRINT_SPEED = 300;
const CROUCH_SPEED = 90;
const JUMP_SPEED = 430;
const GRAVITY = 1100;
const LADDER_SPEED = 130;
const MAX_FALL_SPEED = 900;
const GROUND_ACCEL = 2200;
const AIR_ACCEL = 1200;
const GROUND_FRICTION = 2600;
const AIR_FRICTION = 400;
const EPS = 1e-6;

interface TileGrid {
  width: number;
  height: number;
  rows: string[];
}

export class LocalPredictor {
  x = 0;
  y = 0;
  vx = 0;
  vy = 0;
  onGround = true;
  private grid: TileGrid | null = null;
  private prevKeys = 0;
  private jumpRequested = false;
  private initialized = false;
  private walkSpeed = WALK_SPEED;
  private sprintSpeed = SPRINT_SPEED;
  private crouchSpeed = CROUCH_SPEED;
  private jumpSpeed = JUMP_SPEED;

  /** 同步服务端最终移动属性（词条/狗牌可能改变移速、跳跃速度） */
  setMoveStats(walkSpeed?: number, sprintSpeed?: number, crouchSpeed?: number, jumpSpeed?: number): void {
    if (walkSpeed != null && Number.isFinite(walkSpeed) && walkSpeed > 0) this.walkSpeed = walkSpeed;
    if (sprintSpeed != null && Number.isFinite(sprintSpeed) && sprintSpeed > 0) this.sprintSpeed = sprintSpeed;
    if (crouchSpeed != null && Number.isFinite(crouchSpeed) && crouchSpeed > 0) this.crouchSpeed = crouchSpeed;
    if (jumpSpeed != null && Number.isFinite(jumpSpeed) && jumpSpeed > 0) this.jumpSpeed = jumpSpeed;
  }

  setMap(map: MapGeometryPayload): void {
    this.grid = {
      width: map.widthTiles,
      height: map.heightTiles,
      rows: map.rows,
    };
  }

  reset(x: number, y: number, vx: number, vy: number, onGround: boolean): void {
    this.x = x;
    this.y = y;
    this.vx = vx;
    this.vy = vy;
    this.onGround = onGround;
    this.initialized = true;
    this.prevKeys = 0;
    this.jumpRequested = false;
  }

  isInitialized(): boolean {
    return this.initialized;
  }

  appendChunk(rows: string[], widthTiles: number): void {
    if (!this.grid) return;
    const merged: string[] = [];
    const height = Math.max(this.grid.rows.length, rows.length);
    for (let y = 0; y < height; y++) {
      const existing = this.grid.rows[y] ?? '.'.repeat(this.grid.width);
      const extra = rows[y] ?? '.'.repeat(widthTiles);
      merged.push(existing + extra);
    }
    this.grid = {
      width: widthTiles,
      height: this.grid.height,
      rows: merged,
    };
  }

  get centerX(): number {
    return this.x + PLAYER_WIDTH * 0.5;
  }

  get centerY(): number {
    return this.y + PLAYER_HEIGHT * 0.5;
  }

  reconcile(serverX: number, serverY: number, serverVx: number, serverVy: number, onGround: boolean): void {
    if (!this.initialized) {
      this.reset(serverX, serverY, serverVx, serverVy, onGround);
      return;
    }
    const error = Math.hypot(serverX - this.x, serverY - this.y);
    if (error > 64) {
      this.reset(serverX, serverY, serverVx, serverVy, onGround);
    }
  }

  applyInput(keys: number, dt: number): void {
    if (!this.grid) return;
    const up = (keys & InputKeys.Up) !== 0;
    const down = (keys & InputKeys.Down) !== 0;
    const crouch = (keys & InputKeys.Crouch) !== 0;
    const sprint = (keys & InputKeys.Sprint) !== 0;
    const axis = ((keys & InputKeys.Right) !== 0 ? 1 : 0) - ((keys & InputKeys.Left) !== 0 ? 1 : 0);
    const jumpEdge = (keys & InputKeys.Jump) !== 0 && (this.prevKeys & InputKeys.Jump) === 0;
    if (jumpEdge) this.jumpRequested = true;
    this.prevKeys = keys;

    const onLadder = this.isLadderAtPixel(this.centerX, this.centerY);
    const climbing = onLadder && (up || down);
    if (climbing) {
      this.onGround = false;
      this.vx = approach(this.vx, 0, GROUND_FRICTION * dt);
      this.vy = (up ? -1 : 1) * LADDER_SPEED;
    } else {
      const maxSpeed = crouch ? this.crouchSpeed : (sprint && axis !== 0 ? this.sprintSpeed : this.walkSpeed);
      const targetVx = axis * maxSpeed;
      const accel = this.onGround ? GROUND_ACCEL : AIR_ACCEL;
      const friction = this.onGround ? GROUND_FRICTION : AIR_FRICTION;
      if (axis !== 0) {
        this.vx = approach(this.vx, targetVx, accel * dt);
      } else {
        this.vx = approach(this.vx, 0, friction * dt);
      }
      if (this.jumpRequested && this.onGround) {
        this.vy = -this.jumpSpeed;
        this.onGround = false;
      }
      this.vy = Math.min(this.vy + GRAVITY * dt, MAX_FALL_SPEED);
    }
    this.jumpRequested = false;

    const dx = this.vx * dt;
    const dy = this.vy * dt;
    const maxDelta = Math.max(Math.abs(dx), Math.abs(dy));
    const steps = Math.max(1, Math.ceil(maxDelta / (TILE_SIZE * 0.5)));
    const stepDx = dx / steps;
    const stepDy = dy / steps;
    for (let i = 0; i < steps; i++) {
      this.moveHorizontal(stepDx);
      this.moveVertical(stepDy);
    }
  }

  private moveHorizontal(dx: number): void {
    if (dx === 0 || !this.grid) return;
    let nx = this.x + dx;
    const minTy = Math.floor(this.y / TILE_SIZE);
    const maxTy = Math.floor((this.y + PLAYER_HEIGHT - EPS) / TILE_SIZE);
    if (dx > 0) {
      const tx = Math.floor((nx + PLAYER_WIDTH - EPS) / TILE_SIZE);
      for (let ty = minTy; ty <= maxTy; ty++) {
        if (this.isSolid(tx, ty)) {
          nx = tx * TILE_SIZE - PLAYER_WIDTH;
          this.vx = 0;
          break;
        }
      }
    } else {
      const tx = Math.floor(nx / TILE_SIZE);
      for (let ty = minTy; ty <= maxTy; ty++) {
        if (this.isSolid(tx, ty)) {
          nx = (tx + 1) * TILE_SIZE;
          this.vx = 0;
          break;
        }
      }
    }
    this.x = nx;
  }

  private moveVertical(dy: number): void {
    if (dy === 0 || !this.grid) return;
    let ny = this.y + dy;
    const oldBottom = this.y + PLAYER_HEIGHT;
    const minTx = Math.floor(this.x / TILE_SIZE);
    const maxTx = Math.floor((this.x + PLAYER_WIDTH - EPS) / TILE_SIZE);
    if (dy > 0) {
      const ty = Math.floor((ny + PLAYER_HEIGHT - EPS) / TILE_SIZE);
      let landed = false;
      for (let tx = minTx; tx <= maxTx; tx++) {
        if (this.isSolid(tx, ty)) {
          ny = ty * TILE_SIZE - PLAYER_HEIGHT;
          this.vy = 0;
          landed = true;
          break;
        }
        if (this.isOneWay(tx, ty) && oldBottom <= ty * TILE_SIZE + EPS) {
          ny = ty * TILE_SIZE - PLAYER_HEIGHT;
          this.vy = 0;
          landed = true;
          break;
        }
      }
      this.onGround = landed;
    } else {
      const ty = Math.floor(ny / TILE_SIZE);
      for (let tx = minTx; tx <= maxTx; tx++) {
        if (this.isSolid(tx, ty)) {
          ny = (ty + 1) * TILE_SIZE;
          this.vy = 0;
          break;
        }
      }
      this.onGround = false;
    }
    this.y = ny;
  }

  private tileAt(tx: number, ty: number): string {
    if (!this.grid) return '.';
    if (tx < 0 || tx >= this.grid.width || ty < 0 || ty >= this.grid.height) return '.';
    return this.grid.rows[ty]?.charAt(tx) ?? '.';
  }

  private isSolid(tx: number, ty: number): boolean {
    if (!this.grid) return false;
    if (tx < 0 || tx >= this.grid.width) return true;
    if (ty < 0) return false;
    if (this.grid.height <= ty) return true;
    return this.tileAt(tx, ty) === '#';
  }

  private isOneWay(tx: number, ty: number): boolean {
    return this.tileAt(tx, ty) === '=';
  }

  private isLadderAtPixel(px: number, py: number): boolean {
    const tx = Math.floor(px / TILE_SIZE);
    const ty = Math.floor(py / TILE_SIZE);
    return this.tileAt(tx, ty) === 'L';
  }
}

function approach(current: number, target: number, maxDelta: number): number {
  if (current < target) return Math.min(current + maxDelta, target);
  if (current > target) return Math.max(current - maxDelta, target);
  return target;
}
