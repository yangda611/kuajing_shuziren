import service from './index'
import type { ApiResult, VoiceClipVO, VoiceProfileVO } from '@/types/api'

export interface GenerateVoiceParams {
  voiceProfileId: number
  language: string
}

export interface CloneVoiceProfileParams {
  sourceMaterialId: number
  name: string
  supportedLanguages: string
}

export const voiceApi = {
  generate(contentDraftId: number, params: GenerateVoiceParams) {
    return service.post<ApiResult<VoiceClipVO>>(`/api/voice/${contentDraftId}/generate`, params)
  },

  getClipsByTraceId(traceId: string) {
    return service.get<ApiResult<VoiceClipVO[]>>(`/api/voice/clips/${traceId}`)
  },

  getProfiles() {
    return service.get<ApiResult<VoiceProfileVO[]>>('/api/voice/profiles')
  },

  cloneProfile(params: CloneVoiceProfileParams) {
    return service.post<ApiResult<VoiceProfileVO>>('/api/voice/profiles/clone', params)
  },
}
