import axios, {AxiosError, AxiosInstance, AxiosRequestConfig} from 'axios';
import {GameMessageType, type GameFrame} from '../net/protocol';

/**
 * 网络抽象层（全局单例）
 *
 * 职责：
 * 1. 封装所有 HTTP 请求（自动附加 Sa-Token、Result.data 提取、统一错误处理）
 * 2. 封装游戏 WebSocket 连接（鉴权、心跳、断线重连、帧分发、发送队列）
 * 3. 提供网络状态监控
 *
 * 业务代码禁止直接调用 axios / WebSocket，全部通过此管理器。
 */

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';
const WS_BASE_URL =
  import.meta.env.VITE_WS_BASE_URL ||
  API_BASE_URL.replace(/^http/i, 'ws') + '/ws/game';

const WS_HEARTBEAT_INTERVAL_MS = 3_000;
const WS_MAX_RECONNECT_DELAY_MS = 10_000;
const WS_MAX_QUEUED_FRAMES = 64;

export type WsListener<T = unknown> = (data: T) => void;

export class NetworkManager {
  private static instance: NetworkManager;
  private http: AxiosInstance;

  private ws: WebSocket | null = null;
  private wsListeners: Map<string, WsListener[]> = new Map();
  private wsOpenListeners: Array<(reconnected: boolean) => void> = [];
  private wsStatusListeners: Array<(connected: boolean) => void> = [];
  private wsQueue: string[] = [];
  private wsHeartbeatTimer: ReturnType<typeof setInterval> | null = null;
  private wsReconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private wsReconnectAttempts = 0;
  private wsManualClose = false;
  private wsConnected = false;
  private serverTimeOffset = 0;
  private pendingPingSentAt = 0;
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

  // ========== WebSocket 游戏连接 ==========

  /**
   * 连接游戏 WebSocket。默认使用 VITE_WS_BASE_URL 或 http 基址推导的 /ws/game，
   * 自动从 localStorage 读取 Sa-Token 作为查询参数。
   */
  wsConnect(url?: string, reconnecting = false): void {
    const token = localStorage.getItem('access_token');
    if (!token) {
      console.warn('[NetworkManager] WS connect skipped: missing access_token');
      return;
    }
    this.wsManualClose = false;
    this.clearReconnectTimer();
    this.closeExistingSocket();

    const base = url || WS_BASE_URL;
    const sep = base.includes('?') ? '&' : '?';
    const wsUrl = `${base}${sep}token=${encodeURIComponent(token)}`;
    try {
      const socket = new WebSocket(wsUrl);
      this.ws = socket;

      socket.onopen = () => {
        if (this.ws !== socket) return;
        this.wsConnected = true;
        this.wsReconnectAttempts = 0;
        this.pendingPingSentAt = 0;
        this.startHeartbeat();
        this.flushQueue();
        for (const listener of [...this.wsOpenListeners]) {
          try { listener(reconnecting); } catch (e) { console.warn('[NetworkManager] ws open listener error', e); }
        }
        for (const listener of [...this.wsStatusListeners]) {
          try { listener(true); } catch (e) { console.warn('[NetworkManager] ws status listener error', e); }
        }
      };

      socket.onmessage = (event) => {
        if (this.ws !== socket) return;
        this.handleWsMessage(event.data);
      };

      socket.onerror = () => {
        if (this.ws !== socket) return;
        console.warn('[NetworkManager] WS error');
      };

      socket.onclose = () => {
        if (this.ws !== socket) return;
        this.wsConnected = false;
        this.pendingPingSentAt = 0;
        this.stopHeartbeat();
        this.ws = null;
        for (const listener of [...this.wsStatusListeners]) {
          try { listener(false); } catch (e) { console.warn('[NetworkManager] ws status listener error', e); }
        }
        if (!this.wsManualClose) {
          this.scheduleReconnect(url);
        }
      };
    } catch (error) {
      console.warn('[NetworkManager] WS connect failed', error);
      this.scheduleReconnect(url);
      for (const listener of [...this.wsStatusListeners]) {
        try { listener(false); } catch (e) { console.warn('[NetworkManager] ws status listener error', e); }
      }
    }
  }

