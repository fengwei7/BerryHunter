/**
 * 全局事件总线
 *
 * 职责：解耦 Scene、System、Manager 之间的通信。
 * 不直接引用对方实例，通过事件名传递消息。
 *
 * 使用示例：
 *   EventBus.emit('projectile_fired', { origin: player, weapon: ak47 });
 *   EventBus.on('projectile_fired', (data) => { ... });
 */

export type EventCallback = (data?: unknown) => void;

class EventBusClass {
  private listeners: Map<string, EventCallback[]> = new Map();

  on(event: string, callback: EventCallback): void {
    if (!this.listeners.has(event)) {
      this.listeners.set(event, []);
    }
    this.listeners.get(event)!.push(callback);
  }

  off(event: string, callback: EventCallback): void {
    const callbacks = this.listeners.get(event);
    if (!callbacks) return;
    const idx = callbacks.indexOf(callback);
    if (idx !== -1) {
      callbacks.splice(idx, 1);
    }
  }

  emit(event: string, data?: unknown): void {
    const callbacks = this.listeners.get(event);
    if (!callbacks) return;
    // 复制数组防止回调中 off 导致遍历异常
    [...callbacks].forEach((cb) => cb(data));
  }

  once(event: string, callback: EventCallback): void {
    const wrapper: EventCallback = (data) => {
      this.off(event, wrapper);
      callback(data);
    };
    this.on(event, wrapper);
  }

  clear(event?: string): void {
    if (event) {
      this.listeners.delete(event);
    } else {
      this.listeners.clear();
    }
  }
}

export const EventBus = new EventBusClass();
