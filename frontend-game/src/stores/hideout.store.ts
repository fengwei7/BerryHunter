import {createStore} from 'zustand/vanilla';
import type {GridItem, LoadoutPreset} from '../data/types/save.types';
import {SaveManager} from '../core/SaveManager';

interface HideoutState {
  stash: GridItem[];
  rubles: number;
  hideoutLevel: number;
  facilityLevels: Record<string, number>;
  safeBoxSize: number;
  loadoutPresets: LoadoutPreset[];

  setStash: (stash: GridItem[]) => void;
  moveItem: (itemId: string, x: number, y: number, rotation: number) => void;
  addItem: (item: GridItem) => void;
  removeItem: (itemId: string) => void;
  setRubles: (rubles: number) => void;
  addRubles: (amount: number) => void;
  upgradeFacility: (name: string) => void;
  setHideoutLevel: (level: number) => void;
  setLoadoutPresets: (presets: LoadoutPreset[]) => void;
  initFromSave: (save: { stash: GridItem[]; rubles: number; hideoutLevel: number; facilityLevels: Record<string, number>; safeBoxSize: number; loadoutPresets: LoadoutPreset[] }) => void;
}

export const hideoutStore = createStore<HideoutState>((set, get) => ({
  stash: [],
  rubles: 0,
  hideoutLevel: 1,
  facilityLevels: {},
  safeBoxSize: 1,
  loadoutPresets: [],

  setStash: (stash) => {
    set({ stash });
    SaveManager.debounceSync({ stash });
  },

  moveItem: (itemId, x, y, rotation) => {
    const newStash = get().stash.map((item) =>
      item.id === itemId ? { ...item, x, y, rotation } : item
    );
    set({ stash: newStash });
    SaveManager.debounceSync({ stash: newStash });
  },

  addItem: (item) => {
    const newStash = [...get().stash, item];
    set({ stash: newStash });
    SaveManager.debounceSync({ stash: newStash });
  },

  removeItem: (itemId) => {
    const newStash = get().stash.filter((item) => item.id !== itemId);
    set({ stash: newStash });
    SaveManager.debounceSync({ stash: newStash });
  },

  setRubles: (rubles) => {
    set({ rubles });
    SaveManager.debounceSync({ rubles });
  },

  addRubles: (amount) => {
    const newRubles = get().rubles + amount;
    set({ rubles: newRubles });
    SaveManager.debounceSync({ rubles: newRubles });
  },

  upgradeFacility: (name) => {
    const newLevels = {
      ...get().facilityLevels,
      [name]: (get().facilityLevels[name] || 0) + 1,
    };
    set({ facilityLevels: newLevels });
    SaveManager.debounceSync({ facilityLevels: newLevels });
  },

  setHideoutLevel: (hideoutLevel) => {
    set({ hideoutLevel });
    SaveManager.debounceSync({ hideoutLevel });
  },

  setLoadoutPresets: (loadoutPresets) => {
    set({ loadoutPresets });
    SaveManager.updateLocalSave({ loadoutPresets });
    SaveManager.debounceSync({ loadoutPresets });
  },

  initFromSave: (save) => {
    set({
      stash: save.stash,
      rubles: save.rubles,
      hideoutLevel: save.hideoutLevel,
      facilityLevels: save.facilityLevels,
      safeBoxSize: save.safeBoxSize,
      loadoutPresets: save.loadoutPresets,
    });
  },
}));
