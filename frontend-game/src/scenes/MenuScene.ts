import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {NetworkManager} from '../core/NetworkManager';
import {SaveManager} from '../core/SaveManager';
import {AudioManager} from '../core/AudioManager';

/**
 * MenuScene — 主菜单场景
 *
 * 职责：
 * 1. 显示游戏标题、版本号
 * 2. 登录/注册（接入后端 JWT）
 * 3. 设置入口（键位、画质、音量）
 * 4. 登录成功后拉取存档并进入藏身处
 */

export class MenuScene extends Phaser.Scene {
  constructor() {
    super({ key: SceneKey.MENU });
  }

  create(): void {
    const { width, height } = this.scale;

    // 背景色
    this.cameras.main.setBackgroundColor('#1a1a1a');

    // 标题
    this.add.text(width / 2, height / 3, 'BERRY HUNT', {
      fontSize: '64px',
      fontFamily: 'monospace',
      color: '#4a90d9',
      fontStyle: 'bold',
    }).setOrigin(0.5);

    // 版本号
    this.add.text(width / 2, height / 3 + 50, 'v0.0.1-dev', {
      fontSize: '14px',
      fontFamily: 'monospace',
      color: '#666666',
    }).setOrigin(0.5);

    // 登录按钮
    const loginBtn = this.createButton(width / 2, height / 2 + 40, 'Login', () => {
      this.handleLogin();
    });

    // 游客模式按钮（MVP 阶段方便测试）
    const guestBtn = this.createButton(width / 2, height / 2 + 100, 'Guest Mode', () => {
      this.handleGuestLogin();
    });

    // 设置按钮
    this.createButton(width / 2, height / 2 + 160, 'Settings', () => {
      this.openSettings();
    });

    // 绑定音频管理器
    AudioManager.setScene(this);
    // AudioManager.playBGM('menu_bgm'); // 资源就位后启用
  }

  private createButton(x: number, y: number, text: string, onClick: () => void): Phaser.GameObjects.Text {
    const btn = this.add.text(x, y, text, {
      fontSize: '24px',
      fontFamily: 'monospace',
      color: '#eeeeee',
      backgroundColor: '#2a2a2a',
      padding: { x: 20, y: 10 },
    })
      .setOrigin(0.5)
      .setInteractive({ useHandCursor: true });

    btn.on('pointerover', () => btn.setColor('#4a90d9'));
    btn.on('pointerout', () => btn.setColor('#eeeeee'));
    btn.on('pointerdown', onClick);

    return btn;
  }

  private async handleLogin(): Promise<void> {
    // MVP 阶段：简化登录，直接调用后端测试接口
    // TODO: 后续替换为真实的登录表单
    try {
      const network = NetworkManager.getInstance();
      const res = await network.post<{ accessToken: string; refreshToken: string }>('/api/auth/login', {
        username: 'test',
        password: 'test',
      });

      localStorage.setItem('access_token', res.accessToken);
      localStorage.setItem('refresh_token', res.refreshToken);

      // 拉取存档
      await SaveManager.loadSave();

      // 进入藏身处
      GameManager.getInstance().switchScene(SceneKey.HIDEOUT);
    } catch (error) {
      console.error('[MenuScene] Login failed:', error);
      this.showMessage('Login failed. Please try again.');
    }
  }

  private async handleGuestLogin(): Promise<void> {
    // 游客模式：使用测试账号直接登录（MVP 调试用途）
    console.log('[MenuScene] Guest mode login');
    await this.handleLogin();
  }

  private openSettings(): void {
    // TODO: 打开设置面板
    console.log('[MenuScene] Open settings');
  }

  private showMessage(text: string): void {
    const { width, height } = this.scale;
    const msg = this.add.text(width / 2, height - 100, text, {
      fontSize: '16px',
      fontFamily: 'monospace',
      color: '#d94a4a',
    }).setOrigin(0.5);

    this.time.delayedCall(3000, () => msg.destroy());
  }
}
