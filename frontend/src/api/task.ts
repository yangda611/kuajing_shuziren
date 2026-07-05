import service from './index'
import type { ApiResult, TaskTraceVO } from '@/types/api'

export const taskApi = {
  getTrace(traceId: string) {
    return service.get<ApiResult<TaskTraceVO[]>>(`/api/task/trace/${traceId}`)
  },
}
