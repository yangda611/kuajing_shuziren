import { defineStore } from 'pinia'
import { ref } from 'vue'
import { membershipApi } from '@/api/membership'
import type { AxiosResponse } from 'axios'
import type { ApiResult, PlanVO, OrderVO, MembershipVO } from '@/types/api'
import { invalidateResource } from '@/utils/resourceCache'
import { currentMembership as fetchCachedMembership, membershipPlans } from '@/utils/routeWarmup'

export const useMembershipStore = defineStore('membership', () => {
  const plans = ref<PlanVO[]>([])
  const currentMembership = ref<MembershipVO | null>(null)

  async function fetchPlans() {
    plans.value = await membershipPlans()
  }

  async function createOrder(planCode: string): Promise<OrderVO> {
    const res: AxiosResponse<ApiResult<OrderVO>> = await membershipApi.createOrder(planCode)
    invalidateResource('membership:me')
    return res.data.data
  }

  async function fetchMyMembership() {
    currentMembership.value = await fetchCachedMembership()
  }

  return { plans, currentMembership, fetchPlans, createOrder, fetchMyMembership }
})
