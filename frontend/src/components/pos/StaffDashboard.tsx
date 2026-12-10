import { useEffect, useState } from 'react'
import {
  ArrowLeftRight,
  Boxes,
  Coins,
  FileText,
  IndianRupee,
  Loader2,
  PackageCheck,
  Receipt,
  RefreshCw,
  ShoppingBag,
  UserCircle2,
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { posApi } from '@/api/pos'
import { getInventorySummary } from '@/api/reports'
import type { SalesDailySummary, Sale } from '@/types/pos'
import type { InventorySummaryDto } from '@/types/reports'
import type { UserSummaryDto } from '@/types'

interface StaffDashboardProps {
  currentUser: UserSummaryDto
  onNavigate: (view: 'pos' | 'catalog' | 'sales' | 'returns' | 'daily-closing' | 'staff-profile') => void
}

const formatINR = (val: number | undefined | null) =>
  `₹${Number(val ?? 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

export function StaffDashboard({ currentUser, onNavigate }: StaffDashboardProps) {
  const [dailySummary, setDailySummary] = useState<SalesDailySummary | null>(null)
  const [inventorySummary, setInventorySummary] = useState<InventorySummaryDto | null>(null)
  const [recentSales, setRecentSales] = useState<Sale[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const loadDashboard = async () => {
    setLoading(true)
    setError(null)
    try {
      const [summaryRes, invRes, salesRes] = await Promise.all([
        posApi.getTodaySummary().catch(() => null),
        getInventorySummary().catch(() => null),
        posApi.getSales({ page: 0, size: 5 }).catch(() => null),
      ])
      setDailySummary(summaryRes)
      setInventorySummary(invRes)
      setRecentSales(salesRes?.content ?? [])
    } catch {
      setError('Unable to load staff summary right now.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadDashboard()
  }, [])

  return (
    <div className="space-y-6" data-testid="staff-dashboard-panel">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">
            Welcome, {currentUser.username}
          </h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Counter Staff Workspace &middot; Shop <span className="font-mono text-slate-700">{currentUser.tenantId}</span>
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button size="sm" variant="outline" onClick={loadDashboard} disabled={loading} className="gap-1.5">
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </Button>
          <Button size="sm" onClick={() => onNavigate('pos')} className="gap-1.5">
            <Receipt className="w-4 h-4" />
            New Sale / POS
          </Button>
        </div>
      </div>

      {error && (
        <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-800 font-medium">
          {error}
        </div>
      )}

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>Today&apos;s Sales</span>
              <ShoppingBag className="w-4 h-4 text-indigo-600" />
            </div>
            <div className="mt-2 text-2xl font-bold text-slate-900 tabular-nums">
              {loading ? <Loader2 className="w-5 h-5 animate-spin text-slate-400" /> : (dailySummary?.totalSalesCount ?? 0)}
            </div>
            <div className="mt-1 text-[11px] text-slate-500">Completed bills today</div>
          </CardContent>
        </Card>

        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>Today&apos;s Collection</span>
              <IndianRupee className="w-4 h-4 text-emerald-600" />
            </div>
            <div className="mt-2 text-2xl font-bold text-emerald-700 tabular-nums">
              {loading ? <Loader2 className="w-5 h-5 animate-spin text-slate-400" /> : formatINR(dailySummary?.totalRevenue)}
            </div>
            <div className="mt-1 text-[11px] text-slate-500 tabular-nums">
              Cash {formatINR(dailySummary?.cashRevenue)} &middot; UPI {formatINR(dailySummary?.upiRevenue)}
            </div>
          </CardContent>
        </Card>

        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>Available Stock</span>
              <PackageCheck className="w-4 h-4 text-sky-600" />
            </div>
            <div className="mt-2 text-2xl font-bold text-slate-900 tabular-nums">
              {loading ? <Loader2 className="w-5 h-5 animate-spin text-slate-400" /> : (inventorySummary?.totalPhysicalUnits ?? 0)}
            </div>
            <div className="mt-1 text-[11px] text-slate-500 tabular-nums">
              {inventorySummary?.totalVariantsCount ?? 0} active size variants
            </div>
          </CardContent>
        </Card>

        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>Low Stock Alerts</span>
              <Boxes className="w-4 h-4 text-amber-600" />
            </div>
            <div className="mt-2 text-2xl font-bold text-amber-700 tabular-nums">
              {loading ? <Loader2 className="w-5 h-5 animate-spin text-slate-400" /> : (inventorySummary?.lowStockVariantsCount ?? 0)}
            </div>
            <div className="mt-1 text-[11px] text-slate-500 tabular-nums">
              {inventorySummary?.outOfStockVariantsCount ?? 0} out-of-stock sizes
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Touch-Friendly Quick Actions */}
      <Card className="border-slate-200">
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Quick Counter Actions</CardTitle>
          <CardDescription className="text-xs">Jump directly to billing, size stock lookup, returns, or daily closing.</CardDescription>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
            {[
              { id: 'pos' as const, label: 'New Sale / POS', icon: Receipt, tone: 'bg-indigo-50 text-indigo-700 border-indigo-200 hover:bg-indigo-100' },
              { id: 'catalog' as const, label: 'Product & Size Stock', icon: Boxes, tone: 'bg-sky-50 text-sky-700 border-sky-200 hover:bg-sky-100' },
              { id: 'sales' as const, label: 'Sales History', icon: FileText, tone: 'bg-slate-50 text-slate-700 border-slate-200 hover:bg-slate-100' },
              { id: 'returns' as const, label: 'Returns & Exchange', icon: ArrowLeftRight, tone: 'bg-amber-50 text-amber-700 border-amber-200 hover:bg-amber-100' },
              { id: 'daily-closing' as const, label: 'Daily Closing', icon: Coins, tone: 'bg-emerald-50 text-emerald-700 border-emerald-200 hover:bg-emerald-100' },
              { id: 'staff-profile' as const, label: 'My Profile', icon: UserCircle2, tone: 'bg-purple-50 text-purple-700 border-purple-200 hover:bg-purple-100' },
            ].map((item) => {
              const Icon = item.icon
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onNavigate(item.id)}
                  className={`p-4 rounded-xl border text-left transition-colors cursor-pointer flex flex-col gap-2 min-h-[92px] justify-between ${item.tone}`}
                >
                  <Icon className="w-5 h-5" />
                  <span className="text-xs font-semibold leading-tight">{item.label}</span>
                </button>
              )
            })}
          </div>
        </CardContent>
      </Card>

      {/* Recent Sales */}
      <Card className="border-slate-200">
        <CardHeader className="pb-3 flex flex-row items-center justify-between">
          <div>
            <CardTitle className="text-base">Recent Sales</CardTitle>
            <CardDescription className="text-xs">Latest bills generated at the counter.</CardDescription>
          </div>
          <Button size="sm" variant="outline" onClick={() => onNavigate('sales')}>
            View All Sales
          </Button>
        </CardHeader>
        <CardContent className="p-0">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 border-y border-slate-200 text-slate-600 font-semibold">
                <tr>
                  <th className="px-4 py-2.5">Invoice #</th>
                  <th className="px-4 py-2.5">Customer</th>
                  <th className="px-4 py-2.5">Payment</th>
                  <th className="px-4 py-2.5 text-right">Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {recentSales.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="px-4 py-6 text-center text-slate-500">
                      No sales recorded yet today. Click &quot;New Sale / POS&quot; to start billing.
                    </td>
                  </tr>
                ) : (
                  recentSales.map((s) => (
                    <tr key={s.id} className="hover:bg-slate-50">
                      <td className="px-4 py-2.5 font-mono font-semibold text-indigo-700">{s.saleNumber}</td>
                      <td className="px-4 py-2.5 text-slate-700">{s.customerName || 'Walk-in Customer'}</td>
                      <td className="px-4 py-2.5 text-slate-600">
                        {s.payments && s.payments.length > 0
                          ? s.payments.map((p) => p.paymentMethod).join(' + ')
                          : s.paymentStatus}
                      </td>
                      <td className="px-4 py-2.5 text-right font-semibold tabular-nums text-slate-900">
                        {formatINR(s.grandTotal)}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
