import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {AudioManager} from '../core/AudioManager';
import {SaveManager} from '../core/SaveManager';
import {hideoutStore} from '../stores/hideout.store';
import {playerStore} from '../stores/player.store';

/**
 * HideoutScene — 藏身处场景
 *
 * 职责：
 * 1. 渲染藏身处背景（像素风侧视房间）
 * 2. 提供设施入口：仓库、装备台、工作台、商人
 * 3. 显示玩家货币、保险箱状态、角色属性
 * 4. 提供"出发"按钮进入地图选择/出征
 *
 * MVP 阶段：简化 UI，用文字按钮表示各设施。
 */

export class HideoutScene extends Phaser.Scene {
  private rublesText!: Phaser.GameObjects.Text;
  private stashCountText!: Phaser.GameObjects.Text;
  private healthText!: Phaser.GameObjects.Text;
  private staminaText!: Phaser.GameObjects.Text;

  constructor() {
    super({ key: SceneKey.HIDEOUT });
  }

  create(): void {
    const { width, height } = this.scale;
    const saveData = SaveManager.getSaveData();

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
      this.openStash();
    });

    this.createFacilityButton(width / 2, startY + gap, '🔫 Loadout (装备台)', () => {
      this.openLoadout();
    });

    this.createFacilityButton(width / 2, startY + gap * 2, '🔧 Workbench (工作台)', () => {
      this.openWorkbench();
    });

    this.createFacilityButton(width / 2, startY + gap * 3, '💰 Trader (商人)', () => {
      this.openTrader();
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

  private openStash(): void {
    console.log('[HideoutScene] Open stash');
  }

  private openLoadout(): void {
    console.log('[HideoutScene] Open loadout');
  }

  private openWorkbench(): void {
    console.log('[HideoutScene] Open workbench');
  }

  private openTrader(): void {
    console.log('[HideoutScene] Open trader');
  }

  private openDeploy(): void {
    console.log('[HideoutScene] Open deploy');
    GameManager.getInstance().switchScene(SceneKey.GAME, {
      mapTemplateCode: 'factory',
      mapSeed: `mvp_${Date.now()}`,
      durationSeconds: 1800,
    });
  }

  async onLeave(): Promise<void> {
    await SaveManager.forceSync();
  }
}
