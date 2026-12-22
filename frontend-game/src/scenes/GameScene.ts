import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {InputAction, InputManager} from '../core/InputManager';
import {AudioManager} from '../core/AudioManager';
import {SaveManager} from '../core/SaveManager';
import {COMBAT, PHYSICS} from '../config/constants';

/**
 * GameScene — 战斗场景
 *
 * MVP 阶段职责：
 * 1. 加载固定测试地图（简单平台）
 * 2. 玩家基础移动（WASD/左右、跳跃、蹲伏）
 * 3. 基础射击（鼠标瞄准、左键开火）
 * 4. 撤离点触发
 * 5. 局内 HUD（血量、弹药、倒计时）
 *
 * 后续扩展：AI 生成、搜刮系统、完整弹道、地图随机化
 */

export class GameScene extends Phaser.Scene {
  private player!: Phaser.Physics.Arcade.Sprite;
  private platforms!: Phaser.Physics.Arcade.StaticGroup;
  private bullets!: Phaser.Physics.Arcade.Group;
  private cursors!: Phaser.Types.Input.Keyboard.CursorKeys;

  // 玩家状态
  private playerHP = 100;
  private ammoCurrent = 30;
  private ammoReserve = 90;
  private isADS = false;
  private isCrouch = false;
  private isReloading = false;

  // HUD
  private hpText!: Phaser.GameObjects.Text;
  private ammoText!: Phaser.GameObjects.Text;
  private timerText!: Phaser.GameObjects.Text;
  private raidTime = 30 * 60; // 30 分钟
  private timerEvent!: Phaser.Time.TimerEvent;

  // 地图数据
  private mapId!: string;
  private mapSeed!: string;
  private gameMode!: string;

  constructor() {
    super({ key: SceneKey.GAME });
  }

  init(data: { mapId: string; mapSeed: string; gameMode: string }): void {
    this.mapId = data.mapId;
    this.mapSeed = data.mapSeed;
    this.gameMode = data.gameMode;
  }

  create(): void {
    const { width, height } = this.scale;

    // 绑定音频
    AudioManager.setScene(this);

    // ===== 创建测试地图 =====
    this.platforms = this.physics.add.staticGroup();

    // 地面
    this.platforms.create(width / 2, height - 20, '').setDisplaySize(width, 40).refreshBody();
    // 平台（临时用 Graphics 绘制，后续替换为 tilemap）
    this.createPlatform(200, height - 120, 150, 20);
    this.createPlatform(500, height - 220, 150, 20);
    this.createPlatform(800, height - 160, 200, 20);
    this.createPlatform(1000, height - 280, 150, 20);

    // 撤离点区域
    const extractZone = this.add.rectangle(width - 80, height - 80, 80, 80, 0x4ad94a, 0.3);
    this.add.text(width - 80, height - 80, 'EXTRACT', {
      fontSize: '12px',
      fontFamily: 'monospace',
      color: '#4ad94a',
    }).setOrigin(0.5);

    // ===== 创建玩家 =====
    this.player = this.physics.add.sprite(100, height - 100, '');
    this.player.setDisplaySize(32, 48);
    this.player.setTint(0x4a90d9);
    this.player.setCollideWorldBounds(true);
    this.player.setBounce(0);
    this.player.setDragX(PHYSICS.FRICTION * 1000);

    // 玩家碰撞
    this.physics.add.collider(this.player, this.platforms);

    // ===== 子弹组 =====
    this.bullets = this.physics.add.group({
      defaultKey: null,
      maxSize: 50,
    });

    // ===== 输入 =====
    this.cursors = this.input.keyboard!.createCursorKeys();

    // ===== HUD =====
    this.createHUD();

    // ===== 倒计时 =====
    this.timerEvent = this.time.addEvent({
      delay: 1000,
      callback: this.onTimerTick,
      callbackScope: this,
      loop: true,
    });

    console.log(`[GameScene] Raid started: ${this.mapId} (${this.mapSeed}), mode: ${this.gameMode}`);
  }

  private createPlatform(x: number, y: number, w: number, h: number): void {
    const gfx = this.add.graphics();
    gfx.fillStyle(0x3a3a3a, 1);
    gfx.fillRect(x - w / 2, y - h / 2, w, h);
    const platform = this.platforms.create(x, y, '').setDisplaySize(w, h).refreshBody();
    platform.setVisible(false); // 隐藏默认 sprite，用 gfx 显示
  }

  private createHUD(): void {
    const { width } = this.scale;

    // 血量
    this.hpText = this.add.text(20, 20, `HP: ${this.playerHP}`, {
      fontSize: '18px',
      fontFamily: 'monospace',
      color: '#4ad94a',
    });

    // 弹药
    this.ammoText = this.add.text(width - 150, 20, `${this.ammoCurrent} / ${this.ammoReserve}`, {
      fontSize: '18px',
      fontFamily: 'monospace',
      color: '#eeeeee',
    });

    // 倒计时
    this.timerText = this.add.text(width / 2, 20, this.formatTime(this.raidTime), {
      fontSize: '18px',
      fontFamily: 'monospace',
      color: '#eeeeee',
    }).setOrigin(0.5, 0);
  }

