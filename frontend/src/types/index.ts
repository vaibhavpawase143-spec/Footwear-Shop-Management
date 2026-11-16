/**
 * Core domain types and API contracts
 */

export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T
  timestamp: string
}

export interface HealthStatus {
  status: 'UP' | 'DOWN'
  service: string
  profile: string
  tenantResolved: boolean
  currentTenant: string
}

export type RoleType = 'ROLE_SUPER_ADMIN' | 'ROLE_SHOP_OWNER' | 'ROLE_STAFF'

export interface Role {
  id: number
  name: RoleType
  description?: string
}

export interface User {
  id: number
  tenantId: string
  username: string
  email: string
  firstName?: string
  lastName?: string
  isActive: boolean
  roles: Role[]
}

export interface Tenant {
  id: string
  name: string
  subdomain: string
  status: 'ACTIVE' | 'SUSPENDED' | 'PENDING'
  createdAt: string
  updatedAt: string
}
