import axios, { type AxiosInstance, type InternalAxiosRequestConfig } from 'axios'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'

export const apiClient: AxiosInstance = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 65000,
})

export function isBackendUnreachableError(err: unknown): boolean {
  const axiosErr = err as {
    response?: { status?: number }
    code?: string
  }
  if (!axiosErr) return false
  if (axiosErr.code === 'ERR_CANCELED') return false
  return (
    !axiosErr.response ||
    axiosErr.code === 'ECONNABORTED' ||
    [502, 503, 504].includes(axiosErr.response?.status ?? 0)
  )
}

const PUBLIC_AUTH_PATHS = [
  '/auth/login',
  '/auth/forgot-password',
  '/auth/reset-password',
  '/auth/verify-email',
  '/auth/resend-verification',
  '/auth/invitation/accept',
  '/tenants/onboard',
]

export function extractApiErrorMessage(
  err: unknown,
  fallback = 'Something went wrong. Please try again.'
): string {
  const axiosErr = err as {
    response?: { data?: { message?: string; data?: unknown } }
    message?: string
  }
  const respData = axiosErr?.response?.data
  if (respData) {
    if (respData.data && typeof respData.data === 'object' && !Array.isArray(respData.data)) {
      const fieldMessages = Object.values(respData.data as Record<string, unknown>)
        .filter((v): v is string => typeof v === 'string' && v.trim().length > 0)
      if (fieldMessages.length > 0) {
        return fieldMessages.join(' • ')
      }
    }
    if (typeof respData.message === 'string' && respData.message.trim().length > 0) {
      return respData.message
    }
  }
  if (axiosErr?.message && axiosErr.message.trim().length > 0) {
    return axiosErr.message
  }
  return fallback
}

// Request interceptor: Attach Active Tenant ID and JWT Bearer token
apiClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    // Normalize duplicate /api/v1 prefix when baseURL already ends with /api/v1
    const base = (config.baseURL || '').replace(/\/+$/, '')
    if (config.url && base.endsWith('/api/v1') && config.url.startsWith('/api/v1/')) {
      config.url = config.url.slice('/api/v1'.length)
    }

    const requestPath = config.url || ''
    const isPublicAuth = PUBLIC_AUTH_PATHS.some((p) => requestPath.includes(p))

    // 1. Tenant header resolution (skip default fallback on public auth endpoints so email-only login works)
    if (!isPublicAuth) {
      const activeTenantId = localStorage.getItem('tenant_id') || import.meta.env.VITE_DEFAULT_TENANT_ID || 'tenant-demo'
      if (activeTenantId) {
        config.headers['X-Tenant-ID'] = activeTenantId
      }
    }

    // 2. JWT authorization token resolution
    const token = localStorage.getItem('auth_token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }

    return config
  },
  (error) => Promise.reject(error)
)

// Response interceptor: Normalize API errors, cold-start timeouts, and 401 unauthenticated
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('auth_token')
    } else if (
      !error.response ||
      error.code === 'ECONNABORTED' ||
      [502, 503, 504].includes(error.response?.status)
    ) {
      error.message =
        'Server is waking up or temporarily unreachable. Please wait a few seconds and try again.'
    }
    return Promise.reject(error)
  }
)

