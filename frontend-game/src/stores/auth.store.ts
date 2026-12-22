import {create} from 'zustand';

interface AuthState {
  token: string | null;
  refreshToken: string | null;
  userId: string | null;
  username: string | null;
  isLoggedIn: boolean;

  login: (token: string, refreshToken: string, userId: string, username: string) => void;
  logout: () => void;
  setToken: (token: string) => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  token: localStorage.getItem('access_token'),
  refreshToken: localStorage.getItem('refresh_token'),
  userId: null,
  username: null,
  isLoggedIn: !!localStorage.getItem('access_token'),

  login: (token, refreshToken, userId, username) => {
    localStorage.setItem('access_token', token);
    localStorage.setItem('refresh_token', refreshToken);
    set({ token, refreshToken, userId, username, isLoggedIn: true });
  },

  logout: () => {
    localStorage.removeItem('access_token');
    localStorage.removeItem('refresh_token');
    set({ token: null, refreshToken: null, userId: null, username: null, isLoggedIn: false });
  },

  setToken: (token) => {
    localStorage.setItem('access_token', token);
    set({ token });
  },
}));
