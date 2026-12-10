import axios, { type AxiosInstance, type InternalAxiosRequestConfig } from 'axios'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'

export const apiClient: AxiosInstance = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 30000,
})

// Request interceptor: Attach Active Tenant ID and JWT Bearer token
apiClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    // 1. Tenant header resolution
    const activeTenantId = localStorage.getItem('tenant_id') || import.meta.env.VITE_DEFAULT_TENANT_ID || 'tenant-demo'
    if (activeTenantId) {
      config.headers['X-Tenant-ID'] = activeTenantId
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

