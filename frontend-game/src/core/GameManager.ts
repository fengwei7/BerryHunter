import Phaser from 'phaser';
import {BootScene} from '../scenes/BootScene';
import {PreloadScene} from '../scenes/PreloadScene';
import {MenuScene} from '../scenes/MenuScene';
import {HideoutScene} from '../scenes/HideoutScene';
import {GameScene} from '../scenes/GameScene';
import {EventBus} from './EventBus';

/**
 * 游戏生命周期管理器（全局单例）
 *
 * 职责：
 * 1. 创建并持有 Phaser.Game 实例
 * 2. 管理 Scene 切换（带过渡和清理）
 * 3. 提供全局暂停/恢复能力
 * 4. 作为全局事件总线的代理入口
 */

export enum SceneKey {
  BOOT = 'BootScene',
  PRELOAD = 'PreloadScene',
  MENU = 'MenuScene',
  HIDEOUT = 'HideoutScene',
  GAME = 'GameScene',
}

export enum GameEvent {
  SCENE_CHANGE = 'scene_change',
  GAME_PAUSE = 'game_pause',
  GAME_RESUME = 'game_resume',
}

export class GameManager {
  private static instance: GameManager;
  private game: Phaser.Game | null = null;
  private currentSceneKey: SceneKey | null = null;

  private constructor() {}

  static getInstance(): GameManager {
    if (!GameManager.instance) {
      GameManager.instance = new GameManager();
    }
    return GameManager.instance;
  }

  /**
   * 初始化 Phaser.Game
   * @param config Phaser.GameConfig
   */
  init(config: Phaser.Types.Core.GameConfig): void {
    // 注册所有 Scene
    const scenes = [BootScene, PreloadScene, MenuScene, HideoutScene, GameScene];

    this.game = new Phaser.Game({
      ...config,
      scene: scenes,
    });

    console.log('[GameManager] Phaser.Game initialized');
  }

  /**
   * 获取 Phaser.Game 实例
   */
  getGame(): Phaser.Game | null {
    return this.game;
  }

  /**
   * 获取当前活跃的 Scene
   */
  getCurrentScene(): Phaser.Scene | null {
    if (!this.game || !this.currentSceneKey) return null;
    return this.game.scene.getScene(this.currentSceneKey) as Phaser.Scene;
  }

  /**
   * 切换 Scene
   * @param key 目标 SceneKey
   * @param data 传递给目标 Scene 的数据
   */
  async switchScene(key: SceneKey, data?: unknown): Promise<void> {
    if (!this.game) {
      console.error('[GameManager] Game not initialized');
      return;
    }

    const currentScene = this.getCurrentScene();
    if (currentScene && 'onLeave' in currentScene && typeof (currentScene as any).onLeave === 'function') {
      await (currentScene as any).onLeave();
    }

    this.currentSceneKey = key;
    // 在当前活跃 scene 上调用 start() 才能正确关闭旧场景；game.scene.start() 不会自动关闭
    if (currentScene) {
      currentScene.scene.start(key, data as object | undefined);
    } else {
      this.game.scene.start(key, data as object | undefined);
    }
    EventBus.emit(GameEvent.SCENE_CHANGE, { from: currentScene?.scene.key, to: key, data });
  }

  /**
   * 暂停游戏循环（切后台、打开大面板时调用）
   * @param pauseAudio 是否同时暂停音频
   */
  pause(pauseAudio = true): void {
    if (!this.game) return;
    this.game.loop.sleep();
    if (pauseAudio) {
      this.game.sound.pauseAll();
    }
    EventBus.emit(GameEvent.GAME_PAUSE);
    console.log('[GameManager] Game paused');
  }

  /**
   * 恢复游戏循环
   */
  resume(): void {
    if (!this.game) return;
    this.game.loop.wake();
    this.game.sound.resumeAll();
    EventBus.emit(GameEvent.GAME_RESUME);
    console.log('[GameManager] Game resumed');
  }

  /**
   * 销毁游戏实例（页面卸载时调用）
   */
  destroy(): void {
    if (this.game) {
      this.game.destroy(true);
      this.game = null;
      this.currentSceneKey = null;
    }
  }
}
