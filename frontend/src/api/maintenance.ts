import { apiClient } from './client'
import type { ApiResponse } from '../types'
import type { 
  SmartCleanupResultDto, 
  HardResetResultDto 
} from '../types/enterprise'

export async function triggerSmartCleanup(): Promise<SmartCleanupResultDto> {
  const res = await apiClient.post<ApiResponse<SmartCleanupResultDto>>('/maintenance/cleanup')
  return res.data.data
}

export async function triggerHardReset(payload: {
  confirmationPhrase: string
  password: string
}): Promise<HardResetResultDto> {
  const res = await apiClient.post<ApiResponse<HardResetResultDto>>('/maintenance/reset', payload)
  return res.data.data
}

export async function getCleanupLogs(): Promise<any[]> {
  const res = await apiClient.get<ApiResponse<any[]>>('/maintenance/cleanup/logs')
  return res.data.data
}

export async function getHardResetLogs(): Promise<any[]> {
  const res = await apiClient.get<ApiResponse<any[]>>('/maintenance/reset/logs')
  return res.data.data
}
