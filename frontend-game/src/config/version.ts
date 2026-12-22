/**
 * 版本信息
 *
 * 用于热更新检查，每次发布时递增。
 * 遵循语义化版本：主版本.次版本.补丁版本
 */

export const VERSION = {
  MAJOR: 0,
  MINOR: 0,
  PATCH: 1,
  CHANNEL: 'dev', // dev / beta / stable
} as const;

export function getVersionString(): string {
  return `${VERSION.MAJOR}.${VERSION.MINOR}.${VERSION.PATCH}-${VERSION.CHANNEL}`;
}
