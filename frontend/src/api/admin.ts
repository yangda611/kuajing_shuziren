import service from './index'
import type { ApiResult, PageResult, UserWithMembershipVO, AdminOrderVO, PromotionVO, AdminDashboardVO, MaterialVO, MaterialUsageVO, TaskJobVO } from '@/types/api'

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

  adjustMaterialQuota(userId: number, avatarVideoLimit: number, audioLimit: number) {
    return service.post<ApiResult<MaterialUsageVO>>(`/api/admin/users/${userId}/material-quota`, {
      avatarVideoLimit,
      audioLimit,
    })
  },

  changeUserRole(userId: number, role: 'USER' | 'ADMIN') {
    return service.post<ApiResult<UserWithMembershipVO>>(`/api/admin/users/${userId}/role`, { role })
  },

  getOrders(page: number, size: number, status?: string) {
    return service.get<PageResult<AdminOrderVO>>('/api/admin/orders', {
      params: { page, size, status },
    })
  },

  getTasks(params: {
    page?: number
    size?: number
    userId?: number
    taskType?: string
    status?: string
  }) {
    return service.get<PageResult<TaskJobVO>>('/api/admin/tasks', { params })
  },

  getUserTasks(userId: number, params: {
    page?: number
    size?: number
    taskType?: string
    status?: string
  }) {
    return service.get<PageResult<TaskJobVO>>(`/api/admin/users/${userId}/tasks`, { params })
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

  getMaterials(params: {
    scope?: string
    type?: string
    category?: string
    ownerUserId?: number
    status?: string
  }) {
    return service.get<ApiResult<MaterialVO[]>>('/api/admin/materials', { params })
  },

  uploadOfficialMaterial(params: {
    file: File
    category?: string
    displayName?: string
    tags?: string
    durationSeconds?: number
  }) {
    const formData = new FormData()
    formData.append('file', params.file)
    if (params.category) formData.append('category', params.category)
    if (params.displayName) formData.append('displayName', params.displayName)
    if (params.tags) formData.append('tags', params.tags)
    if (params.durationSeconds !== undefined) formData.append('durationSeconds', String(params.durationSeconds))
    return service.post<ApiResult<MaterialVO>>('/api/admin/materials/official/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  syncOfficialMaterials(params: {
    prefix?: string
    category?: string
    tags?: string
  }) {
    return service.post<ApiResult<MaterialVO[]>>('/api/admin/materials/official/sync', params)
  },

  updateMaterial(id: number, params: {
    displayName?: string
    category?: string
    tags?: string
    status?: string
    sortOrder?: number
    ownerUserId?: number
  }) {
    return service.post<ApiResult<MaterialVO>>(`/api/admin/materials/${id}`, params)
  },

  replaceMaterialFile(id: number, file: File, durationSeconds?: number) {
    const formData = new FormData()
    formData.append('file', file)
    if (durationSeconds !== undefined) formData.append('durationSeconds', String(durationSeconds))
    return service.post<ApiResult<MaterialVO>>(`/api/admin/materials/${id}/replace`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  batchUpdateMaterialStatus(ids: number[], status: string) {
    return service.post<ApiResult<MaterialVO[]>>('/api/admin/materials/batch-status', { ids, status })
  },

  batchDeleteMaterials(ids: number[]) {
    return service.post<ApiResult<null>>('/api/admin/materials/batch-delete', { ids })
  },
}
