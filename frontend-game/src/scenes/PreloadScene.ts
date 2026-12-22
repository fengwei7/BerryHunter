import Phaser from 'phaser';
import {SceneKey} from '../core/GameManager';
import {AssetManager, AssetManifest} from '../core/AssetManager';

/**
 * PreloadScene — 资源预加载场景
 *
 * 职责：
 * 1. 根据目标场景的需求加载资源
 * 2. 显示加载进度条
 * 3. 加载完成后切换到目标场景
 */

export class PreloadScene extends Phaser.Scene {
  private targetScene!: SceneKey;
  private manifest!: AssetManifest;
  private progressBar!: Phaser.GameObjects.Graphics;
  private progressBox!: Phaser.GameObjects.Graphics;

  constructor() {
    super({ key: SceneKey.PRELOAD });
  }

  init(data: { targetScene: SceneKey; manifest: AssetManifest }): void {
    this.targetScene = data.targetScene;
    this.manifest = data.manifest;
  }

  preload(): void {
    const { width, height } = this.scale;

    // 进度条背景
    this.progressBox = this.add.graphics();
    this.progressBox.fillStyle(0x2a2a2a, 0.8);
    this.progressBox.fillRect(width / 2 - 160, height / 2 - 10, 320, 20);

    // 进度条
    this.progressBar = this.add.graphics();

    // 进度文字
    const loadingText = this.add.text(width / 2, height / 2 - 40, 'Loading...', {
      fontSize: '20px',
      fontFamily: 'monospace',
      color: '#eeeeee',
    }).setOrigin(0.5);

    const percentText = this.add.text(width / 2, height / 2 + 20, '0%', {
      fontSize: '16px',
      fontFamily: 'monospace',
      color: '#888888',
    }).setOrigin(0.5);

    // 监听加载进度
    this.load.on('progress', (value: number) => {
      this.progressBar.clear();
      this.progressBar.fillStyle(0x4a90d9, 1);
      this.progressBar.fillRect(width / 2 - 155, height / 2 - 5, 310 * value, 10);
      percentText.setText(`${Math.round(value * 100)}%`);
    });

    this.load.on('fileprogress', (file: Phaser.Loader.File) => {
      loadingText.setText(`Loading: ${file.key}`);
    });

    this.load.on('complete', () => {
      this.progressBar.destroy();
      this.progressBox.destroy();
      loadingText.destroy();
      percentText.destroy();
    });

    // 加载 manifest 中定义的资源
    AssetManager.loadSceneAssets(this, this.manifest);
  }

  create(): void {
    // 资源加载完成，进入目标场景
    this.scene.start(this.targetScene);
  }
}
