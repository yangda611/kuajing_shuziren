import service from './index'
import type { ApiResult, PageResult, TaskJobVO, TaskTraceVO } from '@/types/api'

export const taskApi = {
  getTrace(traceId: string) {
    return service.get<ApiResult<TaskTraceVO[]>>(`/api/task/trace/${traceId}`)
  },

  getMyTasks(params: {
    page?: number
    size?: number
    taskType?: string
    status?: string
  }) {
    return service.get<PageResult<TaskJobVO>>('/api/task/my', { params })
  },
}
