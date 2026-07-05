import service from './index'
import type { ApiResult, ComposeWorkVO } from '@/types/api'

export interface GenerateComposeParams {
  coverTitle: string
  coverSubtitle: string
  subtitleText: string
  subtitleLanguage: string
  bgmMaterialId: number
  templateCode: string
  smartClipEnabled: boolean
}

export const composeApi = {
  generate(avatarClipId: number, params: GenerateComposeParams) {
    return service.post<ApiResult<ComposeWorkVO>>(`/api/compose/${avatarClipId}/generate`, params)
  },

  getWorksByTraceId(traceId: string) {
    return service.get<ApiResult<ComposeWorkVO[]>>(`/api/compose/works/${traceId}`)
  },
}
