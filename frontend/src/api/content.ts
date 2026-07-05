import service from './index'
import type { ApiResult, ContentDraftVO } from '@/types/api'

export interface ParseContentParams {
  sourceType: string
  referenceUrl: string
  pipelineMode: string
  platform?: string
}

export interface RewriteContentParams {
  platform: string
}

export interface SaveRewriteParams {
  rawText: string
}

export const contentApi = {
  parse(params: ParseContentParams) {
    return service.post<ApiResult<ContentDraftVO>>('/api/content/parse', params)
  },

  rewrite(id: number, params: RewriteContentParams) {
    return service.post<ApiResult<null>>(`/api/content/${id}/rewrite`, params)
  },

  saveRewriteText(id: number, text: string) {
    return service.post<ApiResult<ContentDraftVO>>(`/api/content/${id}/rewrite-text`, { rawText: text } as SaveRewriteParams)
  },

  getByTraceId(traceId: string) {
    return service.get<ApiResult<ContentDraftVO>>(`/api/content/${traceId}`)
  },
}
