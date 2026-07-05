import service from './index'
import type { ApiResult, PlanVO, OrderVO, MembershipVO } from '@/types/api'

export const membershipApi = {
  getPlans() {
    return service.get<ApiResult<PlanVO[]>>('/api/membership/plans')
  },

  createOrder(planCode: string) {
    return service.post<ApiResult<OrderVO>>('/api/membership/orders', { planCode })
  },

  getOrder(orderNo: string) {
    return service.get<ApiResult<OrderVO>>(`/api/membership/orders/${orderNo}`)
  },

  getMyMembership() {
    return service.get<ApiResult<MembershipVO>>('/api/membership/me')
  },
}
