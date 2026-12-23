import {NetworkManager} from '../core/NetworkManager';

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  password: string;
  nickname?: string;
  email?: string;
  phone?: string;
}

export interface UserInfo {
  code: string;
  username: string;
  nickname: string;
  email: string;
  phone: string;
  avatar: string;
  gender: number;
  remark: string;
  status: number;
  roles: string[];
  permissions: string[];
  createTime: string;
  updateTime: string;
}

const network = NetworkManager.getInstance();

export const AuthAPI = {
  /** 登录，返回 Sa-Token */
  login: (data: LoginRequest) => network.post<string>('/api/auth/login', data),

  /** 注册账号（注册后需再调用 login） */
  register: (data: RegisterRequest) => network.post<UserInfo>('/api/auth/register', data),

  /** 登出 */
  logout: () => network.post<void>('/api/auth/logout'),

  /** 获取当前登录用户信息 */
  info: () => network.get<UserInfo>('/api/auth/info'),
};
