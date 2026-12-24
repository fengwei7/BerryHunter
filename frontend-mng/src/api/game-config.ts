import http, { unwrap } from './http'

export interface GameConfigVersion {
  id?: number
  configName: string
  configVersion: string
  contentHash?: string | null
  content: string
  createTime?: string | null
  updateTime?: string | null
}

export interface GameConfigSaveDTO {
  configName?: string
  configVersion: string
  content: string
}

export function listGameConfigs(): Promise<GameConfigVersion[]> {
  return unwrap<GameConfigVersion[]>(http.get('/game/config/list'))
}

export function getGameConfig(name: string): Promise<GameConfigVersion> {
  return unwrap<GameConfigVersion>(http.get(`/game/config/${name}`))
}

export function createGameConfig(dto: GameConfigSaveDTO): Promise<GameConfigVersion> {
  return unwrap<GameConfigVersion>(http.post('/game/config', dto))
}

export function updateGameConfig(name: string, dto: GameConfigSaveDTO): Promise<GameConfigVersion> {
  return unwrap<GameConfigVersion>(http.put(`/game/config/${name}`, dto))
}

export function deleteGameConfig(name: string): Promise<void> {
  return unwrap<void>(http.delete(`/game/config/${name}`))
}

export function refreshGameConfigCache(): Promise<Record<string, string>> {
  return unwrap<Record<string, string>>(http.post('/game/config/refresh'))
}
