import axios, {AxiosError, AxiosInstance, AxiosRequestConfig} from 'axios';

/**
 * 网络抽象层（全局单例）
 *
 * 职责：
 * 1. 封装所有 HTTP 请求（自动附加 Sa-Token、Result.data 提取、统一错误处理）
 * 2. 预留 WebSocket 接口（联机阶段启用）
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
    // 请求拦截器：附加 Sa-Token
    this.http.interceptors.request.use(
      (config) => {
        const token = localStorage.getItem('access_token');
        if (token) {
          config.headers.Token = token;
        }
        return config;
      },
      (error) => Promise.reject(error)
    );

    // 响应拦截器：提取 Result.data + 统一错误处理
    this.http.interceptors.response.use(
      (response) => {
        this._isOnline = true;
        const start = (response.config as any).__startTime || 0;
        if (start) {
          this._latency = Date.now() - start;
        }

        const body = response.data;
        // 后端 Result<T> 包装：提取 data 字段
        if (body && typeof body === 'object' && 'code' in body) {
          if (body.code === 200) {
            response.data = body.data;
            return response;
          }
          // 业务错误（HTTP 200 但 code != 200）
          const err = new Error(body.message || 'Request failed') as any;
          err.code = body.code;
          err.response = { data: body };
          return Promise.reject(err);
        }

        return response;
      },
      (error: AxiosError) => {
        if (!error.response) {
          this._isOnline = false;
          console.warn('[NetworkManager] Network error, offline mode');
        }

        // 401：token 无效或过期，清理本地状态
        if (error.response?.status === 401) {
          localStorage.removeItem('access_token');
          console.warn('[NetworkManager] Token invalid, cleared');
        }

        return Promise.reject(error);
      }
    );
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
    console.warn(`[NetworkManager] WS connect reserved: ${url}`);
  }

  wsSend(event: string, data: unknown): void {
    console.warn(`[NetworkManager] WS send reserved: ${event}`, data);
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

  // ========== 网络状态 ==========

  get isOnline(): boolean {
    return this._isOnline;
  }

  get latency(): number {
    return this._latency;
  }
}
