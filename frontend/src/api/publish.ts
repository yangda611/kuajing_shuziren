import service from './index'
import type { ApiResult, PublishTaskVO, PublishAccountVO } from '@/types/api'

export interface CreatePublishParams {
  composeWorkId: number
  publishTitle: string
  hashtags: string
  publishMode: string
  platformAccountIds: number[]
}

export const publishApi = {
  getAccounts() {
    return service.get<ApiResult<PublishAccountVO[]>>('/api/publish/accounts')
  },

  bindAccount(platform: string, platformAccountId: string) {
    return service.post<ApiResult<PublishAccountVO>>('/api/publish/accounts', { platform, platformAccountId })
  },

  unbindAccount(accountId: number) {
    return service.delete<ApiResult<null>>(`/api/publish/accounts/${accountId}`)
  },

  createTasks(params: CreatePublishParams) {
    return service.post<ApiResult<PublishTaskVO[]>>('/api/publish/tasks', params)
  },

  getTasksByTraceId(traceId: string) {
    return service.get<ApiResult<PublishTaskVO[]>>(`/api/publish/tasks/${traceId}`)
  },
}
