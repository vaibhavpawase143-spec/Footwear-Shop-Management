/**
 * Core domain types and API contracts
 */

export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T
  timestamp: string
}

export interface PaginatedData<T> {
  content: T[]
  totalElements: number
  totalPages: number
  size: number
  number: number
}

export interface HealthStatus {
  status: 'UP' | 'DOWN'
  service: string
  profile: string
  mailConfigured?: boolean
  tenantResolved: boolean
  currentTenant: string
}

export type RoleType = 'ROLE_SUPER_ADMIN' | 'ROLE_SHOP_OWNER' | 'ROLE_STAFF'

export interface Role {
  id: number
  name: RoleType
  description?: string
}

export interface UserSummaryDto {
  id: number
  tenantId: string
  username: string
  email: string
  firstName?: string
  lastName?: string
  isActive?: boolean
  emailVerified?: boolean
  roles: string[]
}

export interface AuthResponse {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresInMs: number
  user: UserSummaryDto
}

export interface LoginRequest {
  usernameOrEmail: string
  password: string
  tenantId?: string
}

export interface RegisterRequest {
  tenantId: string
  username: string
  email: string
  password: string
  firstName?: string
  lastName?: string
  role?: string
}

export interface TenantProfileResponse {
  id: string
  name: string
  subdomain: string
  status: 'ACTIVE' | 'SUSPENDED'
  phone?: string
  email?: string
  address?: string
  city?: string
  state?: string
  postalCode?: string
  country?: string
  currency: string
  timezone: string
  logoUrl?: string
  businessRegistrationNo?: string
  taxNumber?: string
  createdAt: string
  updatedAt: string
  totalStaff: number
}

export interface TenantSettingsDto {
  tenantId: string
  allowStaffDiscount: boolean
  maxDiscountPercentage: number
  lowStockAlertThreshold: number
  enableLoyaltyPoints: boolean
  defaultTaxRate: number
  receiptHeaderMessage?: string
  receiptFooterMessage?: string
  updatedAt?: string
}

export interface TenantOnboardingRequest {
  shopName: string
  subdomain: string
  phone?: string
  email?: string
  address?: string
  city?: string
  state?: string
  postalCode?: string
  country?: string
  currency?: string
  timezone?: string
  gstin?: string
  ownerUsername: string
  ownerEmail: string
  ownerPassword: string
  ownerFirstName?: string
  ownerLastName?: string
}

export interface InviteStaffRequest {
  email: string
  roleName?: string
}

export interface AcceptInvitationRequest {
  token: string
  username: string
  password: string
  firstName?: string
  lastName?: string
}

export interface StaffInvitationResponse {
  id: number
  tenantId: string
  email: string
  roleName: string
  invitationToken?: string
  status: 'PENDING' | 'ACCEPTED' | 'EXPIRED' | 'REVOKED'
  expiresAt: string
  createdAt: string
  acceptedAt?: string
}

export interface SuperAdminMetricsResponse {
  totalTenants: number
  activeTenants: number
  suspendedTenants: number
  totalUsers: number
}

export * from './license'
