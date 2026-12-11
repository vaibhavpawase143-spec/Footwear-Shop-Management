import { apiClient } from './client'
import type { 
  ApiResponse, 
  PaginatedData, 
  TenantProfileResponse, 
  TenantSettingsDto, 
  TenantOnboardingRequest, 
  InviteStaffRequest, 
  StaffInvitationResponse, 
  SuperAdminMetricsResponse,
  UserSummaryDto,
  AuthResponse
} from '../types'

export async function onboardTenant(payload: TenantOnboardingRequest, signal?: AbortSignal): Promise<AuthResponse> {
  const response = await apiClient.post<ApiResponse<AuthResponse>>('/tenants/onboard', payload, { signal })
  const data = response.data.data
  localStorage.setItem('auth_token', data.accessToken)
  localStorage.setItem('refresh_token', data.refreshToken)
  localStorage.setItem('tenant_id', data.user.tenantId)
  return data
}

// Shop Owner Management
export async function getShopProfile(): Promise<TenantProfileResponse> {
  const response = await apiClient.get<ApiResponse<TenantProfileResponse>>('/tenant/profile')
  return response.data.data
}

export async function updateShopProfile(payload: Partial<TenantProfileResponse>): Promise<TenantProfileResponse> {
  const response = await apiClient.put<ApiResponse<TenantProfileResponse>>('/tenant/profile', payload)
  return response.data.data
}

export async function getShopSettings(): Promise<TenantSettingsDto> {
  const response = await apiClient.get<ApiResponse<TenantSettingsDto>>('/tenant/settings')
  return response.data.data
}

export async function updateShopSettings(payload: Partial<TenantSettingsDto>): Promise<TenantSettingsDto> {
  const response = await apiClient.put<ApiResponse<TenantSettingsDto>>('/tenant/settings', payload)
  return response.data.data
}

export async function getStaffList(): Promise<UserSummaryDto[]> {
  const response = await apiClient.get<ApiResponse<UserSummaryDto[]>>('/tenant/staff')
  return response.data.data
}

export async function inviteStaff(payload: InviteStaffRequest): Promise<StaffInvitationResponse> {
  const response = await apiClient.post<ApiResponse<StaffInvitationResponse>>('/tenant/staff/invite', payload)
  return response.data.data
}

export async function getStaffInvitations(): Promise<StaffInvitationResponse[]> {
  const response = await apiClient.get<ApiResponse<StaffInvitationResponse[]>>('/tenant/staff/invitations')
  return response.data.data
}

export async function revokeInvitation(invitationId: number): Promise<void> {
  await apiClient.delete<ApiResponse<void>>(`/tenant/staff/invitations/${invitationId}`)
}

export async function toggleStaffStatus(userId: number, active: boolean): Promise<UserSummaryDto> {
  const response = await apiClient.patch<ApiResponse<UserSummaryDto>>(`/tenant/staff/${userId}/status`, { active })
  return response.data.data
}

export async function assignStaffRole(userId: number, roleName: string): Promise<UserSummaryDto> {
  const response = await apiClient.put<ApiResponse<UserSummaryDto>>(`/tenant/staff/${userId}/role`, { roleName })
  return response.data.data
}

// Super Admin Management
export async function getAdminTenants(search?: string, page = 0, size = 10): Promise<PaginatedData<TenantProfileResponse>> {
  const params: Record<string, string | number> = { page, size }
  if (search) params.search = search
  const response = await apiClient.get<ApiResponse<PaginatedData<TenantProfileResponse>>>('/admin/tenants', { params })
  return response.data.data
}

export async function updateTenantStatus(tenantId: string, status: 'ACTIVE' | 'SUSPENDED', reason?: string): Promise<TenantProfileResponse> {
  const response = await apiClient.patch<ApiResponse<TenantProfileResponse>>(`/admin/tenants/${tenantId}/status`, { status, reason })
  return response.data.data
}

export async function getAdminMetrics(): Promise<SuperAdminMetricsResponse> {
  const response = await apiClient.get<ApiResponse<SuperAdminMetricsResponse>>('/admin/metrics')
  return response.data.data
}

