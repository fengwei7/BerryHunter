/**
 * 输入管理器（全局单例）
 *
 * 职责：
 * 1. 键位映射（语义化动作 → 物理按键）
 * 2. 按键状态查询（按下/刚按下/刚松开）
 * 3. 自定义键位持久化
 * 4. 输入冲突检测
 *
 * 后续扩展手柄/触屏时，只需新增适配器，无需修改业务代码。
 */

export enum InputAction {
  MOVE_LEFT = 'move_left',
  MOVE_RIGHT = 'move_right',
  MOVE_UP = 'move_up',
  MOVE_DOWN = 'move_down',
  JUMP = 'jump',
  SPRINT = 'sprint',
  CROUCH = 'crouch',
  FIRE = 'fire',
  ADS = 'ads',
  RELOAD = 'reload',
  INTERACT = 'interact',
  INVENTORY = 'inventory',
  QUICK_SLOT_1 = 'quick_slot_1',
  QUICK_SLOT_2 = 'quick_slot_2',
  QUICK_SLOT_3 = 'quick_slot_3',
  QUICK_SLOT_4 = 'quick_slot_4',
  QUICK_SLOT_5 = 'quick_slot_5',
}

export type KeyMap = Record<InputAction, string[]>;

const DEFAULT_KEY_MAP: KeyMap = {
  [InputAction.MOVE_LEFT]: ['KeyA', 'ArrowLeft'],
  [InputAction.MOVE_RIGHT]: ['KeyD', 'ArrowRight'],
  [InputAction.MOVE_UP]: ['KeyW', 'ArrowUp'],
  [InputAction.MOVE_DOWN]: ['KeyS', 'ArrowDown'],
  [InputAction.JUMP]: ['Space'],
  [InputAction.SPRINT]: ['ShiftLeft', 'ShiftRight'],
  [InputAction.CROUCH]: ['ControlLeft', 'ControlRight'],
  [InputAction.FIRE]: ['MouseLeft'],
  [InputAction.ADS]: ['MouseRight'],
  [InputAction.RELOAD]: ['KeyR'],
  [InputAction.INTERACT]: ['KeyF'],
  [InputAction.INVENTORY]: ['Tab'],
  [InputAction.QUICK_SLOT_1]: ['Digit1'],
  [InputAction.QUICK_SLOT_2]: ['Digit2'],
  [InputAction.QUICK_SLOT_3]: ['Digit3'],
  [InputAction.QUICK_SLOT_4]: ['Digit4'],
  [InputAction.QUICK_SLOT_5]: ['Digit5'],
};

const GAME_KEY_CODES = new Set(Object.values(DEFAULT_KEY_MAP).flat());

class InputManagerClass {
  private static instance: InputManagerClass;
  private keyMap: KeyMap = { ...DEFAULT_KEY_MAP };
  private pressedKeys: Set<string> = new Set();
  private justPressedKeys: Set<string> = new Set();
  private justReleasedKeys: Set<string> = new Set();
  private mousePosition = { x: 0, y: 0 };
  private mouseButtons: Record<number, boolean> = {};

  private constructor() {
    this.setupListeners();
    this.loadKeyBindings();
  }

  static getInstance(): InputManagerClass {
    if (!InputManagerClass.instance) {
      InputManagerClass.instance = new InputManagerClass();
    }
    return InputManagerClass.instance;
  }

