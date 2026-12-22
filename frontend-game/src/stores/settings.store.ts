import {createStore} from 'zustand/vanilla';
import type {KeyMap} from '../core/InputManager';

interface SettingsState {
  // 音频
  masterVolume: number;
  bgmVolume: number;
  sfxVolume: number;

  // 画质
  pixelScale: number; // 像素缩放倍数
  showFPS: boolean;
  showDamageNumbers: boolean;

  // 键位
  keyBindings: KeyMap | null;

  // Actions
  setMasterVolume: (v: number) => void;
  setBgmVolume: (v: number) => void;
  setSfxVolume: (v: number) => void;
  setPixelScale: (v: number) => void;
  setShowFPS: (v: boolean) => void;
  setShowDamageNumbers: (v: boolean) => void;
  setKeyBindings: (map: KeyMap) => void;
}

export const settingsStore = createStore<SettingsState>((set) => ({
  masterVolume: 1.0,
  bgmVolume: 0.7,
  sfxVolume: 0.8,
  pixelScale: 1,
  showFPS: false,
  showDamageNumbers: true,
  keyBindings: null,

  setMasterVolume: (masterVolume) => set({ masterVolume }),
  setBgmVolume: (bgmVolume) => set({ bgmVolume }),
  setSfxVolume: (sfxVolume) => set({ sfxVolume }),
  setPixelScale: (pixelScale) => set({ pixelScale }),
  setShowFPS: (showFPS) => set({ showFPS }),
  setShowDamageNumbers: (showDamageNumbers) => set({ showDamageNumbers }),
  setKeyBindings: (keyBindings) => set({ keyBindings }),
}));
