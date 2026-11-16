import { useState, useEffect } from 'react'
import { 
  Building2, 
  Database, 
  ShieldCheck, 
  RefreshCw, 
  CheckCircle2, 
  Layers, 
  Users, 
  Store, 
  ShoppingBag, 
  Warehouse, 
  Receipt, 
  BarChart3,
  Server
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { fetchHealthStatus } from '@/api/health'
import type { HealthStatus } from '@/types'

export default function App() {
  const [activeTenant, setActiveTenant] = useState<string>(() => {
    return localStorage.getItem('tenant_id') || import.meta.env.VITE_DEFAULT_TENANT_ID || 'tenant-demo'
  })
  const [inputTenant, setInputTenant] = useState<string>(activeTenant)
  const [health, setHealth] = useState<HealthStatus | null>(null)
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)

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

  useEffect(() => {
    checkStatus()
  }, [activeTenant])

  const handleTenantSwitch = (e: React.FormEvent) => {
    e.preventDefault()
    if (!inputTenant.trim()) return
    const sanitized = inputTenant.trim()
    localStorage.setItem('tenant_id', sanitized)
    setActiveTenant(sanitized)
  }

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col text-slate-800">
      {/* Top Navigation */}
      <header className="border-b border-slate-200 bg-white sticky top-0 z-10 shadow-xs">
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

          <div className="flex items-center gap-3">
            <div className="flex items-center gap-2 bg-slate-100 rounded-lg px-3 py-1.5 border border-slate-200">
              <Store className="w-4 h-4 text-slate-500" />
              <span className="text-xs text-slate-500">Active Tenant:</span>
              <span className="text-xs font-semibold text-indigo-700 font-mono">{activeTenant}</span>
            </div>
            <Badge variant="success" className="gap-1.5">
              <span className="h-1.5 w-1.5 rounded-full bg-emerald-600 animate-pulse"></span>
              Phase 1 Configured
            </Badge>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-8">
        {/* Hero Section */}
        <div className="bg-gradient-to-r from-indigo-900 via-indigo-800 to-slate-900 rounded-2xl p-8 text-white shadow-md relative overflow-hidden">
          <div className="relative z-10 max-w-3xl space-y-3">
            <Badge variant="secondary" className="bg-white/10 text-white border-white/20">
              Modular Monolith SaaS Architecture
            </Badge>
            <h2 className="text-3xl font-extrabold tracking-tight sm:text-4xl">
              Multi-Tenant Footwear Management System
            </h2>
            <p className="text-slate-300 text-sm sm:text-base leading-relaxed">
              Production-ready multi-tenant foundation built with Spring Boot 3 (Java 21), Flyway, PostgreSQL shared schema with <code className="bg-white/10 px-1.5 py-0.5 rounded text-indigo-200">tenant_id</code> isolation, and modern React 19 + TypeScript frontend.
            </p>
          </div>
        </div>

        {/* Status & Verification Grid */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Card 1: Backend & Database Health Verification */}
          <Card>
            <CardHeader>
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Server className="w-5 h-5 text-indigo-600" />
                  <CardTitle className="text-xl">Backend Health & Connectivity</CardTitle>
                </div>
                <Button 
                  size="sm" 
                  variant="outline" 
                  onClick={() => checkStatus()} 
                  disabled={loading}
                  className="gap-2"
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
                  Ping Health
                </Button>
              </div>
              <CardDescription>
                Verifies Spring Boot 3 REST controller, PostgreSQL datasource, and tenant filter.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {error ? (
                <div className="p-4 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-sm space-y-2">
                  <p className="font-semibold">Backend Server Offline or Unreachable</p>
                  <p className="text-xs text-amber-700">
                    The backend can be started anytime via:
                  </p>
                  <pre className="bg-amber-100/70 p-2 rounded text-xs overflow-x-auto font-mono">
                    cd backend &amp;&amp; ./mvnw spring-boot:run
                  </pre>
                  <p className="text-xs text-slate-500">Details: {error}</p>
                </div>
              ) : health ? (
                <div className="space-y-3">
                  <div className="flex items-center justify-between p-3 rounded-lg bg-emerald-50 border border-emerald-200">
                    <div className="flex items-center gap-2">
                      <CheckCircle2 className="w-5 h-5 text-emerald-600" />
                      <div>
                        <p className="text-sm font-semibold text-emerald-900">API Status: {health.status}</p>
                        <p className="text-xs text-emerald-700">Service: {health.service}</p>
                      </div>
                    </div>
                    <Badge variant="success">Online</Badge>
                  </div>

                  <div className="grid grid-cols-2 gap-3 text-xs">
                    <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                      <span className="text-slate-500 block mb-1">Active Spring Profile</span>
                      <span className="font-mono font-bold text-slate-800 uppercase">{health.profile}</span>
                    </div>
                    <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                      <span className="text-slate-500 block mb-1">Backend Resolved Tenant</span>
                      <span className="font-mono font-bold text-indigo-700">{health.currentTenant}</span>
                    </div>
                  </div>
                </div>
              ) : (
                <div className="p-4 rounded-lg bg-slate-100 text-slate-600 text-sm flex items-center justify-center">
                  Checking backend health...
                </div>
              )}
            </CardContent>
          </Card>

          {/* Card 2: Interactive Tenant Context Switcher */}
          <Card>
            <CardHeader>
              <div className="flex items-center gap-2">
                <Building2 className="w-5 h-5 text-indigo-600" />
                <CardTitle className="text-xl">Tenant Context Switcher</CardTitle>
              </div>
              <CardDescription>
                Simulate multi-tenant requests by updating the <code className="text-xs bg-slate-100 px-1 py-0.5 rounded font-mono">X-Tenant-ID</code> header sent via Axios.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <form onSubmit={handleTenantSwitch} className="space-y-3">
                <div>
                  <label htmlFor="tenant-input" className="block text-xs font-semibold text-slate-700 mb-1">
                    Change Request Tenant ID
                  </label>
                  <div className="flex gap-2">
                    <input
                      id="tenant-input"
                      type="text"
                      value={inputTenant}
                      onChange={(e) => setInputTenant(e.target.value)}
                      placeholder="e.g. tenant-demo or apex-footwear"
                      className="flex-1 h-10 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                    />
                    <Button type="submit" size="default">
                      Switch Tenant
                    </Button>
                  </div>
                </div>
              </form>

              <div className="text-xs text-slate-500 space-y-1.5 pt-2 border-t border-slate-100">
                <p className="font-semibold text-slate-700">Pre-seeded Tenants in Flyway V1:</p>
                <div className="flex gap-2">
                  <button 
                    type="button"
                    onClick={() => { setInputTenant('tenant-demo'); setActiveTenant('tenant-demo'); localStorage.setItem('tenant_id', 'tenant-demo'); }}
                    className="px-2 py-1 bg-slate-100 hover:bg-slate-200 rounded font-mono text-indigo-700 text-xs border border-slate-200 cursor-pointer"
                  >
                    tenant-demo
                  </button>
                  <button 
                    type="button"
                    onClick={() => { setInputTenant('tenant-retail-east'); setActiveTenant('tenant-retail-east'); localStorage.setItem('tenant_id', 'tenant-retail-east'); }}
                    className="px-2 py-1 bg-slate-100 hover:bg-slate-200 rounded font-mono text-indigo-700 text-xs border border-slate-200 cursor-pointer"
                  >
                    tenant-retail-east
                  </button>
                </div>
              </div>
            </CardContent>
          </Card>
        </div>

        {/* Architectural Role Matrix */}
        <div className="space-y-4">
          <h3 className="text-xl font-bold text-slate-900 flex items-center gap-2">
            <Users className="w-5 h-5 text-indigo-600" />
            Role-Based Access Control (RBAC) Blueprint
          </h3>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <Card className="border-t-4 border-t-amber-500">
              <CardHeader className="pb-3">
                <Badge variant="outline" className="w-fit text-amber-700 border-amber-300 bg-amber-50">Platform Scope</Badge>
                <CardTitle className="text-lg">Super Admin</CardTitle>
                <CardDescription>ROLE_SUPER_ADMIN</CardDescription>
              </CardHeader>
              <CardContent className="text-xs text-slate-600 space-y-2">
                <p>• Cross-tenant platform administration</p>
                <p>• Onboard &amp; provision shop tenants</p>
                <p>• Subscription &amp; billing status management</p>
                <p>• Platform-wide monitoring and audit logs</p>
              </CardContent>
            </Card>

            <Card className="border-t-4 border-t-indigo-500">
              <CardHeader className="pb-3">
                <Badge variant="outline" className="w-fit text-indigo-700 border-indigo-300 bg-indigo-50">Tenant Scope</Badge>
                <CardTitle className="text-lg">Shop Owner</CardTitle>
                <CardDescription>ROLE_SHOP_OWNER</CardDescription>
              </CardHeader>
              <CardContent className="text-xs text-slate-600 space-y-2">
                <p>• Shop profile &amp; branch store configurations</p>
                <p>• Full footwear catalog management (sizes, brands)</p>
                <p>• Inventory oversight &amp; stock replenishments</p>
                <p>• Staff account creation &amp; permission assignment</p>
              </CardContent>
            </Card>

            <Card className="border-t-4 border-t-emerald-500">
              <CardHeader className="pb-3">
                <Badge variant="outline" className="w-fit text-emerald-700 border-emerald-300 bg-emerald-50">Store Branch Scope</Badge>
                <CardTitle className="text-lg">Store Staff / Cashier</CardTitle>
                <CardDescription>ROLE_STAFF</CardDescription>
              </CardHeader>
              <CardContent className="text-xs text-slate-600 space-y-2">
                <p>• Point of Sale (POS) fast checkout</p>
                <p>• Barcode &amp; shoe size/variant lookups</p>
                <p>• Receipt generation &amp; payment processing</p>
                <p>• Daily cash-in/cash-out shift balances</p>
              </CardContent>
            </Card>
          </div>
        </div>

        {/* Modular Monolith System Roadmap */}
        <div className="space-y-4">
          <h3 className="text-xl font-bold text-slate-900 flex items-center gap-2">
            <Layers className="w-5 h-5 text-indigo-600" />
            Monolith Modules &amp; Execution Roadmap
          </h3>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="p-4 rounded-xl bg-white border border-slate-200 space-y-2">
              <div className="flex items-center justify-between">
                <ShieldCheck className="w-5 h-5 text-indigo-600" />
                <Badge variant="default">Phase 2 Next</Badge>
              </div>
              <h4 className="font-semibold text-slate-900">Auth &amp; Tenants</h4>
              <p className="text-xs text-slate-500">
                JWT tokens, BCrypt hashing, tenant onboarding endpoints, Spring Security 6 filter chain.
              </p>
            </div>

            <div className="p-4 rounded-xl bg-white border border-slate-200 space-y-2 opacity-80">
              <div className="flex items-center justify-between">
                <ShoppingBag className="w-5 h-5 text-slate-500" />
                <Badge variant="secondary">Phase 4</Badge>
              </div>
              <h4 className="font-semibold text-slate-900">Footwear Catalog</h4>
              <p className="text-xs text-slate-500">
                EU/UK/US shoe sizing matrix, color variants, SKU generation, and brand catalogs.
              </p>
            </div>

            <div className="p-4 rounded-xl bg-white border border-slate-200 space-y-2 opacity-80">
              <div className="flex items-center justify-between">
                <Warehouse className="w-5 h-5 text-slate-500" />
                <Badge variant="secondary">Phase 5</Badge>
              </div>
              <h4 className="font-semibold text-slate-900">Multi-Store Inventory</h4>
              <p className="text-xs text-slate-500">
                Stock movements, shelf tracking, barcode scanning, and low-inventory threshold triggers.
              </p>
            </div>

            <div className="p-4 rounded-xl bg-white border border-slate-200 space-y-2 opacity-80">
              <div className="flex items-center justify-between">
                <Receipt className="w-5 h-5 text-slate-500" />
                <Badge variant="secondary">Phase 6</Badge>
              </div>
              <h4 className="font-semibold text-slate-900">POS &amp; Invoicing</h4>
              <p className="text-xs text-slate-500">
                Fast barcode checkout, tax calculation, PDF receipt printing, and sales reporting.
              </p>
            </div>

            <div className="p-4 rounded-xl bg-white border border-slate-200 space-y-2 opacity-80">
              <div className="flex items-center justify-between">
                <BarChart3 className="w-5 h-5 text-slate-500" />
                <Badge variant="secondary">Phase 7</Badge>
              </div>
              <h4 className="font-semibold text-slate-900">Analytics &amp; CRM</h4>
              <p className="text-xs text-slate-500">
                Shoe size turnover metrics, store revenue, profit margin analytics, and loyalty points.
              </p>
            </div>
          </div>
        </div>

        {/* Database & Persistence Diagnostics */}
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Database className="w-5 h-5 text-indigo-600" />
              <CardTitle className="text-lg">Database &amp; Flyway Verification</CardTitle>
            </div>
            <CardDescription>
              PostgreSQL schema status and Hibernate validation criteria.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs text-slate-600">
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                <span className="font-semibold text-slate-800 block mb-0.5">Flyway Migrations</span>
                <span className="text-emerald-700 font-medium">V1__init_schema.sql executed</span>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                <span className="font-semibold text-slate-800 block mb-0.5">Hibernate DDL Auto</span>
                <span className="font-mono text-indigo-700 font-bold">validate</span>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg border border-slate-200">
                <span className="font-semibold text-slate-800 block mb-0.5">Multi-Tenancy Mode</span>
                <span className="text-slate-800 font-medium">Shared DB / Shared Schema (tenant_id)</span>
              </div>
            </div>
          </CardContent>
        </Card>
      </main>

      {/* Footer */}
      <footer className="border-t border-slate-200 bg-white py-4 mt-8">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between text-xs text-slate-500 gap-2">
          <span>Footwear Shop Management SaaS — Enterprise Architecture</span>
          <span>Phase 1 Completed &amp; Verified</span>
        </div>
      </footer>
    </div>
  )
}
