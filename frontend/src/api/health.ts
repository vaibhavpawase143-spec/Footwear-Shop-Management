import { apiClient } from './client'
import type { ApiResponse, HealthStatus } from '../types'

export async function fetchHealthStatus(tenantOverride?: string): Promise<HealthStatus> {
  const headers = tenantOverride ? { 'X-Tenant-ID': tenantOverride } : {}
  const response = await apiClient.get<ApiResponse<HealthStatus>>('/health', { headers })
  return response.data.data
}

