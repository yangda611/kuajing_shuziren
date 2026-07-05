import service from './index'
import type { ApiResult, PageResult, UserWithMembershipVO, AdminOrderVO, PromotionVO, AdminDashboardVO } from '@/types/api'

export const adminApi = {
  getDashboard() {
    return service.get<ApiResult<AdminDashboardVO>>('/api/admin/dashboard')
  },

  getUsers(page: number, size: number, phone?: string) {
    return service.get<PageResult<UserWithMembershipVO>>('/api/admin/users', {
      params: { page, size, phone },
    })
  },

  adjustMembership(userId: number, totalMonths: number) {
    return service.post<ApiResult<unknown>>(`/api/admin/users/${userId}/adjust-membership`, { totalMonths })
  },

  changeUserRole(userId: number, role: 'USER' | 'ADMIN') {
    return service.post<ApiResult<UserWithMembershipVO>>(`/api/admin/users/${userId}/role`, { role })
  },

  getOrders(page: number, size: number, status?: string) {
    return service.get<PageResult<AdminOrderVO>>('/api/admin/orders', {
      params: { page, size, status },
    })
  },

  getPromotions() {
    return service.get<ApiResult<PromotionVO[]>>('/api/admin/promotions')
  },

  createPromotion(params: {
    code: string
    applicablePlanCode: string
    giftMonths: number
    validFrom: string
    validTo: string
    maxUsesPerUser?: number
  }) {
    return service.post<ApiResult<PromotionVO>>('/api/admin/promotions', params)
  },

  disablePromotion(code: string) {
    return service.post<ApiResult<null>>(`/api/admin/promotions/${code}/disable`)
  },
}
