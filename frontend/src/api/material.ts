import service from './index'
import type { ApiResult, MaterialVO } from '@/types/api'

export interface UploadMaterialParams {
  file: File
  type: 'AUDIO' | 'IMAGE' | 'VIDEO'
  durationSeconds?: number
}

export const materialApi = {
  upload(params: UploadMaterialParams) {
    const formData = new FormData()
    formData.append('file', params.file)
    formData.append('type', params.type)
    if (params.durationSeconds !== undefined) {
      formData.append('durationSeconds', String(params.durationSeconds))
    }
    return service.post<ApiResult<MaterialVO>>('/api/material/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  list(type?: string) {
    return service.get<ApiResult<MaterialVO[]>>('/api/material/list', {
      params: type ? { type } : {},
    })
  },
}
