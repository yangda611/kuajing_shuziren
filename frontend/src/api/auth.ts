import service from './index'
import type { ApiResult, LoginResult, UserVO } from '@/types/api'

export const authApi = {
  login(phone: string, password: string) {
    return service.post<ApiResult<LoginResult>>('/api/auth/login', { phone, password })
  },

  register(phone: string, password: string) {
    return service.post<ApiResult<LoginResult>>('/api/auth/register', { phone, password })
  },

  getMe() {
    return service.get<ApiResult<UserVO>>('/api/auth/me')
  },
}
