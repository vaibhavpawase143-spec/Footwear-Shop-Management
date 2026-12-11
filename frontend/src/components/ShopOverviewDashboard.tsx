import { useEffect, useState } from 'react'
import {
  BarChart3,
  Boxes,
  IndianRupee,
  Loader2,
  Package,
  PackageCheck,
  Receipt,
  RefreshCw,
  Settings,
  ShieldCheck,
  ShoppingBag,
  Warehouse,
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { posApi } from '@/api/pos'
import { getInventorySummary } from '@/api/reports'
import type { SalesDailySummary, Sale } from '@/types/pos'
import type { InventorySummaryDto } from '@/types/reports'
import type { LicenseStatusDto } from '@/types'

interface ShopOverviewDashboardProps {
  shopId: string
  licenseStatus: LicenseStatusDto | null
  onNavigate: (view: 'pos' | 'inventory' | 'purchase' | 'reports' | 'settings', settingsTab?: 'profile' | 'license') => void
}

const formatINR = (val: number | undefined | null) =>
  `₹${Number(val ?? 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

export function ShopOverviewDashboard({ shopId, licenseStatus, onNavigate }: ShopOverviewDashboardProps) {
  const [dailySummary, setDailySummary] = useState<SalesDailySummary | null>(null)
  const [inventorySummary, setInventorySummary] = useState<InventorySummaryDto | null>(null)
  const [recentSales, setRecentSales] = useState<Sale[]>([])
  const [loading, setLoading] = useState(true)

  const loadOverview = async () => {
    setLoading(true)
    try {
      const [summaryRes, invRes, salesRes] = await Promise.all([
        posApi.getTodaySummary().catch(() => null),
        getInventorySummary().catch(() => null),
        posApi.getSales({ page: 0, size: 5 }).catch(() => null),
      ])
      setDailySummary(summaryRes)
      setInventorySummary(invRes)
      setRecentSales(salesRes?.content ?? [])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadOverview()
  }, [])

  return (
    <div className="space-y-6" data-testid="shop-owner-panel">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">Shop Overview</h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Live store snapshot for <span className="font-mono text-slate-700">{shopId}</span>
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button size="sm" variant="outline" onClick={loadOverview} disabled={loading} className="gap-1.5">
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </Button>
          <Button size="sm" variant="outline" onClick={() => onNavigate('settings', 'profile')} className="gap-1.5">
            <Settings className="w-3.5 h-3.5" />
            Settings
          </Button>
          <Button size="sm" onClick={() => onNavigate('pos')} className="gap-1.5">
            <Receipt className="w-4 h-4" />
            Open POS
          </Button>
        </div>
      </div>

      {/* KPI Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>Today&apos;s Revenue</span>
              <IndianRupee className="w-4 h-4 text-emerald-600" />
            </div>
            <div className="mt-2 text-xl font-bold text-emerald-700 tabular-nums">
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
              <span>Orders Today</span>
              <ShoppingBag className="w-4 h-4 text-indigo-600" />
            </div>
            <div className="mt-2 text-xl font-bold text-slate-900 tabular-nums">
              {loading ? <Loader2 className="w-5 h-5 animate-spin text-slate-400" /> : (dailySummary?.totalSalesCount ?? 0)}
            </div>
            <div className="mt-1 text-[11px] text-slate-500">Completed POS bills</div>
          </CardContent>
        </Card>

        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>Available Stock</span>
              <PackageCheck className="w-4 h-4 text-sky-600" />
            </div>
            <div className="mt-2 text-xl font-bold text-slate-900 tabular-nums">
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
              <span>Low Stock</span>
              <Boxes className="w-4 h-4 text-amber-600" />
            </div>
            <div className="mt-2 text-xl font-bold text-amber-700 tabular-nums">
              {loading ? <Loader2 className="w-5 h-5 animate-spin text-slate-400" /> : (inventorySummary?.lowStockVariantsCount ?? 0)}
            </div>
            <div className="mt-1 text-[11px] text-slate-500 tabular-nums">
              {inventorySummary?.outOfStockVariantsCount ?? 0} out of stock
            </div>
          </CardContent>
        </Card>

        <Card className="border-slate-200">
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-xs text-slate-500 font-medium">
              <span>License Status</span>
              <ShieldCheck className="w-4 h-4 text-indigo-600" />
            </div>
            <div className="mt-2 flex items-center gap-2">
              <Badge
                variant="outline"
                className={
                  licenseStatus?.licenseStatus === 'ACTIVE'
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : licenseStatus?.licenseStatus === 'TRIAL_ACTIVE'
                    ? 'bg-indigo-50 text-indigo-700 border-indigo-200'
                    : 'bg-amber-50 text-amber-800 border-amber-200'
                }
              >
                {licenseStatus?.licenseStatus?.replace('_', ' ') || 'TRIAL ACTIVE'}
              </Badge>
            </div>
            <button
              type="button"
              onClick={() => onNavigate('settings', 'license')}
              className="mt-1.5 text-[11px] font-medium text-indigo-600 hover:underline cursor-pointer"
            >
              {licenseStatus?.remainingDays != null
                ? `${licenseStatus.remainingDays} day(s) left · Manage`
                : 'Manage License Key'}
            </button>
          </CardContent>
        </Card>
      </div>

      {/* Quick Navigation Actions */}
      <Card className="border-slate-200">
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Quick Navigation</CardTitle>
          <CardDescription className="text-xs">Jump straight to billing, stock, vendor purchases, reports, or store settings.</CardDescription>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
            {[
              { id: 'pos' as const, label: 'POS Billing', icon: Receipt, tone: 'bg-indigo-50 text-indigo-700 border-indigo-200 hover:bg-indigo-100' },
              { id: 'inventory' as const, label: 'Inventory & Stock', icon: Warehouse, tone: 'bg-sky-50 text-sky-700 border-sky-200 hover:bg-sky-100' },
              { id: 'purchase' as const, label: 'Purchases & GRN', icon: Package, tone: 'bg-emerald-50 text-emerald-700 border-emerald-200 hover:bg-emerald-100' },
              { id: 'reports' as const, label: 'Reports & Analytics', icon: BarChart3, tone: 'bg-purple-50 text-purple-700 border-purple-200 hover:bg-purple-100' },
              { id: 'settings' as const, label: 'Store Settings', icon: Settings, tone: 'bg-slate-50 text-slate-700 border-slate-200 hover:bg-slate-100' },
            ].map((item) => {
              const Icon = item.icon
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onNavigate(item.id, item.id === 'settings' ? 'profile' : undefined)}
                  className={`p-4 rounded-xl border text-left transition-colors cursor-pointer flex flex-col gap-2 min-h-[88px] justify-between ${item.tone}`}
                >
                  <Icon className="w-5 h-5" />
                  <span className="text-xs font-semibold">{item.label}</span>
                </button>
              )
            })}
          </div>
        </CardContent>
      </Card>

      {/* Recent Sales */}
      <Card className="border-slate-200">
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Recent Sales</CardTitle>
          <CardDescription className="text-xs">Latest completed bills across your store.</CardDescription>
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
                      No sales recorded yet. Click &quot;Open POS&quot; to create your first bill.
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
