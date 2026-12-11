import { useState, useEffect, useRef } from 'react'
import {
  Activity,
  ArrowLeftRight,
  BarChart3,
  Boxes,
  Coins,
  FileSpreadsheet,
  FileText,
  Globe,
  LayoutDashboard,
  Package,
  Palette,
  Receipt,
  RefreshCw,
  Settings,
  Shield,
  Store,
  TrendingUp,
  UserCircle2,
  Warehouse
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { fetchHealthStatus } from '@/api/health'
import { login, logout, getCurrentUser, forgotPassword, resetPassword } from '@/api/auth'
import { onboardTenant, getShopProfile } from '@/api/tenant'
import { extractApiErrorMessage, isBackendUnreachableError } from '@/api/client'
import { getMyLicenseStatus } from '@/api/license'
import type { HealthStatus, LicenseStatusDto, UserSummaryDto } from '@/types'
import { AuthScreen } from '@/components/auth/AuthScreen'
import { AppShell, type NavItem } from '@/components/layout/AppShell'
import { ShopOwnerDashboard } from '@/components/ShopOwnerDashboard'
import { ShopOverviewDashboard } from '@/components/ShopOverviewDashboard'
import { SuperAdminDashboard } from '@/components/SuperAdminDashboard'
import { CatalogDashboard } from '@/components/CatalogDashboard'
import { InventoryDashboard } from '@/components/InventoryDashboard'
import { PurchaseDashboard } from '@/components/purchase/PurchaseDashboard'
import { ExpensesView } from '@/components/expense/ExpensesView'
import { PosDashboard } from '@/components/pos/PosDashboard'
import { StaffDashboard } from '@/components/pos/StaffDashboard'
import { DailyClosingView } from '@/components/pos/DailyClosingView'
import { SalesHistoryView } from '@/components/pos/SalesHistoryView'
import { PublicInvoiceView } from '@/components/pos/PublicInvoiceView'
import { StaffProfileView } from '@/components/auth/StaffProfileView'
import { ReturnExchangeDashboard } from '@/components/returns/ReturnExchangeDashboard'
import { BillCustomizationDashboard } from '@/components/billing/BillCustomizationDashboard'
import { ReportsDashboard } from '@/components/reports/ReportsDashboard'
import { PlatformConsolidationView } from '@/components/reports/PlatformConsolidationView'
import { ProductImportWizard } from '@/components/import/ProductImportWizard'
import { AcceptInvitationModal } from '@/components/AcceptInvitationModal'

type AppView =
  | 'superadmin'
  | 'platform-analytics'
  | 'system-health'
  | 'shopowner'
  | 'settings'
  | 'staff-dashboard'
  | 'catalog'
  | 'inventory'
  | 'purchase'
  | 'expenses'
  | 'pos'
  | 'sales'
  | 'returns'
  | 'daily-closing'
  | 'staff-profile'
  | 'billing'
  | 'reports'
  | 'import'

export default function App() {
  const [activeTenant, setActiveTenant] = useState<string>(() => {
    return localStorage.getItem('tenant_id') || ''
  })
  const [health, setHealth] = useState<HealthStatus | null>(null)
  const [healthLoading, setHealthLoading] = useState<boolean>(false)
  const [healthError, setHealthError] = useState<string | null>(null)

  // Auth States
  const [currentUser, setCurrentUser] = useState<UserSummaryDto | null>(null)
  const [shopDisplayName, setShopDisplayName] = useState<string>('')
  const [licenseStatus, setLicenseStatus] = useState<LicenseStatusDto | null>(null)
  const [resetToken, setResetToken] = useState<string>(() => {
    const params = new URLSearchParams(window.location.search)
    if (params.get('resetToken')) return params.get('resetToken') || ''
    if (window.location.pathname.includes('reset-password') && params.get('token')) {
      return params.get('token') || ''
    }
    return ''
  })
  const [authMode, setAuthMode] = useState<'login' | 'register' | 'forgot' | 'reset'>(() => {
    const params = new URLSearchParams(window.location.search)
    if (params.get('resetToken') || (window.location.pathname.includes('reset-password') && params.get('token'))) {
      return 'reset'
    }
    return 'login'
  })
  const [authLoading, setAuthLoading] = useState<boolean>(false)
  const [slowWakeNotice, setSlowWakeNotice] = useState<boolean>(false)
  const [serverStatus, setServerStatus] = useState<'waking' | 'ready' | 'offline'>('waking')
  const [backendUnreachable, setBackendUnreachable] = useState<boolean>(false)
  const [offlineDemoMode, setOfflineDemoMode] = useState<boolean>(false)
  const [authError, setAuthError] = useState<string | null>(null)
  const [authSuccess, setAuthSuccess] = useState<string | null>(null)
  const authAbortRef = useRef<AbortController | null>(null)

  // Navigation View State
  const [view, setView] = useState<AppView>('shopowner')
  const [shopOwnerTab, setShopOwnerTab] = useState<'profile' | 'license'>('profile')
  const [inspectedTenant, setInspectedTenant] = useState<string | null>(null)
  const [showAcceptInviteModal, setShowAcceptInviteModal] = useState<boolean>(() => {
    const params = new URLSearchParams(window.location.search)
    return !!params.get('inviteToken')
  })
  const [inviteTokenParam] = useState<string>(() => {
    const params = new URLSearchParams(window.location.search)
    return params.get('inviteToken') || ''
  })
  const [publicInvoiceToken, setPublicInvoiceToken] = useState<string | null>(() => {
    const params = new URLSearchParams(window.location.search)
    return params.get('invoice')
  })

  // Form Fields
  const [username, setUsername] = useState<string>('')
  const [password, setPassword] = useState<string>('')
  const [confirmPassword, setConfirmPassword] = useState<string>('')
  const [email, setEmail] = useState<string>('')
  const [shopName, setShopName] = useState<string>('')
  const [ownerName, setOwnerName] = useState<string>('')
  const [phone, setPhone] = useState<string>('')
  const [city, setCity] = useState<string>('')
  const [stateName, setStateName] = useState<string>('')
  const [gstin, setGstin] = useState<string>('')

  const isSuperAdmin = currentUser?.roles.includes('ROLE_SUPER_ADMIN') ?? false
  const isShopOwner = currentUser?.roles.includes('ROLE_SHOP_OWNER') ?? false

  const checkStatus = async (tenantToTest?: string) => {
    setHealthLoading(true)
    setHealthError(null)
    try {
      const data = await fetchHealthStatus(tenantToTest || activeTenant)
      setHealth(data)
    } catch (err: unknown) {
      setHealthError(
        err instanceof Error
          ? err.message
          : 'Failed to reach backend API. Make sure the backend server is running.'
      )
    } finally {
      setHealthLoading(false)
    }
  }

  const routeForUser = (user: UserSummaryDto) => {
    if (user.roles.includes('ROLE_SUPER_ADMIN')) {
      setView('superadmin')
    } else if (user.roles.includes('ROLE_SHOP_OWNER')) {
      setView('shopowner')
    } else {
      setView('pos')
    }
  }

  const syncUserSession = (user: UserSummaryDto) => {
    setCurrentUser(user)
    if (user.tenantId && !user.roles.includes('ROLE_SUPER_ADMIN')) {
      localStorage.setItem('tenant_id', user.tenantId)
      setActiveTenant(user.tenantId)
      getMyLicenseStatus()
        .then(setLicenseStatus)
        .catch(() => setLicenseStatus(null))
      if (typeof getShopProfile === 'function') {
        getShopProfile()
          .then((profile) => setShopDisplayName(profile?.name || ''))
          .catch(() => setShopDisplayName(''))
      }
    } else {
      setLicenseStatus(null)
      setShopDisplayName('')
    }
    routeForUser(user)
  }

  useEffect(() => {
    const token = localStorage.getItem('auth_token')
    if (!token) {
      setCurrentUser(null)
      setServerStatus('waking')
      fetchHealthStatus(activeTenant || undefined)
        .then(() => setServerStatus('ready'))
        .catch(() => setServerStatus('offline'))
      return
    }
    setServerStatus('ready')
    getCurrentUser()
      .then((user) => syncUserSession(user))
      .catch(() => setCurrentUser(null))
  }, [])

  const handleTenantInputChange = (tenantId: string) => {
    setActiveTenant(tenantId)
    if (tenantId.trim()) {
      localStorage.setItem('tenant_id', tenantId.trim())
    }
  }

  const handleCancelAuth = () => {
    authAbortRef.current?.abort()
    authAbortRef.current = null
    setAuthLoading(false)
    setSlowWakeNotice(false)
    setAuthError('Request cancelled. You can retry whenever ready.')
  }

  const handleEnterOfflineDemo = () => {
    setBackendUnreachable(false)
    setAuthError(null)
    setOfflineDemoMode(true)
    const demoUser: UserSummaryDto = {
      id: 0,
      tenantId: 'demo-offline-shop',
      username: 'demo_owner',
      email: email.trim() || 'owner@demo-footwear.local',
      isActive: true,
      emailVerified: true,
      roles: ['ROLE_SHOP_OWNER'],
    }
    setCurrentUser(demoUser)
    setActiveTenant(demoUser.tenantId)
    setView('shopowner')
  }

  const handleAuthSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    authAbortRef.current?.abort()
    const controller = new AbortController()
    authAbortRef.current = controller

    setAuthLoading(true)
    setSlowWakeNotice(false)
    setBackendUnreachable(false)
    setAuthError(null)
    setAuthSuccess(null)
    const slowTimer = window.setTimeout(() => setSlowWakeNotice(true), 3500)
    const explicitTenant = activeTenant.trim()

    const validateStrongPassword = (pwd: string) => {
      if (pwd.length < 8) {
        throw new Error('Password must be at least 8 characters long')
      }
      if (!/[A-Z]/.test(pwd)) {
        throw new Error('Password must contain at least one uppercase letter (A-Z)')
      }
      if (!/[a-z]/.test(pwd)) {
        throw new Error('Password must contain at least one lowercase letter (a-z)')
      }
      if (!/[0-9]/.test(pwd)) {
        throw new Error('Password must contain at least one number (0-9)')
      }
      if (!/[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]/.test(pwd)) {
        throw new Error('Password must contain at least one special character (!@#$%^&* etc.)')
      }
      if (pwd !== confirmPassword) {
        throw new Error('Passwords do not match')
      }
    }

    const withColdStartRetry = async <T,>(fn: () => Promise<T>): Promise<T> => {
      try {
        return await fn()
      } catch (err: unknown) {
        if (!isBackendUnreachableError(err) || controller.signal.aborted) {
          throw err
        }
        setSlowWakeNotice(true)
        await new Promise((resolve) => window.setTimeout(resolve, 2500))
        if (controller.signal.aborted) {
          throw err
        }
        return await fn()
      }
    }

    try {
      if (authMode === 'login') {
        const res = await withColdStartRetry(() =>
          login(
            {
              usernameOrEmail: username.trim(),
              password,
              tenantId: explicitTenant || undefined,
            },
            controller.signal
          )
        )
        setServerStatus('ready')
        setOfflineDemoMode(false)
        syncUserSession(res.user)
        setAuthSuccess(`Logged in as ${res.user.username}`)
      } else if (authMode === 'register') {
        const trimmedShop = shopName.trim()
        const trimmedOwner = ownerName.trim()
        const trimmedCity = city.trim()
        const trimmedState = stateName.trim()
        const trimmedEmail = email.trim()
        if (trimmedShop.length < 2) {
          throw new Error('Shop Name must be at least 2 characters')
        }
        if (trimmedOwner.length < 2) {
          throw new Error('Owner Full Name is required')
        }
        const rawDigits = phone.replace(/\D/g, '')
        const indianPhone = rawDigits.length === 12 && rawDigits.startsWith('91') ? rawDigits.slice(2) : rawDigits
        if (!/^[6-9]\d{9}$/.test(indianPhone)) {
          throw new Error('Please enter a valid 10-digit Indian mobile number')
        }
        if (!trimmedCity || !trimmedState) {
          throw new Error('City and State are required')
        }
        if (!trimmedEmail) {
          throw new Error('Email Address is required')
        }
        const trimmedGstin = gstin.trim().toUpperCase()
        if (trimmedGstin && !/^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$/.test(trimmedGstin)) {
          throw new Error('GSTIN must be a valid 15-character Indian GSTIN (e.g. 27AAAPL1234C1ZV)')
        }
        validateStrongPassword(password)

        const nameParts = trimmedOwner.split(/\s+/)
        const ownerFirstName = nameParts[0]
        const ownerLastName = nameParts.slice(1).join(' ')
        const RESERVED_SLUGS = new Set(['admin', 'api', 'auth', 'platform', 'public', 'www', 'app', 'system', 'support'])
        let baseSlug = trimmedShop
          .toLowerCase()
          .replace(/[^a-z0-9]+/g, '-')
          .replace(/^-+|-+$/g, '')
          .slice(0, 52)
        if (baseSlug.length < 3) {
          baseSlug = `shop-${Math.random().toString(36).slice(2, 6)}`
        }
        if (RESERVED_SLUGS.has(baseSlug)) {
          baseSlug = `${baseSlug}-shop`
        }
        const localEmailPart = (trimmedEmail.split('@')[0] || 'owner').replace(/[^a-zA-Z0-9_]/g, '_')
        const ownerUsername = localEmailPart.length >= 3 ? localEmailPart.slice(0, 45) : `owner_${localEmailPart}`

        const buildPayload = (slug: string) => ({
          shopName: trimmedShop,
          subdomain: slug,
          phone: indianPhone,
          email: trimmedEmail,
          city: trimmedCity,
          state: trimmedState,
          country: 'India',
          currency: 'INR',
          timezone: 'Asia/Kolkata',
          gstin: trimmedGstin || undefined,
          ownerUsername,
          ownerEmail: trimmedEmail,
          ownerPassword: password,
          ownerFirstName,
          ownerLastName: ownerLastName || undefined,
        })

        let res
        try {
          res = await withColdStartRetry(() => onboardTenant(buildPayload(baseSlug), controller.signal))
        } catch (onboardErr: unknown) {
          const msg = extractApiErrorMessage(onboardErr, '').toLowerCase()
          if (msg.includes('subdomain') || msg.includes('shop identifier')) {
            const retrySlug = `${baseSlug.slice(0, 46)}-${Math.random().toString(36).slice(2, 6)}`
            res = await withColdStartRetry(() => onboardTenant(buildPayload(retrySlug), controller.signal))
          } else {
            throw onboardErr
          }
        }
        setServerStatus('ready')
        setOfflineDemoMode(false)
        syncUserSession(res.user)
        setShopName('')
        setOwnerName('')
        setPhone('')
        setCity('')
        setStateName('')
        setGstin('')
        setAuthSuccess(`Shop "${trimmedShop}" registered on a 7-day free trial!`)
      } else if (authMode === 'forgot') {
        const cleanEmail = email.trim()
        if (!cleanEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(cleanEmail)) {
          throw new Error('Please enter a valid registered email address')
        }
        const msg = await forgotPassword(cleanEmail, explicitTenant || undefined)
        setAuthSuccess(msg)
      } else if (authMode === 'reset') {
        if (!resetToken.trim()) {
          throw new Error('Please enter your password reset token')
        }
        validateStrongPassword(password)
        const msg = await resetPassword(resetToken.trim(), password)
        setAuthSuccess(msg)
        setResetToken('')
        setAuthMode('login')
        if (window.location.pathname.includes('reset-password') || window.location.search.includes('token=')) {
          window.history.replaceState({}, '', '/')
        }
      }
      setUsername('')
      setPassword('')
      setConfirmPassword('')
      setEmail('')
    } catch (err: unknown) {
      const axiosErr = err as { code?: string; name?: string }
      if (axiosErr?.code === 'ERR_CANCELED' || axiosErr?.name === 'CanceledError') {
        setAuthError('Request cancelled.')
      } else {
        if (isBackendUnreachableError(err)) {
          setBackendUnreachable(true)
        }
        setAuthError(extractApiErrorMessage(err, 'Authentication failed'))
      }
    } finally {
      window.clearTimeout(slowTimer)
      authAbortRef.current = null
      setAuthLoading(false)
      setSlowWakeNotice(false)
    }
  }

  const handleLogout = async () => {
    setAuthLoading(true)
    try {
      if (!offlineDemoMode) {
        await logout()
      }
      setOfflineDemoMode(false)
      setCurrentUser(null)
      setInspectedTenant(null)
      setAuthError(null)
      setAuthSuccess('Signed out successfully.')
    } finally {
      setAuthLoading(false)
    }
  }

  const handleInspectTenant = (tenantId: string) => {
    localStorage.setItem('tenant_id', tenantId)
    setActiveTenant(tenantId)
    setInspectedTenant(tenantId)
    setView('shopowner')
  }

  const handleExitInspect = () => {
    const adminTenant = currentUser?.tenantId || 'platform'
    localStorage.setItem('tenant_id', adminTenant)
    setActiveTenant(adminTenant)
    setInspectedTenant(null)
    setView('superadmin')
  }

  if (publicInvoiceToken) {
    return (
      <PublicInvoiceView
        token={publicInvoiceToken}
        onBackToApp={() => {
          const url = new URL(window.location.href)
          url.searchParams.delete('invoice')
          window.history.replaceState({}, '', url.pathname)
          setPublicInvoiceToken(null)
        }}
      />
    )
  }

  if (!currentUser) {
    return (
      <>
        <AuthScreen
          activeTenant={activeTenant}
          onTenantChange={handleTenantInputChange}
          authMode={authMode}
          onAuthModeChange={(mode) => {
            setAuthMode(mode)
            setAuthError(null)
            setAuthSuccess(null)
          }}
          username={username}
          onUsernameChange={setUsername}
          password={password}
          onPasswordChange={setPassword}
          confirmPassword={confirmPassword}
          onConfirmPasswordChange={setConfirmPassword}
          email={email}
          onEmailChange={setEmail}
          shopName={shopName}
          onShopNameChange={setShopName}
          ownerName={ownerName}
          onOwnerNameChange={setOwnerName}
          phone={phone}
          onPhoneChange={setPhone}
          city={city}
          onCityChange={setCity}
          state={stateName}
          onStateChange={setStateName}
          gstin={gstin}
          onGstinChange={setGstin}
          resetToken={resetToken}
          onResetTokenChange={setResetToken}
          authLoading={authLoading}
          slowWakeNotice={slowWakeNotice}
          serverStatus={serverStatus}
          onCancelRequest={handleCancelAuth}
          backendUnreachable={backendUnreachable}
          onEnterOfflineDemo={handleEnterOfflineDemo}
          authError={authError}
          authSuccess={authSuccess}
          onSubmit={handleAuthSubmit}
          onOpenAcceptInvite={() => setShowAcceptInviteModal(true)}
        />

        {showAcceptInviteModal && (
          <AcceptInvitationModal
            initialToken={inviteTokenParam}
            onSuccess={(res) => {
              setShowAcceptInviteModal(false)
              syncUserSession(res.user)
            }}
            onCancel={() => setShowAcceptInviteModal(false)}
          />
        )}
      </>
    )
  }

  // Role-based Navigation Items
  const superAdminNavItems: NavItem[] = [
    {
      id: 'superadmin',
      label: 'Platform & Tenants',
      group: 'Platform Administration',
      icon: <Shield className="w-4 h-4" />,
    },
    {
      id: 'platform-analytics',
      label: 'Cross-Tenant Analytics',
      group: 'Platform Administration',
      icon: <Globe className="w-4 h-4" />,
    },
    {
      id: 'system-health',
      label: 'System Health',
      group: 'Infrastructure',
      icon: <Activity className="w-4 h-4" />,
    },
  ]

  const staffNavItems: NavItem[] = [
    {
      id: 'staff-dashboard',
      label: 'Staff Dashboard',
      group: 'Counter Workspace',
      icon: <LayoutDashboard className="w-4 h-4" />,
    },
    {
      id: 'pos',
      label: 'POS Billing',
      group: 'Counter Workspace',
      icon: <Receipt className="w-4 h-4" />,
    },
    {
      id: 'catalog',
      label: 'Product Search & Stock',
      group: 'Counter Workspace',
      icon: <Boxes className="w-4 h-4" />,
    },
    {
      id: 'sales',
      label: 'Sales History',
      group: 'Counter Workspace',
      icon: <FileText className="w-4 h-4" />,
    },
    {
      id: 'returns',
      label: 'Returns & Exchanges',
      group: 'Counter Workspace',
      icon: <ArrowLeftRight className="w-4 h-4" />,
    },
    {
      id: 'daily-closing',
      label: 'Daily Closing',
      group: 'Shift & Account',
      icon: <Coins className="w-4 h-4" />,
    },
    {
      id: 'staff-profile',
      label: 'My Profile',
      group: 'Shift & Account',
      icon: <UserCircle2 className="w-4 h-4" />,
    },
  ]

  const shopNavItems: NavItem[] = [
    ...(isShopOwner
      ? [
          {
            id: 'shopowner',
            label: 'Shop Dashboard',
            group: 'Store Management',
            icon: <Store className="w-4 h-4" />,
          },
        ]
      : []),
    {
      id: 'pos',
      label: 'POS Billing',
      group: 'Operations',
      icon: <Receipt className="w-4 h-4" />,
    },
    {
      id: 'sales',
      label: 'Sales & Receipts',
      group: 'Operations',
      icon: <FileText className="w-4 h-4" />,
    },
    {
      id: 'returns',
      label: 'Returns & Exchanges',
      group: 'Operations',
      icon: <ArrowLeftRight className="w-4 h-4" />,
    },
    {
      id: 'catalog',
      label: 'Footwear Catalog',
      group: 'Catalog & Stock',
      icon: <Boxes className="w-4 h-4" />,
    },
    {
      id: 'inventory',
      label: 'Inventory & Stock',
      group: 'Catalog & Stock',
      icon: <Warehouse className="w-4 h-4" />,
    },
    {
      id: 'purchase',
      label: 'Purchases & GRN',
      group: 'Catalog & Stock',
      icon: <Package className="w-4 h-4" />,
    },
    {
      id: 'expenses',
      label: 'Expenses',
      group: 'Catalog & Stock',
      icon: <TrendingUp className="w-4 h-4" />,
    },
    {
      id: 'reports',
      label: 'Reports & Analytics',
      group: 'Insights & Tools',
      icon: <BarChart3 className="w-4 h-4" />,
    },
    ...(isShopOwner
      ? [
          {
            id: 'billing',
            label: 'Bill Designer',
            group: 'Insights & Tools',
            icon: <Palette className="w-4 h-4" />,
          },
          {
            id: 'import',
            label: 'Excel Import',
            group: 'Insights & Tools',
            icon: <FileSpreadsheet className="w-4 h-4" />,
          },
          {
            id: 'settings',
            label: 'Settings',
            group: 'Insights & Tools',
            icon: <Settings className="w-4 h-4" />,
          },
        ]
      : []),
  ]

  const navItems =
    isSuperAdmin && !inspectedTenant
      ? superAdminNavItems
      : isShopOwner || inspectedTenant
      ? shopNavItems
      : staffNavItems
  const allowedIds = new Set(navItems.map((n) => n.id))
  const safeView = (allowedIds.has(view) ? view : navItems[0]?.id || 'pos') as AppView

  const roleLabel = isSuperAdmin ? 'Super Admin' : isShopOwner ? 'Shop Owner' : 'Staff'

  return (
    <AppShell
      title="FootwearSaaS"
      subtitle={isSuperAdmin ? 'Platform Console' : 'Store Workspace'}
      roleLabel={roleLabel}
      isSuperAdmin={isSuperAdmin}
      shopId={currentUser.tenantId || activeTenant}
      shopName={shopDisplayName || currentUser.tenantId || activeTenant}
      username={currentUser.username}
      ownerName={[currentUser.firstName, currentUser.lastName].filter(Boolean).join(' ') || currentUser.username}
      navItems={navItems}
      activeView={safeView}
      onSelectView={(id) => {
        if (id === 'settings') setShopOwnerTab('profile')
        setView(id as AppView)
      }}
      onLogout={handleLogout}
      authLoading={authLoading}
      inspectedTenant={inspectedTenant}
      onExitInspect={handleExitInspect}
    >
      {/* Super Admin Views */}
      {isSuperAdmin && !inspectedTenant && safeView === 'superadmin' && (
        <SuperAdminDashboard onInspectTenant={handleInspectTenant} />
      )}

      {isSuperAdmin && !inspectedTenant && safeView === 'platform-analytics' && (
        <PlatformConsolidationView lang="en" />
      )}

      {isSuperAdmin && !inspectedTenant && safeView === 'system-health' && (
        <Card>
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-lg flex items-center gap-2">
                <LayoutDashboard className="w-5 h-5 text-indigo-600" />
                System &amp; API Health
              </CardTitle>
              <CardDescription>Live backend connectivity and active Spring profile.</CardDescription>
            </div>
            <Button size="sm" variant="outline" onClick={() => checkStatus()} disabled={healthLoading} className="gap-1.5">
              <RefreshCw className={`w-3.5 h-3.5 ${healthLoading ? 'animate-spin' : ''}`} />
              Check Health
            </Button>
          </CardHeader>
          <CardContent>
            {healthError ? (
              <div className="p-3 rounded-lg bg-amber-50 border border-amber-200 text-xs text-amber-800">
                {healthError}
              </div>
            ) : health ? (
              <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-xs flex items-center justify-between">
                <span className="font-semibold text-emerald-800">
                  Status: {health.status} ({health.profile})
                </span>
                <span className="font-mono text-indigo-700">{health.currentTenant}</span>
              </div>
            ) : (
              <p className="text-xs text-slate-500">Click &quot;Check Health&quot; to query `/api/v1/health`.</p>
            )}
          </CardContent>
        </Card>
      )}

      {/* Shop Owner / Staff (or Inspected Shop) Views */}
      {(!isSuperAdmin || inspectedTenant) && (
        <>
          {offlineDemoMode && (
            <div className="p-3 rounded-xl border bg-amber-50 border-amber-300 text-amber-900 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-2">
              <div>
                <span className="font-bold">Offline Demo Mode</span>
                <span className="ml-2 text-[11px]">
                  Backend server was unreachable; showing workspace preview. Live database saves require backend connectivity.
                </span>
              </div>
              <Button size="sm" variant="outline" onClick={handleLogout} className="h-7 text-xs bg-white shrink-0">
                Exit Demo &amp; Sign In
              </Button>
            </div>
          )}
          {!inspectedTenant &&
            licenseStatus &&
            ['TRIAL_ACTIVE', 'GRACE_PERIOD', 'EXPIRED', 'SUSPENDED', 'REVOKED'].includes(licenseStatus.licenseStatus) && (
              <div
                className={`p-3 rounded-xl border text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-2 ${
                  licenseStatus.licenseStatus === 'TRIAL_ACTIVE'
                    ? 'bg-indigo-50/90 border-indigo-200 text-indigo-900'
                    : 'bg-amber-50 border-amber-300 text-amber-900'
                }`}
              >
                <div>
                  <span className="font-bold">
                    {licenseStatus.licenseStatus === 'TRIAL_ACTIVE'
                      ? `7-Day Free Trial — ${licenseStatus.remainingDays ?? 7} day(s) remaining`
                      : `Subscription Status: ${licenseStatus.licenseStatus.replace('_', ' ')}`}
                  </span>
                  <span className="ml-2 text-[11px] opacity-85">
                    {licenseStatus.licenseStatus === 'TRIAL_ACTIVE'
                      ? 'All store operations are unlocked during your trial. Activate a license key before expiry.'
                      : 'Please activate a valid license key in Store Administration to keep full access.'}
                  </span>
                </div>
                {isShopOwner && (
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setShopOwnerTab('license')
                      setView('settings')
                    }}
                    className="h-7 text-xs bg-white shrink-0"
                  >
                    Activate License Key
                  </Button>
                )}
              </div>
            )}
          {safeView === 'shopowner' && (
            <ShopOverviewDashboard
              shopId={currentUser.tenantId || activeTenant}
              licenseStatus={licenseStatus}
              onNavigate={(target, tab) => {
                if (tab) setShopOwnerTab(tab)
                setView(target)
              }}
            />
          )}
          {safeView === 'settings' && (
            <ShopOwnerDashboard
              initialTab={shopOwnerTab}
              onLicenseActivated={() => {
                getMyLicenseStatus().then(setLicenseStatus).catch(() => {})
              }}
            />
          )}
          {safeView === 'staff-dashboard' && (
            <StaffDashboard
              currentUser={currentUser}
              onNavigate={(target) => setView(target)}
            />
          )}
          {safeView === 'daily-closing' && <DailyClosingView />}
          {safeView === 'staff-profile' && (
            <StaffProfileView user={currentUser} onLogout={handleLogout} />
          )}
          {safeView === 'catalog' && <CatalogDashboard />}
          {safeView === 'inventory' && <InventoryDashboard />}
          {safeView === 'purchase' && <PurchaseDashboard />}
          {safeView === 'expenses' && <ExpensesView />}
          {safeView === 'pos' && (
            <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px]">
              <PosDashboard onNavigate={(target) => setView(target as AppView)} />
            </div>
          )}
          {safeView === 'sales' && (
            <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px]">
              <SalesHistoryView />
            </div>
          )}
          {safeView === 'returns' && (
            <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px]">
              <ReturnExchangeDashboard />
            </div>
          )}
          {safeView === 'billing' && (
            <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px] p-6">
              <BillCustomizationDashboard />
            </div>
          )}
          {safeView === 'reports' && <ReportsDashboard currentUser={currentUser} />}
          {safeView === 'import' && <ProductImportWizard />}
        </>
      )}
    </AppShell>
  )
}
