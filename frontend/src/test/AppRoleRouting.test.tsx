import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import App from '@/App'
import * as authApi from '@/api/auth'
import * as healthApi from '@/api/health'

vi.mock('@/api/auth', () => ({
  login: vi.fn(),
  register: vi.fn(),
  logout: vi.fn(),
  refreshToken: vi.fn(),
  getCurrentUser: vi.fn(),
  forgotPassword: vi.fn(),
}))

vi.mock('@/api/health', () => ({
  fetchHealthStatus: vi.fn(),
}))

vi.mock('@/components/SuperAdminDashboard', () => ({
  SuperAdminDashboard: () => <div data-testid="super-admin-panel">Super Admin Workspace</div>,
}))

vi.mock('@/components/ShopOwnerDashboard', () => ({
  ShopOwnerDashboard: () => <div data-testid="shop-owner-panel">Shop Owner Workspace</div>,
}))

vi.mock('@/components/pos/PosDashboard', () => ({
  PosDashboard: () => <div data-testid="pos-panel">POS Terminal Workspace</div>,
}))

vi.mock('@/components/reports/PlatformConsolidationView', () => ({
  PlatformConsolidationView: () => <div>Cross-Tenant Analytics</div>,
}))

describe('App Role-Based Routing & Auth Separation', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    vi.mocked(healthApi.fetchHealthStatus).mockResolvedValue({
      status: 'UP',
      profile: 'dev',
      currentTenant: 'tenant-demo',
      database: 'PostgreSQL',
      timestamp: '2026-12-10T00:00:00Z',
    } as any)
  })

  it('shows clean AuthScreen before login without internal tabs or Tenant Context Controller', async () => {
    render(<App />)

    expect(await screen.findByRole('button', { name: /^Sign In$/i })).toBeInTheDocument()
    expect(screen.getByLabelText(/Shop \/ Workspace ID/i)).toBeInTheDocument()
    expect(screen.queryByText(/Tenant Context Controller/i)).not.toBeInTheDocument()
    expect(screen.queryByText(/Phase 9 Complete/i)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /POS Billing/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Platform & Tenants/i })).not.toBeInTheDocument()
  })

  it('renders dedicated Super Admin workspace for ROLE_SUPER_ADMIN without shop POS clutter', async () => {
    localStorage.setItem('auth_token', 'fake-jwt')
    vi.mocked(authApi.getCurrentUser).mockResolvedValue({
      id: 1,
      username: 'platform_admin',
      email: 'admin@footwear.saas',
      tenantId: 'platform',
      roles: ['ROLE_SUPER_ADMIN'],
      isActive: true,
      emailVerified: true,
      createdAt: '2026-01-01T00:00:00Z',
    })

    render(<App />)

    await waitFor(() => {
      expect(screen.getByTestId('super-admin-panel')).toBeInTheDocument()
    })
    expect(screen.getByRole('button', { name: /Platform & Tenants/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Cross-Tenant Analytics/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /System Health/i })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /POS Billing/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Purchases & GRN/i })).not.toBeInTheDocument()
  })

  it('renders dedicated Shop Owner workspace for ROLE_SHOP_OWNER without Super Admin controls', async () => {
    localStorage.setItem('auth_token', 'fake-jwt')
    vi.mocked(authApi.getCurrentUser).mockResolvedValue({
      id: 2,
      username: 'alpha_owner',
      email: 'owner@alpha.com',
      tenantId: 'shop-alpha',
      roles: ['ROLE_SHOP_OWNER'],
      isActive: true,
      emailVerified: true,
      createdAt: '2026-01-01T00:00:00Z',
    })

    render(<App />)

    await waitFor(() => {
      expect(screen.getByTestId('shop-owner-panel')).toBeInTheDocument()
    })
    expect(screen.getByRole('button', { name: /Shop Dashboard/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /POS Billing/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Footwear Catalog/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Inventory & Stock/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Purchases & GRN/i })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Reports & Analytics/i })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Platform & Tenants/i })).not.toBeInTheDocument()
    expect(screen.queryByText(/Tenant Context Controller/i)).not.toBeInTheDocument()
  })

  it('routes ROLE_STAFF directly to POS Billing and hides owner/admin controls', async () => {
    localStorage.setItem('auth_token', 'fake-jwt')
    vi.mocked(authApi.getCurrentUser).mockResolvedValue({
      id: 3,
      username: 'cashier_1',
      email: 'staff@alpha.com',
      tenantId: 'shop-alpha',
      roles: ['ROLE_STAFF'],
      isActive: true,
      emailVerified: true,
      createdAt: '2026-01-01T00:00:00Z',
    })

    render(<App />)

    await waitFor(() => {
      expect(screen.getByTestId('pos-panel')).toBeInTheDocument()
    })
    expect(screen.queryByRole('button', { name: /Shop Dashboard/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Platform & Tenants/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Bill Designer/i })).not.toBeInTheDocument()
  })
})
