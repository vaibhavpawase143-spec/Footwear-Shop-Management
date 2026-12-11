import { apiClient } from './client'
import type { ApiResponse, AuthResponse, LoginRequest, RegisterRequest, UserSummaryDto, AcceptInvitationRequest } from '../types'

export async function login(payload: LoginRequest, signal?: AbortSignal): Promise<AuthResponse> {
  const response = await apiClient.post<ApiResponse<AuthResponse>>('/auth/login', payload, { signal })
  const data = response.data.data
  localStorage.setItem('auth_token', data.accessToken)
  localStorage.setItem('refresh_token', data.refreshToken)
  localStorage.setItem('tenant_id', data.user.tenantId)
  return data
}

export async function register(payload: RegisterRequest): Promise<AuthResponse> {
  const response = await apiClient.post<ApiResponse<AuthResponse>>('/auth/register', payload)
  const data = response.data.data
  localStorage.setItem('auth_token', data.accessToken)
  localStorage.setItem('refresh_token', data.refreshToken)
  localStorage.setItem('tenant_id', data.user.tenantId)
  return data
}

export async function refreshToken(): Promise<AuthResponse> {
  const currentRefreshToken = localStorage.getItem('refresh_token')
  if (!currentRefreshToken) {
    throw new Error('No refresh token available')
  }
  const response = await apiClient.post<ApiResponse<AuthResponse>>('/auth/refresh', {
    refreshToken: currentRefreshToken,
  })
  const data = response.data.data
  localStorage.setItem('auth_token', data.accessToken)
  localStorage.setItem('refresh_token', data.refreshToken)
  return data
}

export async function logout(): Promise<void> {
  const currentRefreshToken = localStorage.getItem('refresh_token')
  try {
    if (currentRefreshToken) {
      await apiClient.post<ApiResponse<void>>('/auth/logout', {
        refreshToken: currentRefreshToken,
      })
    }
  } finally {
    localStorage.removeItem('auth_token')
    localStorage.removeItem('refresh_token')
  }
}

export async function getCurrentUser(): Promise<UserSummaryDto> {
  const response = await apiClient.get<ApiResponse<UserSummaryDto>>('/auth/me')
  return response.data.data
}

export async function forgotPassword(email: string, tenantId?: string): Promise<string> {
  const response = await apiClient.post<ApiResponse<string>>('/auth/forgot-password', {
    email,
    tenantId,
  })
  return response.data.message || response.data.data
}

export async function resetPassword(token: string, newPassword: string): Promise<string> {
  const response = await apiClient.post<ApiResponse<string>>('/auth/reset-password', {
    token,
    newPassword,
  })
  return response.data.message || response.data.data
}

export async function verifyEmail(token: string): Promise<string> {
  const response = await apiClient.post<ApiResponse<string>>('/auth/verify-email', {
    token,
  })
  return response.data.message || response.data.data
}

export async function devContinueEmailVerification(): Promise<UserSummaryDto> {
  const response = await apiClient.post<ApiResponse<UserSummaryDto>>('/auth/verify-email/dev-continue')
  return response.data.data
}

export async function resendVerification(email: string, tenantId?: string): Promise<string> {
  const response = await apiClient.post<ApiResponse<string>>('/auth/resend-verification', {
    email,
    tenantId,
  })
  return response.data.message || response.data.data
}

export async function acceptStaffInvitation(payload: AcceptInvitationRequest): Promise<AuthResponse> {
  const response = await apiClient.post<ApiResponse<AuthResponse>>('/auth/invitation/accept', payload)
  const data = response.data.data
  localStorage.setItem('auth_token', data.accessToken)
  localStorage.setItem('refresh_token', data.refreshToken)
  localStorage.setItem('tenant_id', data.user.tenantId)
  return data
}
