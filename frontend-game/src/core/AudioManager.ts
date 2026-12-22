import {EventBus} from './EventBus';

/**
 * 音频管理器（全局单例）
 *
 * 职责：
 * 1. 播放 BGM（淡入淡出切换）
 * 2. 播放 SFX（支持音量、声道平衡）
 * 3. 音量独立控制（主音量 / BGM / SFX）
 * 4. 静音管理（切后台自动静音）
 *
 * 基于 Phaser.Sound，确保与游戏循环同步。
 */

class AudioManagerClass {
  private static instance: AudioManagerClass;
  private scene: Phaser.Scene | null = null;
  private masterVolume = 1.0;
  private bgmVolume = 0.7;
  private sfxVolume = 0.8;
  private currentBGM: string | null = null;
  private isMuted = false;

  private constructor() {
    // 监听全局暂停/恢复事件
    EventBus.on('game_pause', () => this.mute());
    EventBus.on('game_resume', () => this.unmute());
  }

  static getInstance(): AudioManagerClass {
    if (!AudioManagerClass.instance) {
      AudioManagerClass.instance = new AudioManagerClass();
    }
    return AudioManagerClass.instance;
  }

  /**
   * 绑定当前活跃 Scene（Scene 切换时调用）
   */
  setScene(scene: Phaser.Scene): void {
    this.scene = scene;
  }

  // ========== BGM ==========

  playBGM(key: string, fadeDuration = 1000): void {
    if (!this.scene) return;

    // 停止当前 BGM
    if (this.currentBGM && this.currentBGM !== key) {
      const current = this.scene.sound.get(this.currentBGM) as Phaser.Sound.BaseSound;
      if (current) {
        this.scene.tweens.add({
          targets: current,
          volume: 0,
          duration: fadeDuration,
          onComplete: () => current.stop(),
        });
      }
    }

    // 播放新 BGM
    if (this.scene.sound.get(key)) {
      const bgm = this.scene.sound.get(key) as Phaser.Sound.BaseSound;
      (bgm as any).setVolume(0);
      bgm.play({ loop: true });
      this.scene.tweens.add({
        targets: bgm,
        volume: this.effectiveBGMVolume,
        duration: fadeDuration,
      });
    } else {
      this.scene.sound.play(key, { loop: true, volume: this.effectiveBGMVolume });
    }

    this.currentBGM = key;
  }

  stopBGM(fadeDuration = 500): void {
    if (!this.scene || !this.currentBGM) return;
    const bgm = this.scene.sound.get(this.currentBGM) as Phaser.Sound.BaseSound;
    if (bgm) {
      this.scene.tweens.add({
        targets: bgm,
        volume: 0,
        duration: fadeDuration,
        onComplete: () => bgm.stop(),
      });
    }
    this.currentBGM = null;
  }

  // ========== SFX ==========

  playSFX(key: string, volume = 1.0, pan = 0): void {
    if (!this.scene || this.isMuted) return;
    const effectiveVolume = volume * this.effectiveSFXVolume;
    if (effectiveVolume <= 0) return;

    this.scene.sound.play(key, {
      volume: effectiveVolume,
      // Phaser 3.60+ 支持 pan
      ...(pan !== 0 && { pan }),
    });
  }

  // ========== 音量控制 ==========

  setMasterVolume(v: number): void {
    this.masterVolume = Math.max(0, Math.min(1, v));
    this.applyVolumes();
  }

  setBGMVolume(v: number): void {
    this.bgmVolume = Math.max(0, Math.min(1, v));
    this.applyVolumes();
  }

  setSFXVolume(v: number): void {
    this.sfxVolume = Math.max(0, Math.min(1, v));
    this.applyVolumes();
  }

  private applyVolumes(): void {
    if (!this.scene) return;
    this.scene.sound.setVolume(this.effectiveMasterVolume);
  }

  private get effectiveMasterVolume(): number {
    return this.isMuted ? 0 : this.masterVolume;
  }

  private get effectiveBGMVolume(): number {
    return this.effectiveMasterVolume * this.bgmVolume;
  }

  private get effectiveSFXVolume(): number {
    return this.effectiveMasterVolume * this.sfxVolume;
  }

  // ========== 静音 ==========

  mute(): void {
    if (this.isMuted) return;
    this.isMuted = true;
    if (this.scene) {
      this.scene.sound.setVolume(0);
    }
  }

  unmute(): void {
    if (!this.isMuted) return;
    this.isMuted = false;
    this.applyVolumes();
  }

  toggleMute(): boolean {
    if (this.isMuted) {
      this.unmute();
    } else {
      this.mute();
    }
    return this.isMuted;
  }
}

export const AudioManager = AudioManagerClass.getInstance();