  update(_time: number, _delta: number): void {
    if (!this.player || !this.player.body) return;

    const input = InputManager;

    // 蹲伏
    this.isCrouch = input.isDown(InputAction.CROUCH);

    // 移动
    let speed: number = this.isCrouch ? PHYSICS.PLAYER_SPEED_CROUCH : PHYSICS.PLAYER_SPEED_WALK;
    if (input.isDown(InputAction.SPRINT) && !this.isCrouch) {
      speed = PHYSICS.PLAYER_SPEED_RUN;
    }

    const velocityX = (input.isDown(InputAction.MOVE_RIGHT) ? 1 : 0) -
                      (input.isDown(InputAction.MOVE_LEFT) ? 1 : 0);

    this.player.setVelocityX(velocityX * speed);

    // 跳跃
    if (input.isPressed(InputAction.JUMP) && this.player.body.blocked.down) {
      this.player.setVelocityY(PHYSICS.PLAYER_JUMP_VELOCITY);
    }

    // 蹲下时降低碰撞盒（简化：缩小显示尺寸）
    if (this.isCrouch) {
      this.player.setDisplaySize(32, 32);
    } else {
      this.player.setDisplaySize(32, 48);
    }

    // 瞄准（右键）
    this.isADS = input.isDown(InputAction.ADS);

    // 开火
    if (input.isDown(InputAction.FIRE) && !this.isReloading) {
      this.fireBullet();
    }

    // 换弹
    if (input.isPressed(InputAction.RELOAD) && !this.isReloading && this.ammoCurrent < 30) {
      this.reload();
    }

    // 更新子弹（超出边界销毁）
    this.bullets.children.iterate((bullet: Phaser.GameObjects.GameObject) => {
      const b = bullet as Phaser.Physics.Arcade.Image;
      if (!b.active) return false;
      if (b.x < 0 || b.x > this.scale.width || b.y < 0 || b.y > this.scale.height) {
        this.bullets.killAndHide(b);
      }
      return false;
    });

    // 帧结束：清空 justPressed/justReleased（必须在所有 isPressed 查询之后）
    input.update();
  }

  private fireBullet(): void {
    if (this.ammoCurrent <= 0) {
      this.reload();
      return;
    }

    const bullet = this.bullets.get(this.player.x, this.player.y - 10) as Phaser.Physics.Arcade.Image;
    if (!bullet) return;

    bullet.setActive(true).setVisible(true);
    bullet.setDisplaySize(8, 3);
    bullet.setTint(0xffff00);

    // 计算射击方向（朝向鼠标）
    const pointer = this.input.activePointer;
    const angle = Phaser.Math.Angle.Between(this.player.x, this.player.y, pointer.worldX, pointer.worldY);

    // 散布计算（简化）
    const spread = this.isADS ? COMBAT.SPREAD_BASE * COMBAT.SPREAD_ADS_MULTIPLIER : COMBAT.SPREAD_BASE;
    const finalAngle = angle + (Math.random() - 0.5) * spread;

    const velocity = this.physics.velocityFromRotation(finalAngle, COMBAT.BULLET_VELOCITY);
    bullet.setVelocity(velocity.x, velocity.y);
    bullet.setRotation(finalAngle);

    this.ammoCurrent--;
    this.updateAmmoText();

    // 后坐力（简化：给玩家一个微小向上的速度）
    if (this.isADS) {
      this.player.setVelocityY(this.player.body!.velocity.y - 5);
    }

    // 音效
    // AudioManager.playSFX('gunshot');
  }

  private reload(): void {
    if (this.ammoReserve <= 0) return;

    this.isReloading = true;
    console.log('[GameScene] Reloading...');

    // 简化换弹：1.5 秒后直接填满
    this.time.delayedCall(1500, () => {
      const needed = 30 - this.ammoCurrent;
      const toLoad = Math.min(needed, this.ammoReserve);
      this.ammoCurrent += toLoad;
      this.ammoReserve -= toLoad;
      this.isReloading = false;
      this.updateAmmoText();
      console.log('[GameScene] Reload complete');
    });
  }

  private onTimerTick(): void {
    this.raidTime--;
    this.timerText.setText(this.formatTime(this.raidTime));

    if (this.raidTime <= 0) {
      this.timerEvent.remove();
      this.endRaid('missing');
    }
  }

  private formatTime(seconds: number): string {
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
  }

  private updateAmmoText(): void {
    this.ammoText.setText(`${this.ammoCurrent} / ${this.ammoReserve}`);
  }

  /**
   * 结束战局
   */
  private async endRaid(status: 'extracted' | 'died' | 'missing'): Promise<void> {
    console.log(`[GameScene] Raid ended: ${status}`);
    this.timerEvent.remove();

    // 上传结算
    try {
      await SaveManager.syncRaidResult({
        raidId: `raid_${Date.now()}`,
        mapId: this.mapId,
        mapSeed: this.mapSeed,
        status,
        duration: 30 * 60 - this.raidTime,
        lootItems: [],
        lostItems: [],
        killsAi: 0,
        expGained: {},
      });
    } catch (e) {
      console.error('[GameScene] Failed to sync raid result', e);
    }

    // 返回藏身处
    GameManager.getInstance().switchScene(SceneKey.HIDEOUT);
  }

  /**
   * Scene 离开时的清理
   */
  async onLeave(): Promise<void> {
    this.timerEvent?.remove();
    // 如果战局还在进行，视为迷失
    if (this.raidTime > 0) {
      await this.endRaid('missing');
    }
  }
}
