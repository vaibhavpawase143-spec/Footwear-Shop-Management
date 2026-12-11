import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import App from '@/App'
import * as authApi from '@/api/auth'
import * as healthApi from '@/api/health'
import * as tenantApi from '@/api/tenant'

vi.mock('@/api/auth', () => ({
  login: vi.fn(),
  register: vi.fn(),
  logout: vi.fn(),
  refreshToken: vi.fn(),
  getCurrentUser: vi.fn(),
  forgotPassword: vi.fn(),
  resetPassword: vi.fn(),
}))

vi.mock('@/api/tenant', () => ({
  onboardTenant: vi.fn(),
  getShopProfile: vi.fn().mockResolvedValue({ name: 'Alpha Footwear' }),
}))

vi.mock('@/api/health', () => ({
  fetchHealthStatus: vi.fn(),
}))

vi.mock('@/components/SuperAdminDashboard', () => ({
  SuperAdminDashboard: () => <div data-testid="super-admin-panel">Super Admin Workspace</div>,
}))

vi.mock('@/components/ShopOwnerDashboard', () => ({
  ShopOwnerDashboard: () => <div data-testid="shop-settings-panel">Store Administration</div>,
}))

vi.mock('@/components/ShopOverviewDashboard', () => ({
  ShopOverviewDashboard: () => <div data-testid="shop-owner-panel">Shop Overview Workspace</div>,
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
    expect(screen.queryByLabelText(/Shop \/ Workspace ID/i)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Accept Staff Invite/i })).not.toBeInTheDocument()
    expect(screen.queryByText(/Tenant Context Controller/i)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Onboard New Shop/i })).not.toBeInTheDocument()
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
    expect(screen.getByRole('button', { name: /Settings/i })).toBeInTheDocument()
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

  it('registers a new Indian footwear shop directly from the Register tab with Pan-India defaults', async () => {
    vi.mocked(tenantApi.onboardTenant).mockResolvedValue({
      accessToken: 'jwt-new',
      refreshToken: 'ref-new',
      tokenType: 'Bearer',
      expiresInMs: 900000,
      user: {
        id: 10,
        username: 'rajesh',
        email: 'rajesh@ganeshfootwear.in',
        tenantId: 'shri-ganesh-footwear',
        roles: ['ROLE_SHOP_OWNER'],
        isActive: true,
        emailVerified: true,
        createdAt: '2026-12-10T00:00:00Z',
      },
    })

    render(<App />)

    fireEvent.click(await screen.findByRole('button', { name: /^Register$/i }))

    expect(screen.queryByLabelText(/Shop \/ Workspace ID/i)).not.toBeInTheDocument()
    fireEvent.change(screen.getByPlaceholderText(/Shri Ganesh Footwear/i), {
      target: { value: 'Shri Ganesh Footwear' },
    })
    fireEvent.change(screen.getByPlaceholderText(/Rajesh Sharma/i), {
      target: { value: 'Rajesh Sharma' },
    })
    fireEvent.change(screen.getByPlaceholderText(/9822012345/i), {
      target: { value: '9822012345' },
    })
    fireEvent.change(screen.getByPlaceholderText(/Pune/i), {
      target: { value: 'Pune' },
    })
    fireEvent.change(screen.getByPlaceholderText(/Maharashtra/i), {
      target: { value: 'Maharashtra' },
    })
    fireEvent.change(screen.getByPlaceholderText(/owner@yourshop\.in/i), {
      target: { value: 'rajesh@ganeshfootwear.in' },
    })
    const pwdInputs = screen.getAllByPlaceholderText('••••••••••••')
    fireEvent.change(pwdInputs[0], { target: { value: 'Ganesh@1234' } })
    fireEvent.change(pwdInputs[1], { target: { value: 'Ganesh@1234' } })

    fireEvent.click(screen.getByRole('button', { name: /Register Shop & Start 7-Day Trial/i }))

    await waitFor(() => {
      expect(tenantApi.onboardTenant).toHaveBeenCalledWith(
        expect.objectContaining({
          shopName: 'Shri Ganesh Footwear',
          subdomain: 'shri-ganesh-footwear',
          phone: '9822012345',
          city: 'Pune',
          state: 'Maharashtra',
          country: 'India',
          currency: 'INR',
          timezone: 'Asia/Kolkata',
          ownerEmail: 'rajesh@ganeshfootwear.in',
          ownerFirstName: 'Rajesh',
          ownerLastName: 'Sharma',
        }),
        expect.anything()
      )
    })
  })

  it('does not block newly logged-in shop owner with Email Verification screen when emailVerified is false', async () => {
    localStorage.setItem('auth_token', 'fake-jwt')
    vi.mocked(authApi.getCurrentUser).mockResolvedValue({
      id: 11,
      username: 'unverified_owner',
      email: 'owner@newshop.in',
      tenantId: 'new-shop',
      roles: ['ROLE_SHOP_OWNER'],
      isActive: true,
      emailVerified: false,
    })

    render(<App />)

    await waitFor(() => {
      expect(screen.getByTestId('shop-owner-panel')).toBeInTheDocument()
    })
    expect(screen.queryByText(/Verify Your Email Address/i)).not.toBeInTheDocument()
  })
})
