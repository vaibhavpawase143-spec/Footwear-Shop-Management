import { useState, useEffect } from 'react'
import { Building2, CheckCircle2, AlertTriangle, Search, RefreshCw, Ban, PlayCircle, Eye, CreditCard, Database } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { SuperAdminPaymentManagement } from '@/components/SuperAdminPaymentManagement'
import { SuperAdminBackupManagement } from '@/components/backup/SuperAdminBackupManagement'
import { getAdminTenants, updateTenantStatus, getAdminMetrics } from '@/api/tenant'
import type { TenantProfileResponse, SuperAdminMetricsResponse } from '@/types'

interface SuperAdminDashboardProps {
  onInspectTenant: (tenantId: string) => void
}

export function SuperAdminDashboard({ onInspectTenant }: SuperAdminDashboardProps) {
  const [subTab, setSubTab] = useState<'tenants' | 'payments' | 'backups'>('tenants')
  const [metrics, setMetrics] = useState<SuperAdminMetricsResponse | null>(null)
  const [tenants, setTenants] = useState<TenantProfileResponse[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(false)
  const [actionLoading, setActionLoading] = useState<string | null>(null)
  const [msg, setMsg] = useState<string | null>(null)

  const loadData = async () => {
    setLoading(true)
    setMsg(null)
    try {
      const [m, t] = await Promise.all([
        getAdminMetrics(),
        getAdminTenants(search),
      ])
      setMetrics(m)
      setTenants(t.content || [])
    } catch (err: any) {
      setMsg(err.response?.data?.message || err.message || 'Failed to load admin data')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadData()
  }, [])

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault()
    loadData()
  }

  const handleStatusToggle = async (tenantId: string, currentStatus: string) => {
    const nextStatus = currentStatus === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE'
    const reason = nextStatus === 'SUSPENDED' ? 'Suspended by Super Admin via Dashboard' : 'Reactivated by Super Admin'
    setActionLoading(tenantId)
    try {
      await updateTenantStatus(tenantId, nextStatus, reason)
      setMsg(`Shop ${tenantId} status updated to ${nextStatus}`)
      loadData()
    } catch (err: any) {
      setMsg(err.response?.data?.message || err.message || 'Status update failed')
    } finally {
      setActionLoading(null)
    }
  }

  return (
    <div className="space-y-6">
      {/* Standardized Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">Platform Overview</h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Monitor registered footwear shops, manage license activations, and review platform backups.
          </p>
        </div>
        <Button
          size="sm"
          variant="outline"
          onClick={loadData}
          disabled={loading}
          className="gap-1.5 w-fit"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </Button>
      </div>

      {/* Platform Metrics Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <Card className="border-t-4 border-t-indigo-600">
          <CardHeader className="pb-2">
            <CardDescription className="text-[11px] uppercase tracking-wider font-semibold">Total Shops</CardDescription>
            <CardTitle className="text-3xl font-extrabold text-slate-900 tabular-nums">{metrics?.totalTenants ?? '-'}</CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">Registered footwear stores</CardContent>
        </Card>

        <Card className="border-t-4 border-t-emerald-500">
          <CardHeader className="pb-2">
            <CardDescription className="text-[11px] uppercase tracking-wider font-semibold">Active Shops</CardDescription>
            <CardTitle className="text-3xl font-extrabold text-emerald-700 tabular-nums">{metrics?.activeTenants ?? '-'}</CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">Operating stores processing POS</CardContent>
        </Card>

        <Card className="border-t-4 border-t-amber-500">
          <CardHeader className="pb-2">
            <CardDescription className="text-[11px] uppercase tracking-wider font-semibold">Suspended Shops</CardDescription>
            <CardTitle className="text-3xl font-extrabold text-amber-700 tabular-nums">{metrics?.suspendedTenants ?? '-'}</CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">Access disabled shops</CardContent>
        </Card>

        <Card className="border-t-4 border-t-blue-500">
          <CardHeader className="pb-2">
            <CardDescription className="text-[11px] uppercase tracking-wider font-semibold">Total Platform Users</CardDescription>
            <CardTitle className="text-3xl font-extrabold text-blue-700 tabular-nums">{metrics?.totalUsers ?? '-'}</CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">Owners and staff across all tenants</CardContent>
        </Card>
      </div>

      {msg && (
        <div className="p-3 bg-indigo-50 border border-indigo-200 text-indigo-900 rounded-lg text-xs flex justify-between items-center">
          <span>{msg}</span>
          <button onClick={() => setMsg(null)} className="text-slate-400 hover:text-slate-600 font-bold ml-2">×</button>
        </div>
      )}

      {/* Sub Tabs */}
      <div className="flex border-b border-slate-200 gap-4 text-xs font-semibold">
        <button
          onClick={() => setSubTab('tenants')}
          className={`pb-2.5 flex items-center gap-1.5 border-b-2 transition-colors ${
            subTab === 'tenants'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Building2 className="w-4 h-4" />
          Tenant Shops Management
        </button>
        <button
          onClick={() => setSubTab('payments')}
          className={`pb-2.5 flex items-center gap-1.5 border-b-2 transition-colors ${
            subTab === 'payments'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <CreditCard className="w-4 h-4" />
          License Payments &amp; Pricing
        </button>
        <button
          onClick={() => setSubTab('backups')}
          className={`pb-2.5 flex items-center gap-1.5 border-b-2 transition-colors ${
            subTab === 'backups'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Database className="w-4 h-4" />
          Backup Pricing &amp; Payments
        </button>
      </div>

      {subTab === 'payments' ? (
        <SuperAdminPaymentManagement />
      ) : subTab === 'backups' ? (
        <SuperAdminBackupManagement />
      ) : (
        /* Tenant Management Table */
        <Card>
        <CardHeader>
          <div className="flex flex-col sm:flex-row justify-between sm:items-center gap-4">
            <div>
              <div className="flex items-center gap-2">
                <Building2 className="w-5 h-5 text-indigo-600" />
                <CardTitle className="text-xl">Tenant Shops Management</CardTitle>
              </div>
              <CardDescription>Activate, suspend, or inspect tenant accounts across the entire platform.</CardDescription>
            </div>

            <form onSubmit={handleSearch} className="flex gap-2">
              <div className="relative">
                <Search className="w-4 h-4 text-slate-400 absolute left-3 top-3" />
                <input
                  type="text"
                  placeholder="Search by name or subdomain..."
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  className="h-10 pl-9 pr-3 rounded-lg border border-slate-300 text-xs w-64 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
              </div>
              <Button type="submit" size="sm" variant="default">Search</Button>
              <Button type="button" size="sm" variant="outline" onClick={loadData} disabled={loading}>
                <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              </Button>
            </form>
          </div>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-100 text-slate-600 uppercase font-semibold border-b border-slate-200">
                <tr>
                  <th className="px-4 py-3">Store Name</th>
                  <th className="px-4 py-3">Subdomain / ID</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Location</th>
                  <th className="px-4 py-3">Currency</th>
                  <th className="px-4 py-3">Staff</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {tenants.length === 0 ? (
                  <tr>
                    <td colSpan={7} className="px-4 py-6 text-center text-slate-500">
                      {loading ? 'Loading tenants...' : 'No tenants found.'}
                    </td>
                  </tr>
                ) : (
                  tenants.map((t) => (
                    <tr key={t.id} className="hover:bg-slate-50 transition-colors">
                      <td className="px-4 py-3 font-semibold text-slate-900">{t.name}</td>
                      <td className="px-4 py-3 font-mono text-indigo-700">{t.subdomain}</td>
                      <td className="px-4 py-3">
                        {t.status === 'ACTIVE' ? (
                          <Badge variant="success" className="gap-1">
                            <CheckCircle2 className="w-3 h-3" />
                            Active
                          </Badge>
                        ) : (
                          <Badge variant="destructive" className="gap-1">
                            <AlertTriangle className="w-3 h-3" />
                            Suspended
                          </Badge>
                        )}
                      </td>
                      <td className="px-4 py-3 text-slate-600">
                        {t.city ? `${t.city}, ${t.country || ''}` : 'Not set'}
                      </td>
                      <td className="px-4 py-3 font-mono font-medium">{t.currency}</td>
                      <td className="px-4 py-3 text-slate-700">{t.totalStaff} members</td>
                      <td className="px-4 py-3 text-right space-x-2">
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => onInspectTenant(t.id)}
                          className="h-8 text-xs gap-1"
                          title="Switch active tenant to inspect this store"
                        >
                          <Eye className="w-3.5 h-3.5 text-slate-500" />
                          Inspect
                        </Button>

                        {t.status === 'ACTIVE' ? (
                          <Button
                            size="sm"
                            variant="destructive"
                            onClick={() => handleStatusToggle(t.id, t.status)}
                            disabled={actionLoading === t.id}
                            className="h-8 text-xs gap-1"
                          >
                            <Ban className="w-3.5 h-3.5" />
                            Suspend
                          </Button>
                        ) : (
                          <Button
                            size="sm"
                            variant="default"
                            onClick={() => handleStatusToggle(t.id, t.status)}
                            disabled={actionLoading === t.id}
                            className="h-8 text-xs gap-1 bg-emerald-600 hover:bg-emerald-700"
                          >
                            <PlayCircle className="w-3.5 h-3.5" />
                            Reactivate
                          </Button>
                        )}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
      )}
    </div>
  )
}
