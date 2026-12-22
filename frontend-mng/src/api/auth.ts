import http, { unwrap } from './http'
import type { ChangePasswordDTO, LoginDTO, RegisterDTO, UserVO } from './types'

export function login(dto: LoginDTO): Promise<string> {
  return unwrap<string>(http.post('/auth/login', dto))
}

export function register(dto: RegisterDTO): Promise<UserVO> {
  return unwrap<UserVO>(http.post('/auth/register', dto))
}

export function logout(): Promise<void> {
  return unwrap<void>(http.post('/auth/logout'))
}

export function getInfo(): Promise<UserVO> {
  return unwrap<UserVO>(http.get('/auth/info'))
}

export function changePassword(dto: ChangePasswordDTO): Promise<void> {
  return unwrap<void>(http.post('/auth/password', dto))
}