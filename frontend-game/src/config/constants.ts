/**
 * 全局常量定义
 *
 * 所有游戏内固定数值在此定义，禁止在业务代码中写死。
 */

// 网格系统（仓库/背包）
export const GRID = {
  CELL_SIZE: 48, // 每个格子像素尺寸
  STASH_WIDTH: 10, // 初始仓库宽度
  STASH_HEIGHT: 16, // 初始仓库高度
  SAFEBOX_SIZE: 1, // 保险箱初始尺寸 (1x1)
} as const;

// 物理参数
export const PHYSICS = {
  PLAYER_SPEED_WALK: 150,
  PLAYER_SPEED_RUN: 280,
  PLAYER_SPEED_CROUCH: 80,
  PLAYER_JUMP_VELOCITY: -350,
  PLAYER_MAX_FALL_SPEED: 600,
  FRICTION: 0.85,
} as const;

// 战斗参数
export const COMBAT = {
  FIRE_RATE_BASE: 600, // 基础射速 RPM
  RECOIL_RECOVERY: 0.92, // 后坐力恢复系数
  SPREAD_BASE: 0.15, // 基础散布（弧度）
  SPREAD_CROUCH_MULTIPLIER: 0.7,
  SPREAD_MOVE_MULTIPLIER: 1.5,
  SPREAD_ADS_MULTIPLIER: 0.3,
  BULLET_VELOCITY: 1200,
  BULLET_MAX_DISTANCE: 2000,
} as const;

// 部位伤害倍率
export const LIMB_MULTIPLIERS = {
  HEAD: 1.0,
  THORAX: 1.0,
  STOMACH: 1.0,
  ARMS: 0.7,
  LEGS: 0.6,
} as const;

// 游戏时间
export const TIME = {
  RAID_DURATION: 30 * 60, // 战局时间限制（秒）
  SCAV_COOLDOWN: 15 * 60, // 流浪者模式冷却（秒）
  SAVE_DEBOUNCE: 3000, // 存档防抖（毫秒）
} as const;

// 颜色常量
export const COLORS = {
  UI_BACKGROUND: 0x1a1a1a,
  UI_PANEL: 0x2a2a2a,
  UI_BORDER: 0x3a3a3a,
  UI_HIGHLIGHT: 0x4a90d9,
  UI_DANGER: 0xd94a4a,
  UI_SUCCESS: 0x4ad94a,
  UI_TEXT: 0xeeeeee,
  UI_TEXT_DIM: 0x888888,
} as const;
