import {createStore} from 'zustand/vanilla';
import type {PlayerSkills, PlayerStats} from '../data/types/save.types';

interface PlayerState {
  healthMax: number;
  staminaMax: number;
  carryWeightMax: number;
  skills: PlayerSkills;
  stats: PlayerStats;

  initFromSave: (data: { healthMax: number; staminaMax: number; carryWeightMax: number; skills: PlayerSkills; stats: PlayerStats }) => void;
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

export const playerStore = createStore<PlayerState>((set) => ({
  healthMax: 100,
  staminaMax: 100,
  carryWeightMax: 30,
  skills: { ...DEFAULT_SKILLS },
  stats: { ...DEFAULT_STATS },

  initFromSave: (data) => {
    set({
      healthMax: data.healthMax,
      staminaMax: data.staminaMax,
      carryWeightMax: data.carryWeightMax,
      skills: data.skills,
      stats: data.stats,
    });
  },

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
    set({ healthMax: 100, staminaMax: 100, carryWeightMax: 30, skills: { ...DEFAULT_SKILLS }, stats: { ...DEFAULT_STATS } });
  },
}));
