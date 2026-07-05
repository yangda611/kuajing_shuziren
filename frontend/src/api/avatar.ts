import service from './index'
import type { ApiResult, AvatarClipVO, AvatarProfileVO } from '@/types/api'

export interface CreateAvatarProfileParams {
  sourceMaterialId: number
  name: string
}

export const avatarApi = {
  generate(voiceClipId: number, avatarProfileId: number) {
    return service.post<ApiResult<AvatarClipVO>>(`/api/avatar/${voiceClipId}/generate`, { avatarProfileId })
  },

  getClipsByTraceId(traceId: string) {
    return service.get<ApiResult<AvatarClipVO[]>>(`/api/avatar/clips/${traceId}`)
  },

  getProfiles() {
    return service.get<ApiResult<AvatarProfileVO[]>>('/api/avatar/profiles')
  },

  createProfile(params: CreateAvatarProfileParams) {
    return service.post<ApiResult<AvatarProfileVO>>('/api/avatar/profiles/create', params)
  },
}
