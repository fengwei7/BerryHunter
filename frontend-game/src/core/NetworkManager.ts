import axios, {AxiosError, AxiosInstance, AxiosRequestConfig} from 'axios';

/**
 * 网络抽象层（全局单例）
 *
 * 职责：
 * 1. 封装所有 HTTP 请求（自动附加 JWT、错误码处理、重试）
 * 2. 预留 WebSocket 接口（MVP 阶段内部 mock，联机阶段直接连接）
 * 3. 提供网络状态监控
 *
 * 业务代码禁止直接调用 axios，全部通过此管理器。
 */

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

export class NetworkManager {
  private static instance: NetworkManager;
  private http: AxiosInstance;
  private ws: WebSocket | null = null;
  private wsListeners: Map<string, ((data: unknown) => void)[]> = new Map();
  private _isOnline = true;
  private _latency = 0;

  private constructor() {
    this.http = axios.create({
      baseURL: API_BASE_URL,
      timeout: 10000,
      headers: {
        'Content-Type': 'application/json',
      },
    });

    this.setupInterceptors();
  }

  static getInstance(): NetworkManager {
    if (!NetworkManager.instance) {
      NetworkManager.instance = new NetworkManager();
    }
    return NetworkManager.instance;
  }

  // ========== HTTP 拦截器 ==========

  private setupInterceptors(): void {
    // 请求拦截器：附加 JWT
    this.http.interceptors.request.use(
      (config) => {
        const token = localStorage.getItem('access_token');
        if (token) {
          config.headers.Authorization = `Bearer ${token}`;
        }
        return config;
      },
      (error) => Promise.reject(error)
    );

    // 响应拦截器：统一错误处理
    this.http.interceptors.response.use(
      (response) => {
        this._isOnline = true;
        // 计算延迟（仅参考）
        const start = (response.config as any).__startTime || 0;
        if (start) {
          this._latency = Date.now() - start;
        }
        return response;
      },
      async (error: AxiosError) => {
        if (!error.response) {
          this._isOnline = false;
          console.warn('[NetworkManager] Network error, offline mode');
        }

        // 401 自动刷新 token
        if (error.response?.status === 401) {
          const refreshed = await this.refreshToken();
          if (refreshed && error.config) {
            return this.http.request(error.config);
          }
        }

        return Promise.reject(error);
      }
    );
  }

  private async refreshToken(): Promise<boolean> {
    try {
      const refreshToken = localStorage.getItem('refresh_token');
      if (!refreshToken) return false;

      const res = await axios.post(`${API_BASE_URL}/api/auth/refresh`, {
        refreshToken,
      });

      if (res.data?.data?.accessToken) {
        localStorage.setItem('access_token', res.data.data.accessToken);
        localStorage.setItem('refresh_token', res.data.data.refreshToken);
        return true;
      }
      return false;
    } catch {
      return false;
    }
  }

  // ========== HTTP 公共方法 ==========

  async request<T>(config: AxiosRequestConfig): Promise<T> {
    (config as any).__startTime = Date.now();
    const res = await this.http.request(config);
    return res.data;
  }

  async get<T>(url: string, params?: object): Promise<T> {
    return this.request<T>({ method: 'GET', url, params });
  }

  async post<T>(url: string, data?: object): Promise<T> {
    return this.request<T>({ method: 'POST', url, data });
  }

  async put<T>(url: string, data?: object): Promise<T> {
    return this.request<T>({ method: 'PUT', url, data });
  }

  async delete<T>(url: string): Promise<T> {
    return this.request<T>({ method: 'DELETE', url });
  }

  // ========== WebSocket 预留接口 ==========

  wsConnect(url: string): void {
    // MVP 阶段：仅打印日志，不建立真实连接
    console.warn(`[NetworkManager] WS connect reserved: ${url}`);
    // TODO: 联机阶段启用
    // this.ws = new WebSocket(url);
    // this.ws.onmessage = (e) => this.handleWsMessage(e);
  }

  wsSend(event: string, data: unknown): void {
    // MVP 阶段：仅打印日志
    console.warn(`[NetworkManager] WS send reserved: ${event}`, data);
    // TODO: 联机阶段启用
    // if (this.ws && this.ws.readyState === WebSocket.OPEN) {
    //   this.ws.send(JSON.stringify({ event, data }));
    // }
  }

  wsOn(event: string, callback: (data: unknown) => void): void {
    if (!this.wsListeners.has(event)) {
      this.wsListeners.set(event, []);
    }
    this.wsListeners.get(event)!.push(callback);
  }

  wsOff(event: string, callback: (data: unknown) => void): void {
    const callbacks = this.wsListeners.get(event);
    if (!callbacks) return;
    const idx = callbacks.indexOf(callback);
    if (idx !== -1) callbacks.splice(idx, 1);
  }

  wsDisconnect(): void {
    if (this.ws) {
      this.ws.close();
      this.ws = null;
    }
  }

  private handleWsMessage(event: MessageEvent): void {
    try {
      const msg = JSON.parse(event.data);
      const callbacks = this.wsListeners.get(msg.event);
      if (callbacks) {
        callbacks.forEach((cb) => cb(msg.data));
      }
    } catch (e) {
      console.error('[NetworkManager] WS message parse error', e);
    }
  }

  // ========== 网络状态 ==========

  get isOnline(): boolean {
    return this._isOnline;
  }

  get latency(): number {
    return this._latency;
  }
}