  wsSend(event: GameMessageType | string, data: unknown): boolean {
    const payload = JSON.stringify({ type: event, data });
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(payload);
      return true;
    }
    if (this.wsQueue.length >= WS_MAX_QUEUED_FRAMES) {
      this.wsQueue.shift();
    }
    this.wsQueue.push(payload);
    return false;
  }

  wsOn<T = unknown>(event: GameMessageType | string, callback: WsListener<T>): void {
    const list = this.wsListeners.get(event) || [];
    list.push(callback as WsListener);
    this.wsListeners.set(event, list);
  }

  wsOff<T = unknown>(event: GameMessageType | string, callback: WsListener<T>): void {
    const callbacks = this.wsListeners.get(event);
    if (!callbacks) return;
    const idx = callbacks.indexOf(callback as WsListener);
    if (idx !== -1) callbacks.splice(idx, 1);
  }

  wsOnOpen(listener: (reconnected: boolean) => void): void {
    this.wsOpenListeners.push(listener);
  }

  wsOnStatus(listener: (connected: boolean) => void): void {
    this.wsStatusListeners.push(listener);
  }

  wsOffStatus(listener: (connected: boolean) => void): void {
    const idx = this.wsStatusListeners.indexOf(listener);
    if (idx !== -1) this.wsStatusListeners.splice(idx, 1);
  }

  wsDisconnect(): void {
    this.wsManualClose = true;
    this.clearReconnectTimer();
    this.pendingPingSentAt = 0;
    this.stopHeartbeat();
    this.wsQueue = [];
    this.closeExistingSocket();
    this.wsConnected = false;
  }

  get wsIsConnected(): boolean {
    return this.wsConnected;
  }

  /** 服务端时间 - 本地时间，用于客户端时钟偏移估算 */
  get serverTimeDelta(): number {
    return this.serverTimeOffset;
  }

  private handleWsMessage(raw: string): void {
    let frame: GameFrame;
    try {
      frame = JSON.parse(raw) as GameFrame;
    } catch {
      console.warn('[NetworkManager] Invalid WS frame');
      return;
    }
    if (!frame || typeof frame.type !== 'string') return;

    if (frame.type === GameMessageType.Pong) {
      const data = frame.data as { serverTime?: number } | undefined;
      const now = Date.now();
      const sentAt = this.pendingPingSentAt;
      if (sentAt > 0) {
        // RTT 往返延迟；服务端时间按发送与收到时刻的中点估算时钟偏移
        this._latency = Math.max(0, now - sentAt);
        if (data?.serverTime) {
          this.serverTimeOffset = data.serverTime - Math.round((sentAt + now) / 2);
        }
        this.pendingPingSentAt = 0;
      }
      return;
    }

    const callbacks = this.wsListeners.get(frame.type);
    if (callbacks) {
      for (const cb of [...callbacks]) {
        try {
          cb(frame.data);
        } catch (error) {
          console.error(`[NetworkManager] WS listener error for ${frame.type}`, error);
        }
      }
    }
    const wildcard = this.wsListeners.get('*');
    if (wildcard) {
      for (const cb of [...wildcard]) {
        try {
          cb(frame);
        } catch (error) {
          console.error('[NetworkManager] WS wildcard listener error', error);
        }
      }
    }
  }

  private flushQueue(): void {
    if (!this.ws || this.ws.readyState !== WebSocket.OPEN) return;
    while (this.wsQueue.length > 0) {
      const payload = this.wsQueue.shift();
      if (payload) this.ws.send(payload);
    }
  }

  private startHeartbeat(): void {
    this.stopHeartbeat();
    this.sendPing();
    this.wsHeartbeatTimer = setInterval(() => this.sendPing(), WS_HEARTBEAT_INTERVAL_MS);
  }

  private sendPing(): void {
    if (!this.ws || this.ws.readyState !== WebSocket.OPEN) return;
    this.pendingPingSentAt = Date.now();
    this.wsSend(GameMessageType.Ping, {});
  }

  private stopHeartbeat(): void {
    if (this.wsHeartbeatTimer) {
      clearInterval(this.wsHeartbeatTimer);
      this.wsHeartbeatTimer = null;
    }
  }

  private scheduleReconnect(url?: string): void {
    if (this.wsManualClose || this.wsReconnectTimer) return;
    const delay = Math.min(1000 * Math.pow(2, this.wsReconnectAttempts), WS_MAX_RECONNECT_DELAY_MS);
    this.wsReconnectAttempts += 1;
    this.wsReconnectTimer = setTimeout(() => {
      this.wsReconnectTimer = null;
      this.wsConnect(url);
    }, delay);
  }

  private clearReconnectTimer(): void {
    if (this.wsReconnectTimer) {
      clearTimeout(this.wsReconnectTimer);
      this.wsReconnectTimer = null;
    }
  }

  private closeExistingSocket(): void {
    if (!this.ws) return;
    const old = this.ws;
    this.ws = null;
    old.onopen = null;
    old.onmessage = null;
    old.onerror = null;
    old.onclose = null;
    try {
      old.close();
    } catch {
      // ignore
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
