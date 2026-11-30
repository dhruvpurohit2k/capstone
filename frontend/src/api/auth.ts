import { loginResponseSchema, logoutResponseSchema } from '../features/auth/schemas/authResponses.ts'
import { apiRequest } from './client.ts'

type LoginRequest = {
  email: string
  password: string
}

export function login(data: LoginRequest) {
  return apiRequest({ method: 'POST', url: '/auth/login', data }, loginResponseSchema)
}

export function logout() {
  return apiRequest({ method: 'POST', url: '/auth/logout' }, logoutResponseSchema)
}
