import Phaser from 'phaser';

/**
 * Phaser.Game 全局配置
 *
 * 设计要点：
 * - 分辨率 1280x720（16:9），scale 模式为 FIT，适配不同屏幕
 * - Arcade Physics 用于横版移动/跳跃/碰撞
 * - 禁用默认右键菜单（游戏内需要右键瞄准）
 */

export const gameConfig: Phaser.Types.Core.GameConfig = {
  type: Phaser.AUTO,
  width: 1280,
  height: 720,
  parent: 'game-container',
  backgroundColor: '#1a1a1a',
  pixelArt: true, // 像素风渲染，禁用平滑插值
  scale: {
    mode: Phaser.Scale.FIT,
    autoCenter: Phaser.Scale.CENTER_BOTH,
  },
  physics: {
    default: 'arcade',
    arcade: {
      gravity: { x: 0, y: 800 },
      debug: import.meta.env.DEV, // 开发模式显示碰撞框
      tileBias: 32,
    },
  },
  input: {
    keyboard: true,
    mouse: true,
    touch: false, // MVP 阶段先不做触屏，后续扩展
  },
  render: {
    antialias: false,
    pixelArt: true,
    roundPixels: true,
  },
  scene: [], // Scene 由 GameManager 注册
  banner: false,
  title: 'Berry Hunt',
  version: '0.0.1',
};
