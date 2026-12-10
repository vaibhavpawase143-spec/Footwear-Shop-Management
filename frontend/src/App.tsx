import { useState, useEffect } from 'react'
import { 
  Building2, 
  Database, 
  RefreshCw, 
  Users, 
  Store, 
  ShoppingBag, 
  KeyRound, 
  LogOut, 
  UserCheck,
  PlusCircle,
  LayoutDashboard,
  Boxes,
  Warehouse,
  Receipt,
  FileText,
  ArrowLeftRight,
  Palette,
  Eye,
  EyeOff,
  Package,
  TrendingUp
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { fetchHealthStatus } from '@/api/health'
import { login, register, logout, refreshToken, getCurrentUser, forgotPassword } from '@/api/auth'
import { SuperAdminDashboard } from '@/components/SuperAdminDashboard'
import { ShopOwnerDashboard } from '@/components/ShopOwnerDashboard'
import { TenantOnboardingModal } from '@/components/TenantOnboardingModal'
import { CatalogDashboard } from '@/components/CatalogDashboard'
import { InventoryDashboard } from '@/components/InventoryDashboard'
import { PurchaseDashboard } from '@/components/purchase/PurchaseDashboard'
import { ExpensesView } from '@/components/expense/ExpensesView'
import { PosDashboard } from '@/components/pos/PosDashboard'
import { SalesHistoryView } from '@/components/pos/SalesHistoryView'
import { PublicInvoiceView } from '@/components/pos/PublicInvoiceView'
import { ReturnExchangeDashboard } from '@/components/returns/ReturnExchangeDashboard'
import { BillCustomizationDashboard } from '@/components/billing/BillCustomizationDashboard'
import { ReportsDashboard } from '@/components/reports/ReportsDashboard'
import { ProductImportWizard } from '@/components/import/ProductImportWizard'
import { EmailVerificationScreen } from '@/components/EmailVerificationScreen'
import { AcceptInvitationModal } from '@/components/AcceptInvitationModal'
import type { HealthStatus, UserSummaryDto } from '@/types'

export default function App() {
  const [activeTenant, setActiveTenant] = useState<string>(() => {
    return localStorage.getItem('tenant_id') || import.meta.env.VITE_DEFAULT_TENANT_ID || 'tenant-demo'
  })
  const [inputTenant, setInputTenant] = useState<string>(activeTenant)
  const [health, setHealth] = useState<HealthStatus | null>(null)
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)

  // Auth States
  const [currentUser, setCurrentUser] = useState<UserSummaryDto | null>(null)
  const [authMode, setAuthMode] = useState<'login' | 'register' | 'forgot'>('login')
  const [authLoading, setAuthLoading] = useState<boolean>(false)
  const [authError, setAuthError] = useState<string | null>(null)
  const [authSuccess, setAuthSuccess] = useState<string | null>(null)

  // Navigation View State
  const [view, setView] = useState<'overview' | 'superadmin' | 'shopowner' | 'catalog' | 'inventory' | 'purchase' | 'expenses' | 'pos' | 'sales' | 'returns' | 'billing' | 'reports' | 'import'>('overview')
  const [showOnboardingModal, setShowOnboardingModal] = useState<boolean>(false)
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
  const [showPassword, setShowPassword] = useState<boolean>(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState<boolean>(false)
  const [email, setEmail] = useState<string>('')
  const [role, setRole] = useState<string>('ROLE_SHOP_OWNER')

  const isSuperAdmin = currentUser?.roles.includes('ROLE_SUPER_ADMIN') ?? false
  const isShopOwner = currentUser?.roles.includes('ROLE_SHOP_OWNER') ?? false

  const checkStatus = async (tenantToTest?: string) => {
    setLoading(true)
    setError(null)
    try {
      const data = await fetchHealthStatus(tenantToTest || activeTenant)
      setHealth(data)
    } catch (err: unknown) {
      if (err instanceof Error) {
        setError(err.message)
      } else {
        setError('Failed to reach backend API. Make sure the Spring Boot server is running on port 8080.')
      }
    } finally {
      setLoading(false)
    }
  }

  const checkCurrentUser = async () => {
    const token = localStorage.getItem('auth_token')
    if (!token) {
      setCurrentUser(null)
      return
    }
    try {
      const user = await getCurrentUser()
      setCurrentUser(user)
    } catch {
      setCurrentUser(null)
    }
  }

  useEffect(() => {
    checkStatus()
    checkCurrentUser()
  }, [activeTenant])

  const handleTenantSwitch = (e: React.FormEvent) => {
    e.preventDefault()
    if (!inputTenant.trim()) return
    const sanitized = inputTenant.trim()
    localStorage.setItem('tenant_id', sanitized)
    setActiveTenant(sanitized)
  }

  const handleAuthSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setAuthLoading(true)
    setAuthError(null)
    setAuthSuccess(null)

    try {
      if (authMode === 'login') {
        const res = await login({
          usernameOrEmail: username,
          password: password,
          tenantId: activeTenant,
        })
        setCurrentUser(res.user)
        setAuthSuccess(`Logged in as ${res.user.username}`)
        if (res.user.roles.includes('ROLE_SUPER_ADMIN')) {
          setView('superadmin')
        } else if (res.user.roles.includes('ROLE_SHOP_OWNER')) {
          setView('shopowner')
        }
      } else if (authMode === 'register') {
        // Frontend Password Complexity Validation
        if (password.length < 8) {
          throw new Error('Password must be at least 8 characters long')
        }
        if (!/[A-Z]/.test(password)) {
          throw new Error('Password must contain at least one uppercase letter (A-Z)')
        }
        if (!/[a-z]/.test(password)) {
          throw new Error('Password must contain at least one lowercase letter (a-z)')
        }
        if (!/[0-9]/.test(password)) {
          throw new Error('Password must contain at least one number (0-9)')
        }
        if (!/[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]/.test(password)) {
          throw new Error('Password must contain at least one special character (!@#$%^&* etc.)')
        }
        if (password !== confirmPassword) {
          throw new Error('Passwords do not match')
        }

        const res = await register({
          tenantId: activeTenant,
          username: username,
          email: email,
          password: password,
          role: role,
        })
        setCurrentUser(res.user)
        setAuthSuccess(`Registered & logged in as ${res.user.username}`)
        if (res.user.roles.includes('ROLE_SHOP_OWNER')) {
          setView('shopowner')
        }
      } else if (authMode === 'forgot') {
        if (!email.trim()) {
          throw new Error('Please enter your registered email address')
        }
        const msg = await forgotPassword(email.trim(), activeTenant)
        setAuthSuccess(msg)
      }
      setUsername('')
      setPassword('')
      setConfirmPassword('')
      setEmail('')
    } catch (err: any) {
      setAuthError(err.response?.data?.message || err.message || 'Authentication failed')
    } finally {
      setAuthLoading(false)
    }
  }

  const handleLogout = async () => {
    setAuthLoading(true)
    try {
      await logout()
      setCurrentUser(null)
      setView('overview')
      setAuthSuccess('Logged out successfully. Refresh token revoked.')
    } finally {
      setAuthLoading(false)
    }
  }

  const handleRefreshToken = async () => {
    setAuthLoading(true)
    setAuthError(null)
    try {
      const res = await refreshToken()
      setCurrentUser(res.user)
      setAuthSuccess('Access & Refresh tokens rotated successfully!')
    } catch (err: any) {
      setAuthError(err.response?.data?.message || err.message || 'Token rotation failed')
    } finally {
      setAuthLoading(false)
    }
  }

  const handleInspectTenant = (tenantId: string) => {
    localStorage.setItem('tenant_id', tenantId)
    setActiveTenant(tenantId)
    setInputTenant(tenantId)
    setView('shopowner')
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

  // C3: Unverified User Access Policy - Email Verification Required View
  if (currentUser && !currentUser.emailVerified && !isSuperAdmin) {
    return (
      <EmailVerificationScreen
        user={currentUser}
        onVerificationSuccess={(updatedUser) => {
          setCurrentUser(updatedUser)
          setAuthSuccess('Email verified successfully! You now have full access to business features.')
          if (updatedUser.roles.includes('ROLE_SHOP_OWNER')) {
            setView('shopowner')
          } else {
            setView('overview')
          }
        }}
        onLogout={() => {
          setCurrentUser(null)
          setView('overview')
          setAuthSuccess('You have been logged out.')
        }}
      />
    )
  }

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col text-slate-800">
      {/* Top Navigation */}
      <header className="border-b border-slate-200 bg-white sticky top-0 z-30 shadow-xs">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="h-10 w-10 rounded-xl bg-indigo-600 flex items-center justify-center text-white shadow-sm font-bold">
              <ShoppingBag className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-lg font-bold text-slate-900 leading-tight">FootwearSaaS</h1>
              <p className="text-xs text-slate-500 font-medium">Multi-Tenant Footwear Shop Management</p>
            </div>
          </div>

          <div className="flex items-center gap-2 sm:gap-3">
            <Button
              size="sm"
              variant="outline"
              onClick={() => setShowAcceptInviteModal(true)}
              className="gap-1 text-xs border-slate-200 text-slate-700 hover:bg-slate-50"
            >
              <UserCheck className="w-3.5 h-3.5" />
              Accept Staff Invite
            </Button>

            <Button
              size="sm"
              variant="outline"
              onClick={() => setShowOnboardingModal(true)}
              className="gap-1 text-xs border-indigo-200 text-indigo-700 hover:bg-indigo-50"
            >
              <PlusCircle className="w-3.5 h-3.5" />
              Onboard New Shop
            </Button>

            <div className="hidden sm:flex items-center gap-2 bg-slate-100 rounded-lg px-3 py-1.5 border border-slate-200">
              <Store className="w-4 h-4 text-slate-500" />
              <span className="text-xs text-slate-500">Active Tenant:</span>
              <span className="text-xs font-semibold text-indigo-700 font-mono">{activeTenant}</span>
            </div>

            <Badge variant="success" className="gap-1.5">
              <span className="h-1.5 w-1.5 rounded-full bg-emerald-600"></span>
              Phase 9 Complete
            </Badge>

            {currentUser && (
              <Button
                size="sm"
                variant="outline"
                onClick={handleLogout}
                disabled={authLoading}
                className="gap-1 text-xs border-rose-200 text-rose-700 hover:bg-rose-50"
              >
                <LogOut className="w-3.5 h-3.5" />
                Sign Out
              </Button>
            )}
          </div>
        </div>

        {/* View Switcher Tabs */}
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex gap-1 border-t border-slate-100 text-xs font-semibold pt-1">
          <button
            onClick={() => setView('overview')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors ${
              view === 'overview' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            Overview &amp; Auth
          </button>

          {(isSuperAdmin || !currentUser) && (
            <button
              onClick={() => setView('superadmin')}
              className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
                view === 'superadmin' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
              }`}
            >
              <LayoutDashboard className="w-3.5 h-3.5" />
              Super Admin Dashboard
            </button>
          )}

          {(isShopOwner || isSuperAdmin || !currentUser) && (
            <button
              onClick={() => setView('shopowner')}
              className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
                view === 'shopowner' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
              }`}
            >
              <Store className="w-3.5 h-3.5" />
              Shop Owner Portal
            </button>
          )}

          <button
            onClick={() => setView('catalog')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'catalog' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Boxes className="w-3.5 h-3.5" />
            Footwear Catalog
          </button>

          <button
            onClick={() => setView('inventory')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'inventory' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Warehouse className="w-3.5 h-3.5" />
            Inventory &amp; Stock
          </button>

          <button
            onClick={() => setView('purchase')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'purchase' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Package className="w-3.5 h-3.5" />
            Purchases &amp; GRN
          </button>

          <button
            onClick={() => setView('expenses')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'expenses' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <TrendingUp className="w-3.5 h-3.5" />
            Expenses
          </button>

          <button
            onClick={() => setView('pos')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'pos' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Receipt className="w-3.5 h-3.5" />
            POS Billing
          </button>

          <button
            onClick={() => setView('sales')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'sales' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <FileText className="w-3.5 h-3.5" />
            Sales &amp; Receipts
          </button>

          <button
            onClick={() => setView('returns')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'returns' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <ArrowLeftRight className="w-3.5 h-3.5" />
            Returns &amp; Exchanges
          </button>

          <button
            onClick={() => setView('billing')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'billing' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Palette className="w-3.5 h-3.5" />
            Bill Designer
          </button>

          <button
            onClick={() => setView('reports')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'reports' ? 'border-indigo-600 text-indigo-700 font-bold' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <LayoutDashboard className="w-3.5 h-3.5 text-blue-600" />
            Reports &amp; Analytics
          </button>

          <button
            onClick={() => setView('import')}
            className={`px-4 py-2 border-b-2 cursor-pointer transition-colors flex items-center gap-1.5 ${
              view === 'import' ? 'border-indigo-600 text-indigo-700 font-bold' : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <FileText className="w-3.5 h-3.5 text-emerald-600" />
            Excel Import (Free)
          </button>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-8">
        {/* View 1: Super Admin Dashboard */}
        {view === 'superadmin' && (
          <SuperAdminDashboard onInspectTenant={handleInspectTenant} />
        )}

        {/* View 2: Shop Owner Portal */}
        {view === 'shopowner' && (
          <ShopOwnerDashboard />
        )}

        {/* View 3: Footwear Catalog & Products */}
        {view === 'catalog' && (
          <CatalogDashboard />
        )}

        {/* View 4: Inventory & Stock Management */}
        {view === 'inventory' && (
          <InventoryDashboard />
        )}

        {/* View 4B: Purchases & GRN */}
        {view === 'purchase' && (
          <PurchaseDashboard />
        )}

        {/* View 4C: Store Expenses */}
        {view === 'expenses' && (
          <ExpensesView />
        )}

        {/* View 5: Point of Sale (POS) Billing */}
        {view === 'pos' && (
          <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px]">
            <PosDashboard />
          </div>
        )}

        {/* View 6: Sales History & Receipts */}
        {view === 'sales' && (
          <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px]">
            <SalesHistoryView />
          </div>
        )}

        {/* View 7: Returns & Shoe Size Exchange Hub */}
        {view === 'returns' && (
          <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px]">
            <ReturnExchangeDashboard />
          </div>
        )}

        {/* View 8: Bill Customization & Print Template Settings */}
        {view === 'billing' && (
          <div className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden min-h-[750px] p-6">
            <BillCustomizationDashboard />
          </div>
        )}

        {/* View 9: Reports & Analytics */}
        {view === 'reports' && (
          <div className="space-y-6">
            <ReportsDashboard currentUser={currentUser} />
          </div>
        )}

        {/* View 10: Excel Product Import Free */}
        {view === 'import' && (
          <div className="space-y-6">
            <ProductImportWizard />
          </div>
        )}

        {/* View 9: Platform Overview & Live Auth Console */}
        {view === 'overview' && (
          <div className="space-y-8">
            {/* Hero Section */}
            <div className="bg-gradient-to-r from-indigo-900 via-indigo-800 to-slate-900 rounded-2xl p-8 text-white shadow-md relative overflow-hidden">
              <div className="relative z-10 max-w-3xl space-y-3">
                <Badge variant="secondary" className="bg-white/10 text-white border-white/20">
                  Phase 9 Complete: Bill Customization &amp; Production SaaS Ready
                </Badge>
                <h2 className="text-3xl font-extrabold tracking-tight sm:text-4xl">
                  Footwear SaaS Management Platform
                </h2>
                <p className="text-slate-300 text-sm sm:text-base leading-relaxed">
                  Enterprise-grade Multi-Tenant Footwear SaaS with live bill template customization, 58mm/80mm thermal receipts, A4 bilingual PDF invoices, size-based inventory, POS checkout, and shoe return/exchange workflows.
                </p>
              </div>
            </div>

            {/* Authentication & Security Cards */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {/* Card 1: Auth & Session */}
              <Card>
                <CardHeader>
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <KeyRound className="w-5 h-5 text-indigo-600" />
                      <CardTitle className="text-xl">Authentication &amp; Session</CardTitle>
                    </div>
                    {currentUser && <Badge variant="success">Authenticated</Badge>}
                  </div>
                  <CardDescription>
                    Test JWT authentication, short-lived tokens, and token rotation.
                  </CardDescription>
                </CardHeader>
                <CardContent className="space-y-4">
                  {currentUser ? (
                    <div className="space-y-4">
                      <div className="p-4 rounded-xl bg-indigo-50/70 border border-indigo-100 space-y-2">
                        <div className="flex items-center gap-2">
                          <UserCheck className="w-5 h-5 text-indigo-600" />
                          <span className="font-semibold text-slate-900">{currentUser.username}</span>
                          <span className="text-xs text-slate-500 font-mono">({currentUser.email})</span>
                        </div>
                        <div className="text-xs text-slate-600 space-y-1">
                          <div><strong className="text-slate-700">Bound Tenant:</strong> <code className="bg-indigo-100 px-1 py-0.5 rounded text-indigo-800">{currentUser.tenantId}</code></div>
                          <div>
                            <strong className="text-slate-700">Assigned Roles:</strong>{' '}
                            {currentUser.roles.map((r) => (
                              <span key={r} className="inline-block mr-1 px-2 py-0.5 text-2xs font-semibold rounded bg-indigo-200 text-indigo-900">
                                {r}
                              </span>
                            ))}
                          </div>
                        </div>
                      </div>

                      <div className="flex gap-2">
                        <Button 
                          variant="outline" 
                          size="sm" 
                          onClick={handleRefreshToken} 
                          disabled={authLoading}
                          className="gap-1.5"
                        >
                          <RefreshCw className={`w-3.5 h-3.5 ${authLoading ? 'animate-spin' : ''}`} />
                          Rotate Tokens
                        </Button>
                        <Button 
                          variant="destructive" 
                          size="sm" 
                          onClick={handleLogout} 
                          disabled={authLoading}
                          className="gap-1.5"
                        >
                          <LogOut className="w-3.5 h-3.5" />
                          Logout
                        </Button>
                      </div>
                    </div>
                  ) : (
                    <div className="space-y-4">
                      <div className="flex border-b border-slate-200 text-sm">
                        <button
                          type="button"
                          onClick={() => { setAuthMode('login'); setAuthError(null); setAuthSuccess(null); }}
                          className={`pb-2 px-3 font-semibold transition-colors cursor-pointer ${authMode === 'login' ? 'border-b-2 border-indigo-600 text-indigo-600' : 'text-slate-500'}`}
                        >
                          Login
                        </button>
                        <button
                          type="button"
                          onClick={() => { setAuthMode('register'); setAuthError(null); setAuthSuccess(null); }}
                          className={`pb-2 px-3 font-semibold transition-colors cursor-pointer ${authMode === 'register' ? 'border-b-2 border-indigo-600 text-indigo-600' : 'text-slate-500'}`}
                        >
                          Register New User
                        </button>
                        <button
                          type="button"
                          onClick={() => { setAuthMode('forgot'); setAuthError(null); setAuthSuccess(null); }}
                          className={`pb-2 px-3 font-semibold transition-colors cursor-pointer ${authMode === 'forgot' ? 'border-b-2 border-indigo-600 text-indigo-600' : 'text-slate-500'}`}
                        >
                          Forgot Password
                        </button>
                      </div>

                      <form onSubmit={handleAuthSubmit} className="space-y-3">
                        {authMode !== 'forgot' && (
                          <div>
                            <label className="block text-xs font-semibold text-slate-700 mb-1">
                              {authMode === 'login' ? 'Username or Email' : 'Username'}
                            </label>
                            <input
                              type="text"
                              required
                              value={username}
                              onChange={(e) => setUsername(e.target.value)}
                              placeholder={authMode === 'login' ? 'admin or alpha_owner' : 'john_shop'}
                              className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                            />
                          </div>
                        )}

                        {authMode === 'forgot' && (
                          <div>
                            <p className="text-xs text-slate-600 mb-2">
                              Enter your registered email address. We will generate a secure, single-use reset link.
                            </p>
                            <label className="block text-xs font-semibold text-slate-700 mb-1">Registered Email</label>
                            <input
                              type="email"
                              required
                              value={email}
                              onChange={(e) => setEmail(e.target.value)}
                              placeholder="owner@example.com"
                              className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                            />
                          </div>
                        )}

                        {authMode === 'register' && (
                          <>
                            <div>
                              <label className="block text-xs font-semibold text-slate-700 mb-1">Email</label>
                              <input
                                type="email"
                                required
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                placeholder="john@example.com"
                                className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                              />
                            </div>
                            <div>
                              <label className="block text-xs font-semibold text-slate-700 mb-1">Role</label>
                              <select
                                value={role}
                                onChange={(e) => setRole(e.target.value)}
                                className="w-full h-9 px-2 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 bg-white"
                              >
                                <option value="ROLE_SHOP_OWNER">Shop Owner (ROLE_SHOP_OWNER)</option>
                                <option value="ROLE_STAFF">Staff / Cashier (ROLE_STAFF)</option>
                              </select>
                            </div>
                          </>
                        )}

                        {authMode !== 'forgot' && (
                          <div>
                            <div className="flex items-center justify-between mb-1">
                              <label className="block text-xs font-semibold text-slate-700">Password</label>
                              {authMode === 'login' && (
                                <button
                                  type="button"
                                  onClick={() => { setAuthMode('forgot'); setAuthError(null); }}
                                  className="text-2xs text-indigo-600 hover:text-indigo-800 font-medium"
                                >
                                  Forgot Password?
                                </button>
                              )}
                            </div>
                            <div className="relative">
                              <input
                                type={showPassword ? 'text' : 'password'}
                                required
                                value={password}
                                onChange={(e) => setPassword(e.target.value)}
                                placeholder="••••••••••••"
                                className="w-full h-9 pl-3 pr-10 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                              />
                              <button
                                type="button"
                                onClick={() => setShowPassword(!showPassword)}
                                className="absolute right-2.5 top-2 text-slate-400 hover:text-slate-600"
                                aria-label="Toggle password visibility"
                              >
                                {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                              </button>
                            </div>
                          </div>
                        )}

                        {authMode === 'register' && (
                          <>
                            {/* Password Policy Guidance Checklist */}
                            <div className="p-2.5 rounded-lg bg-slate-50 border border-slate-200 text-2xs space-y-1">
                              <div className="font-semibold text-slate-700">Password Requirements:</div>
                              <div className="grid grid-cols-2 gap-1 text-slate-500">
                                <span className={password.length >= 8 ? 'text-emerald-600 font-semibold' : ''}>
                                  ✓ Min 8 characters
                                </span>
                                <span className={/[A-Z]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                                  ✓ Uppercase letter (A-Z)
                                </span>
                                <span className={/[a-z]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                                  ✓ Lowercase letter (a-z)
                                </span>
                                <span className={/[0-9]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                                  ✓ Number (0-9)
                                </span>
                                <span className={/[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                                  ✓ Special character
                                </span>
                              </div>
                            </div>

                            <div>
                              <label className="block text-xs font-semibold text-slate-700 mb-1">Confirm Password</label>
                              <div className="relative">
                                <input
                                  type={showConfirmPassword ? 'text' : 'password'}
                                  required
                                  value={confirmPassword}
                                  onChange={(e) => setConfirmPassword(e.target.value)}
                                  placeholder="••••••••••••"
                                  className={`w-full h-9 pl-3 pr-10 rounded-lg border text-sm focus:outline-none focus:ring-2 ${
                                    confirmPassword && password !== confirmPassword
                                      ? 'border-red-300 focus:ring-red-500'
                                      : 'border-slate-300 focus:ring-indigo-500'
                                  }`}
                                />
                                <button
                                  type="button"
                                  onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                                  className="absolute right-2.5 top-2 text-slate-400 hover:text-slate-600"
                                  aria-label="Toggle confirm password visibility"
                                >
                                  {showConfirmPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                                </button>
                              </div>
                              {confirmPassword && password !== confirmPassword && (
                                <p className="text-2xs text-red-500 mt-0.5">Passwords do not match</p>
                              )}
                            </div>
                          </>
                        )}

                        <Button type="submit" disabled={authLoading} className="w-full">
                          {authLoading
                            ? 'Processing...'
                            : authMode === 'login'
                            ? 'Sign In'
                            : authMode === 'register'
                            ? 'Create Account'
                            : 'Send Reset Link'}
                        </Button>
                      </form>
                    </div>
                  )}

                  {authError && (
                    <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs font-medium">
                      {authError}
                    </div>
                  )}
                  {authSuccess && (
                    <div className="p-3 bg-emerald-50 border border-emerald-200 text-emerald-800 rounded-lg text-xs font-medium">
                      {authSuccess}
                    </div>
                  )}
                </CardContent>
              </Card>

              {/* Card 2: Tenant Switcher & Health */}
              <Card>
                <CardHeader>
                  <div className="flex items-center gap-2">
                    <Building2 className="w-5 h-5 text-indigo-600" />
                    <CardTitle className="text-xl">Tenant Context Controller</CardTitle>
                  </div>
                  <CardDescription>
                    Switch request tenant header (<code className="font-mono text-indigo-600">X-Tenant-ID</code>).
                  </CardDescription>
                </CardHeader>
                <CardContent className="space-y-4">
                  <form onSubmit={handleTenantSwitch} className="space-y-3">
                    <div>
                      <label htmlFor="tenant-input" className="block text-xs font-semibold text-slate-700 mb-1">
                        Active Tenant Header
                      </label>
                      <div className="flex gap-2">
                        <input
                          id="tenant-input"
                          type="text"
                          value={inputTenant}
                          onChange={(e) => setInputTenant(e.target.value)}
                          placeholder="e.g. tenant-demo or shop-alpha"
                          className="flex-1 h-10 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                        />
                        <Button type="submit" size="default">Switch</Button>
                      </div>
                    </div>
                  </form>

                  <div className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-xs space-y-1">
                    <span className="font-semibold text-slate-700 block">Pre-configured Tenants:</span>
                    <div className="flex flex-wrap gap-2 pt-1">
                      {['tenant-demo', 'shop-alpha', 'platform'].map((t) => (
                        <button
                          key={t}
                          type="button"
                          onClick={() => { setInputTenant(t); setActiveTenant(t); localStorage.setItem('tenant_id', t); }}
                          className="px-2 py-1 bg-white hover:bg-slate-100 rounded font-mono text-indigo-700 text-xs border border-slate-200 cursor-pointer"
                        >
                          {t}
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="pt-2 border-t border-slate-100 space-y-2">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-semibold text-slate-700">Backend Health:</span>
                      <Button size="sm" variant="ghost" onClick={() => checkStatus()} disabled={loading} className="h-7 text-xs gap-1">
                        <RefreshCw className={`w-3 h-3 ${loading ? 'animate-spin' : ''}`} />
                        Refresh
                      </Button>
                    </div>
                    {error ? (
                      <p className="text-xs text-amber-700">{error}</p>
                    ) : health ? (
                      <div className="flex items-center justify-between p-2 rounded-lg bg-emerald-50 border border-emerald-200 text-xs">
                        <span className="text-emerald-800 font-medium">Status: {health.status} ({health.profile})</span>
                        <span className="font-mono font-bold text-indigo-700">{health.currentTenant}</span>
                      </div>
                    ) : null}
                  </div>
                </CardContent>
              </Card>
            </div>

            {/* Role-Based Access Control Architecture */}
            <div className="space-y-4">
              <h3 className="text-xl font-bold text-slate-900 flex items-center gap-2">
                <Users className="w-5 h-5 text-indigo-600" />
                Phase 3 RBAC &amp; Tenant Capabilities Matrix
              </h3>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <Card className="border-t-4 border-t-amber-500">
                  <CardHeader className="pb-3">
                    <Badge variant="outline" className="w-fit text-amber-700 border-amber-300 bg-amber-50">Platform Scope</Badge>
                    <CardTitle className="text-lg">Super Admin</CardTitle>
                    <CardDescription>ROLE_SUPER_ADMIN</CardDescription>
                  </CardHeader>
                  <CardContent className="text-xs text-slate-600 space-y-2">
                    <p>• Platform-wide Tenant Management Dashboard</p>
                    <p>• Activate, Suspend, and Reactivate Footwear Shops</p>
                    <p>• View platform analytics, shops count, and metrics</p>
                    <p>• Cross-tenant inspection capability</p>
                  </CardContent>
                </Card>

                <Card className="border-t-4 border-t-indigo-500">
                  <CardHeader className="pb-3">
                    <Badge variant="outline" className="w-fit text-indigo-700 border-indigo-300 bg-indigo-50">Tenant Scope</Badge>
                    <CardTitle className="text-lg">Shop Owner</CardTitle>
                    <CardDescription>ROLE_SHOP_OWNER</CardDescription>
                  </CardHeader>
                  <CardContent className="text-xs text-slate-600 space-y-2">
                    <p>• Manage Shop profile, address, currency, timezone</p>
                    <p>• Configure discounting rules &amp; stock alert thresholds</p>
                    <p>• Invite, onboard, and manage shop staff</p>
                    <p>• Enable or disable staff account access</p>
                  </CardContent>
                </Card>

                <Card className="border-t-4 border-t-emerald-500">
                  <CardHeader className="pb-3">
                    <Badge variant="outline" className="w-fit text-emerald-700 border-emerald-300 bg-emerald-50">Store Branch Scope</Badge>
                    <CardTitle className="text-lg">Store Staff / Cashier</CardTitle>
                    <CardDescription>ROLE_STAFF</CardDescription>
                  </CardHeader>
                  <CardContent className="text-xs text-slate-600 space-y-2">
                    <p>• Secure token onboarding via invitation</p>
                    <p>• Access POS terminal and barcode catalog search</p>
                    <p>• Strictly blocked from shop settings and staff invites</p>
                    <p>• Immediate revocation upon suspension</p>
                  </CardContent>
                </Card>
              </div>
            </div>

            {/* Flyway & Schema Card */}
            <Card>
              <CardHeader>
                <div className="flex items-center gap-2">
                  <Database className="w-5 h-5 text-indigo-600" />
                  <CardTitle className="text-lg">Database &amp; Schema Status</CardTitle>
                </div>
                <CardDescription>Flyway migration history and database tables in PostgreSQL 17.</CardDescription>
              </CardHeader>
              <CardContent className="space-y-3 text-xs text-slate-600">
                <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
                  <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                    <span className="font-semibold text-slate-800 block mb-0.5">Flyway Schema</span>
                    <span className="text-emerald-700 font-medium">V1, V2, V3 Migrations Applied</span>
                  </div>
                  <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                    <span className="font-semibold text-slate-800 block mb-0.5">Shop Profiles</span>
                    <span className="text-indigo-700 font-medium">Currency, Address, Timezone</span>
                  </div>
                  <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                    <span className="font-semibold text-slate-800 block mb-0.5">Staff Onboarding</span>
                    <span className="text-emerald-700 font-medium">Hashed Invitation Tokens</span>
                  </div>
                  <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                    <span className="font-semibold text-slate-800 block mb-0.5">Real-time Status Check</span>
                    <span className="text-indigo-700 font-medium">Filter-level Suspension Gate</span>
                  </div>
                </div>
              </CardContent>
            </Card>
          </div>
        )}
      </main>

      {/* Onboarding Modal */}
      {showOnboardingModal && (
        <TenantOnboardingModal
          onSuccess={(res) => {
            setShowOnboardingModal(false)
            setCurrentUser(res.user)
            setActiveTenant(res.user.tenantId)
            setInputTenant(res.user.tenantId)
            setView('shopowner')
          }}
          onCancel={() => setShowOnboardingModal(false)}
        />
      )}

      {/* Accept Invitation Modal */}
      {showAcceptInviteModal && (
        <AcceptInvitationModal
          initialToken={inviteTokenParam}
          onSuccess={(res) => {
            setShowAcceptInviteModal(false)
            setCurrentUser(res.user)
            setActiveTenant(res.user.tenantId)
            setInputTenant(res.user.tenantId)
            setAuthSuccess(`Welcome, ${res.user.username}! Your staff account is active.`)
            if (res.user.roles.includes('ROLE_SHOP_OWNER')) {
              setView('shopowner')
            } else {
              setView('pos')
            }
          }}
          onCancel={() => setShowAcceptInviteModal(false)}
        />
      )}

      {/* Footer */}
      <footer className="border-t border-slate-200 bg-white py-4 mt-8">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between text-xs text-slate-500 gap-2">
          <span>Footwear Shop Management SaaS — Enterprise Multi-Tenancy</span>
          <span>Phase 3 Completed &amp; Verified</span>
        </div>
      </footer>
    </div>
  )
}
