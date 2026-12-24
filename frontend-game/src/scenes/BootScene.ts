import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {AssetManager} from '../core/AssetManager';
import {AuthAPI} from '../api/auth.api';
import {authStore} from '../stores/auth.store';
import {SaveManager} from '../core/SaveManager';
import {getVersionString} from '../config/version';
import {loadGameClientConfig} from '../config/game-config';

/**
 * BootScene — 游戏启动场景
 *
 * 职责：
 * 1. 显示启动画面
 * 2. 版本检查、热更新检测
 * 3. 加载配置表
 * 4. 验证登录态（检查 token 有效性）
 * 5. 拉取存档（已登录）或跳转登录
 * 6. 完成后进入对应场景
 */

export class BootScene extends Phaser.Scene {
  constructor() {
    super({ key: SceneKey.BOOT });
  }

  async create(): Promise<void> {
    console.log(`[BootScene] Berry Hunt ${getVersionString()} starting...`);

    const { width, height } = this.scale;
    this.add.text(width / 2, height / 2 - 50, 'BERRY HUNT', {
      fontSize: '48px',
      fontFamily: 'monospace',
      color: '#4a90d9',
    }).setOrigin(0.5);

    const statusText = this.add.text(width / 2, height / 2 + 20, 'Initializing...', {
      fontSize: '16px',
      fontFamily: 'monospace',
      color: '#888888',
    }).setOrigin(0.5);

    try {
      // 1. 热更新检查
      statusText.setText('Checking for updates...');
      const updateResult = await AssetManager.checkForUpdate();
      if (updateResult.hasUpdate && updateResult.patch) {
        statusText.setText('Downloading update...');
        await AssetManager.downloadPatch(updateResult.patch);
      }

      // 2. 加载配置表
      statusText.setText('Loading configuration...');
      const configs = await AssetManager.loadConfigTables();
      console.log('[BootScene] Config tables loaded:', Object.keys(configs));

      // 3. 验证登录态
      statusText.setText('Authenticating...');
      const token = localStorage.getItem('access_token');
      let isLoggedIn = false;

      if (token) {
        try {
          const userInfo = await AuthAPI.info();
          authStore.getState().login(token, userInfo);
          isLoggedIn = true;
        } catch {
          // token 无效，NetworkManager 已自动清理本地 token
          console.warn('[BootScene] Token invalid, redirect to login');
        }
      }

      // 4. 拉取存档并进入对应场景
      if (isLoggedIn) {
        try {
          statusText.setText('Loading server config...');
          await loadGameClientConfig();
        } catch (e) {
          console.error('[BootScene] Failed to load server game config', e);
        }
        statusText.setText('Loading save data...');
        await SaveManager.loadSave();
        statusText.setText('Entering hideout...');
        GameManager.getInstance().switchScene(SceneKey.HIDEOUT);
      } else {
        statusText.setText('Please login...');
        GameManager.getInstance().switchScene(SceneKey.MENU);
      }
    } catch (error) {
      console.error('[BootScene] Initialization failed:', error);
      statusText.setText('Initialization failed. Please refresh.');
      statusText.setColor('#d94a4a');
    }
  }
}
