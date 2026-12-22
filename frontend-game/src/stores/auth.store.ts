import {createStore} from 'zustand/vanilla';
import type {UserInfo} from '../api/auth.api';

interface AuthState {
  token: string | null;
  userCode: string | null;
  username: string | null;
  nickname: string | null;
  isLoggedIn: boolean;

  login: (token: string, userInfo: UserInfo) => void;
  logout: () => void;
  setToken: (token: string) => void;
}

export const authStore = createStore<AuthState>((set) => ({
  token: localStorage.getItem('access_token'),
  userCode: null,
  username: null,
  nickname: null,
  isLoggedIn: !!localStorage.getItem('access_token'),

  login: (token, userInfo) => {
    localStorage.setItem('access_token', token);
    set({
      token,
      userCode: userInfo.code,
      username: userInfo.username,
      nickname: userInfo.nickname,
      isLoggedIn: true,
    });
  },

  logout: () => {
    localStorage.removeItem('access_token');
    set({
      token: null,
      userCode: null,
      username: null,
      nickname: null,
      isLoggedIn: false,
    });
  },

  setToken: (token) => {
    localStorage.setItem('access_token', token);
    set({ token });
  },
}));
