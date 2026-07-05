import { defineStore } from 'pinia'
import { ref } from 'vue'
import { membershipApi } from '@/api/membership'
import type { AxiosResponse } from 'axios'
import type { ApiResult, PlanVO, OrderVO, MembershipVO } from '@/types/api'

export const useMembershipStore = defineStore('membership', () => {
  const plans = ref<PlanVO[]>([])
  const currentMembership = ref<MembershipVO | null>(null)

  async function fetchPlans() {
    const res: AxiosResponse<ApiResult<PlanVO[]>> = await membershipApi.getPlans()
    plans.value = res.data.data
  }

  async function createOrder(planCode: string): Promise<OrderVO> {
    const res: AxiosResponse<ApiResult<OrderVO>> = await membershipApi.createOrder(planCode)
    return res.data.data
  }

  async function fetchMyMembership() {
    const res: AxiosResponse<ApiResult<MembershipVO>> = await membershipApi.getMyMembership()
    currentMembership.value = res.data.data
  }

  return { plans, currentMembership, fetchPlans, createOrder, fetchMyMembership }
})
