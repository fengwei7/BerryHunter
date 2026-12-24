import Phaser from 'phaser';
import {GameManager, SceneKey} from '../core/GameManager';
import {AuthAPI} from '../api/auth.api';
import {authStore} from '../stores/auth.store';
import {SaveManager} from '../core/SaveManager';
import {AudioManager} from '../core/AudioManager';
import {loadGameClientConfig} from '../config/game-config';

/**
 * MenuScene — 主菜单/登录注册场景
 *
 * 职责：
 * 1. 显示游戏标题、版本号
 * 2. 登录/注册（真实 DOM 表单，接入后端 Sa-Token）
 * 3. 登录成功后拉取存档并进入藏身处
 */
export class MenuScene extends Phaser.Scene {
  private authPanel: HTMLDivElement | null = null;

  constructor() {
    super({ key: SceneKey.MENU });
  }

  create(): void {
    const { width, height } = this.scale;
    this.cameras.main.setBackgroundColor('#1a1a1a');

    this.add.text(width / 2, height / 3, 'BERRY HUNT', {
      fontSize: '64px',
      fontFamily: 'monospace',
      color: '#4a90d9',
      fontStyle: 'bold',
    }).setOrigin(0.5);

    this.add.text(width / 2, height / 3 + 50, 'v0.0.1-dev', {
      fontSize: '14px',
      fontFamily: 'monospace',
      color: '#666666',
    }).setOrigin(0.5);

    AudioManager.setScene(this);
    this.createAuthPanel();
    this.events.once('shutdown', () => this.destroyAuthPanel());
  }

