import 'phaser';
import {GameManager} from './core/GameManager';
import {gameConfig} from './config/game.config';

/**
 * Berry Hunt 游戏入口
 *
 * 职责：
 * 1. 初始化 GameManager 单例
 * 2. 创建 Phaser.Game 实例
 * 3. 处理全局错误和生命周期
 */

// 全局错误捕获，防止未处理异常导致白屏
window.addEventListener('error', (e) => {
  console.error('[Global Error]', e.error);
});

window.addEventListener('unhandledrejection', (e) => {
  console.error('[Unhandled Rejection]', e.reason);
});

// 初始化游戏
const gameManager = GameManager.getInstance();
gameManager.init(gameConfig);

// HMR 支持（Vite 开发时热重载）
if (import.meta.hot) {
  import.meta.hot.accept(() => {
    console.log('[HMR] Module updated');
  });
}