  private setupListeners(): void {
    window.addEventListener('keydown', (e) => {
      if (this.isEditableTarget(e.target)) return;
      // 阻止 Tab/Space/方向键触发浏览器焦点切换、页面滚动等默认行为
      if (GAME_KEY_CODES.has(e.code)) {
        e.preventDefault();
      }
      if (!this.pressedKeys.has(e.code)) {
        this.justPressedKeys.add(e.code);
      }
      this.pressedKeys.add(e.code);
    });

    window.addEventListener('keyup', (e) => {
      this.pressedKeys.delete(e.code);
      this.justReleasedKeys.add(e.code);
    });

    // 切后台、失焦时浏览器可能丢失 keyup，必须主动清空按键状态，避免“卡键”持续移动
    window.addEventListener('blur', () => this.clearState());
    window.addEventListener('pagehide', () => this.clearState());
    document.addEventListener('visibilitychange', () => {
      if (document.hidden) this.clearState();
    });

    window.addEventListener('mousemove', (e) => {
      this.mousePosition.x = e.clientX;
      this.mousePosition.y = e.clientY;
    });

    window.addEventListener('mousedown', (e) => {
      this.mouseButtons[e.button] = true;
      const code = e.button === 0 ? 'MouseLeft' : e.button === 2 ? 'MouseRight' : `Mouse${e.button}`;
      this.justPressedKeys.add(code);
      this.pressedKeys.add(code);
    });

    window.addEventListener('mouseup', (e) => {
      this.mouseButtons[e.button] = false;
      const code = e.button === 0 ? 'MouseLeft' : e.button === 2 ? 'MouseRight' : `Mouse${e.button}`;
      this.pressedKeys.delete(code);
      this.justReleasedKeys.add(code);
    });

    // 禁用右键菜单
    window.addEventListener('contextmenu', (e) => e.preventDefault());
  }

  private isEditableTarget(target: EventTarget | null): boolean {
    if (!(target instanceof HTMLElement)) return false;
    const tag = target.tagName;
    return tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || target.isContentEditable;
  }

  /** 清空所有按键/鼠标按下状态（失焦、切后台、切换场景时调用） */
  clearState(): void {
    this.pressedKeys.clear();
    this.justPressedKeys.clear();
    this.justReleasedKeys.clear();
    this.mouseButtons = {};
  }

  /**
   * 每帧调用，清空 justPressed/justReleased
   */
  update(): void {
    this.justPressedKeys.clear();
    this.justReleasedKeys.clear();
  }

  // ========== 按键查询 ==========

  isDown(action: InputAction): boolean {
    const keys = this.keyMap[action];
    if (!keys) return false;
    return keys.some((k) => this.pressedKeys.has(k));
  }

  isPressed(action: InputAction): boolean {
    const keys = this.keyMap[action];
    if (!keys) return false;
    return keys.some((k) => this.justPressedKeys.has(k));
  }

  isReleased(action: InputAction): boolean {
    const keys = this.keyMap[action];
    if (!keys) return false;
    return keys.some((k) => this.justReleasedKeys.has(k));
  }

  // ========== 鼠标 ==========

  getMousePosition(): { x: number; y: number } {
    return { ...this.mousePosition };
  }

  isMouseDown(button: number): boolean {
    return !!this.mouseButtons[button];
  }

  // ========== 键位绑定 ==========

  bind(action: InputAction, keys: string[]): boolean {
    // 冲突检测：新按键不能与其他动作绑定
    for (const [otherAction, otherKeys] of Object.entries(this.keyMap)) {
      if (otherAction === action) continue;
      const conflict = keys.some((k) => otherKeys.includes(k));
      if (conflict) {
        console.warn(`[InputManager] Key conflict: ${keys} already bound to ${otherAction}`);
        return false;
      }
    }

    this.keyMap[action] = keys;
    this.saveKeyBindings();
    return true;
  }

  getBinding(action: InputAction): string[] {
    return [...(this.keyMap[action] || [])];
  }

  resetToDefault(): void {
    this.keyMap = { ...DEFAULT_KEY_MAP };
    this.saveKeyBindings();
  }

  // ========== 持久化 ==========

  private saveKeyBindings(): void {
    try {
      localStorage.setItem('bh_key_bindings', JSON.stringify(this.keyMap));
    } catch (e) {
      console.warn('[InputManager] Failed to save key bindings', e);
    }
  }

  private loadKeyBindings(): void {
    try {
      const raw = localStorage.getItem('bh_key_bindings');
      if (raw) {
        const parsed = JSON.parse(raw) as KeyMap;
        // 校验：确保所有 InputAction 都有绑定
        const hasAll = Object.values(InputAction).every((a) => a in parsed);
        if (hasAll) {
          this.keyMap = parsed;
        }
      }
    } catch (e) {
      console.warn('[InputManager] Failed to load key bindings', e);
    }
  }
}

export const InputManager = InputManagerClass.getInstance();