  private createAuthPanel(): void {
    this.destroyAuthPanel();
    const container = document.getElementById('game-container') || document.body;
    const panel = document.createElement('div');
    panel.id = 'bh-auth-panel';
    panel.style.cssText = [
      'position:absolute',
      'left:50%',
      'top:58%',
      'transform:translate(-50%,-50%)',
      'width:360px',
      'padding:22px 24px',
      'background:#161616f2',
      'border:1px solid #4a90d9',
      'border-radius:8px',
      'font-family:monospace',
      'color:#eeeeee',
      'z-index:30',
      'box-shadow:0 8px 32px #000a',
    ].join(';');

    const tabs = document.createElement('div');
    tabs.style.cssText = 'display:flex;gap:16px;margin-bottom:16px;';
    const btnLoginTab = document.createElement('button');
    btnLoginTab.textContent = '登录';
    const btnRegisterTab = document.createElement('button');
    btnRegisterTab.textContent = '注册';
    for (const b of [btnLoginTab, btnRegisterTab]) {
      b.type = 'button';
      b.style.cssText = 'flex:1;padding:8px;border:1px solid #333;background:#222;color:#aaa;cursor:pointer;font-family:monospace;font-size:15px;';
      tabs.appendChild(b);
    }
    panel.appendChild(tabs);

    const form = document.createElement('div');
    form.style.cssText = 'display:flex;flex-direction:column;gap:10px;';
    panel.appendChild(form);

    const usernameInput = document.createElement('input');
    usernameInput.placeholder = '用户名（4-20位字母/数字/下划线）';
    usernameInput.autocomplete = 'username';
    const passwordInput = document.createElement('input');
    passwordInput.type = 'password';
    passwordInput.placeholder = '密码（6-20位）';
    passwordInput.autocomplete = 'current-password';
    const nicknameInput = document.createElement('input');
    nicknameInput.placeholder = '昵称（选填）';
    const emailInput = document.createElement('input');
    emailInput.placeholder = '邮箱（选填）';
    const phoneInput = document.createElement('input');
    phoneInput.placeholder = '手机号（选填）';
    const inputs = [usernameInput, passwordInput, nicknameInput, emailInput, phoneInput];
    for (const input of inputs) {
      input.style.cssText = 'width:100%;padding:9px 10px;background:#0f0f0f;border:1px solid #333;color:#eee;outline:none;font-family:monospace;font-size:14px;box-sizing:border-box;';
      input.addEventListener('keydown', (e) => e.stopPropagation());
    }
    passwordInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') submit();
    });
    for (const input of inputs) form.appendChild(input);

    const submitBtn = document.createElement('button');
    submitBtn.type = 'button';
    submitBtn.textContent = '登录';
    submitBtn.style.cssText = 'margin-top:6px;padding:10px;background:#4a90d9;border:none;color:#111;font-family:monospace;font-size:16px;font-weight:bold;cursor:pointer;';
    form.appendChild(submitBtn);

    const message = document.createElement('div');
    message.style.cssText = 'margin-top:10px;font-size:13px;min-height:18px;color:#d94a4a;word-break:break-word;';
    panel.appendChild(message);

    let mode: 'login' | 'register' = 'login';
    let busy = false;

    const updateMode = () => {
      const isRegister = mode === 'register';
      nicknameInput.style.display = isRegister ? 'block' : 'none';
      emailInput.style.display = isRegister ? 'block' : 'none';
      phoneInput.style.display = isRegister ? 'block' : 'none';
      submitBtn.textContent = isRegister ? '注册并登录' : '登录';
      btnLoginTab.style.background = isRegister ? '#222' : '#2a4a6a';
      btnLoginTab.style.color = isRegister ? '#aaa' : '#fff';
      btnRegisterTab.style.background = isRegister ? '#2a4a6a' : '#222';
      btnRegisterTab.style.color = isRegister ? '#fff' : '#aaa';
      message.textContent = '';
      passwordInput.autocomplete = isRegister ? 'new-password' : 'current-password';
    };

    const setMessage = (text: string, ok = false) => {
      message.textContent = text;
      message.style.color = ok ? '#4ad94a' : '#d94a4a';
    };

    const submit = async () => {
      if (busy) return;
      const username = usernameInput.value.trim();
      const password = passwordInput.value;
      if (!username || !password) {
        setMessage('请输入用户名和密码');
        return;
      }
      if (mode === 'register') {
        if (!/^[a-zA-Z0-9_]{4,20}$/.test(username)) {
          setMessage('用户名必须是4-20位字母、数字或下划线');
          return;
        }
        if (password.length < 6 || password.length > 20) {
          setMessage('密码长度必须在6-20位之间');
          return;
        }
      }
      busy = true;
      submitBtn.disabled = true;
      submitBtn.style.opacity = '0.6';
      setMessage(mode === 'register' ? '注册中...' : '登录中...', true);
      try {
        if (mode === 'register') {
          await AuthAPI.register({
            username,
            password,
            nickname: nicknameInput.value.trim() || undefined,
            email: emailInput.value.trim() || undefined,
            phone: phoneInput.value.trim() || undefined,
          });
        }
        const token = await AuthAPI.login({ username, password });
        localStorage.setItem('access_token', token);
        const userInfo = await AuthAPI.info();
        authStore.getState().login(token, userInfo);
        try {
          await loadGameClientConfig();
        } catch (e) {
          console.warn('[MenuScene] Failed to load server game config', e);
        }
        await SaveManager.loadSave();
        setMessage('登录成功，正在进入藏身处...', true);
        this.destroyAuthPanel();
        await GameManager.getInstance().switchScene(SceneKey.HIDEOUT);
      } catch (error: any) {
        console.error(`[MenuScene] ${mode} failed:`, error);
        const text = error?.response?.data?.message || error?.message || '请求失败，请稍后重试';
        setMessage(text);
      } finally {
        busy = false;
        if (submitBtn) {
          submitBtn.disabled = false;
          submitBtn.style.opacity = '1';
        }
      }
    };

    btnLoginTab.addEventListener('click', () => { mode = 'login'; updateMode(); });
    btnRegisterTab.addEventListener('click', () => { mode = 'register'; updateMode(); });
    submitBtn.addEventListener('click', () => { void submit(); });

    updateMode();
    container.appendChild(panel);
    this.authPanel = panel;
    usernameInput.focus();
  }

  private destroyAuthPanel(): void {
    if (this.authPanel) {
      this.authPanel.remove();
      this.authPanel = null;
    }
    document.getElementById('bh-auth-panel')?.remove();
  }

  async onLeave(): Promise<void> {
    this.destroyAuthPanel();
  }
}
