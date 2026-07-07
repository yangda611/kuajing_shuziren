import service from './index'
import type { ApiResult, MaterialUsageVO, MaterialVO } from '@/types/api'

export interface UploadMaterialParams {
  file: File
  type: 'AUDIO' | 'IMAGE' | 'VIDEO'
  category?: string
  displayName?: string
  tags?: string
  durationSeconds?: number
}

export const materialApi = {
  upload(params: UploadMaterialParams) {
    const formData = new FormData()
    formData.append('file', params.file)
    formData.append('type', params.type)
    if (params.category) formData.append('category', params.category)
    if (params.displayName) formData.append('displayName', params.displayName)
    if (params.tags) formData.append('tags', params.tags)
    if (params.durationSeconds !== undefined) {
      formData.append('durationSeconds', String(params.durationSeconds))
    }
    return service.post<ApiResult<MaterialVO>>('/api/material/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  list(type?: string, scope?: string, category?: string) {
    return service.get<ApiResult<MaterialVO[]>>('/api/material/list', {
      params: { type, scope, category },
    })
  },

  usage() {
    return service.get<ApiResult<MaterialUsageVO>>('/api/material/usage')
  },

  delete(id: number) {
    return service.delete<ApiResult<null>>(`/api/material/${id}`)
  },
}
