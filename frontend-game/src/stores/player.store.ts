import {create} from 'zustand';
import type {PlayerSkills, PlayerStats} from '../data/types/save.types';

interface PlayerState {
  skills: PlayerSkills;
  stats: PlayerStats;

  addSkillExp: (skill: keyof PlayerSkills, exp: number) => void;
  updateStats: (partial: Partial<PlayerStats>) => void;
  resetStats: () => void;
}

const DEFAULT_SKILLS: PlayerSkills = {
  endurance: 0,
  strength: 0,
  assaultRifle: 0,
  sniper: 0,
  pistol: 0,
  scavenging: 0,
  medical: 0,
};

const DEFAULT_STATS: PlayerStats = {
  totalRaids: 0,
  successfulExtracts: 0,
  deaths: 0,
  totalKillsAi: 0,
  totalKillsPlayer: 0,
  totalLootValue: 0,
};

export const usePlayerStore = create<PlayerState>((set) => ({
  skills: { ...DEFAULT_SKILLS },
  stats: { ...DEFAULT_STATS },

  addSkillExp: (skill, exp) => {
    set((state) => ({
      skills: {
        ...state.skills,
        [skill]: state.skills[skill] + exp,
      },
    }));
  },

  updateStats: (partial) => {
    set((state) => ({
      stats: { ...state.stats, ...partial },
    }));
  },

  resetStats: () => {
    set({ skills: { ...DEFAULT_SKILLS }, stats: { ...DEFAULT_STATS } });
  },
}));
