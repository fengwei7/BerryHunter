import {NetworkManager} from '../core/NetworkManager';

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  userId: string;
  username: string;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface RefreshResponse {
  accessToken: string;
  refreshToken: string;
}

const network = NetworkManager.getInstance();

export const AuthAPI = {
  login: (data: LoginRequest) => network.post<LoginResponse>('/api/auth/login', data),

  refresh: (data: RefreshRequest) => network.post<RefreshResponse>('/api/auth/refresh', data),

  logout: () => network.post<void>('/api/auth/logout'),
};
