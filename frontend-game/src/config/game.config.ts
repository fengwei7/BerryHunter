import Phaser from 'phaser';

/**
 * Phaser.Game 全局配置
 *
 * 设计要点：
 * - 逻辑分辨率 1280x720（16:9），scale 模式 FIT 适配不同屏幕
 * - resolution 跟随 devicePixelRatio，保证高分屏文字/UI 锐利
 * - autoRound 避免 CSS 尺寸出现小数导致的子像素模糊
 * - Arcade Physics 用于横版移动/跳跃/碰撞
 */

const DPR = window.devicePixelRatio || 1;

export const gameConfig: Phaser.Types.Core.GameConfig = {
  type: Phaser.AUTO,
  width: 1920,
  height: 1080,
  resolution: DPR,
  parent: 'game-container',
  backgroundColor: '#1a1a1a',
  scale: {
    mode: Phaser.Scale.FIT,
    autoCenter: Phaser.Scale.CENTER_BOTH,
    autoRound: true,
  },
  physics: {
    default: 'arcade',
    arcade: {
      gravity: { x: 0, y: 800 },
      debug: import.meta.env.DEV,
      tileBias: 32,
    },
  },
  input: {
    keyboard: true,
    mouse: true,
    touch: false,
  },
  scene: [],
  banner: false,
  title: 'Berry Hunt',
  version: '0.0.1',
  // Phaser 3.80 类型声明未包含 resolution，运行时有效
} as any;
