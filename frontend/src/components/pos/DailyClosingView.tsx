import { useEffect, useState } from 'react'
import { Coins, IndianRupee, RefreshCw } from 'lucide-react'
import { Card, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { posApi } from '@/api/pos'
import { RegisterEodView } from '@/components/reports/RegisterEodView'
import type { SalesDailySummary } from '@/types/pos'

const formatINR = (val: number | undefined | null) =>
  `₹${Number(val ?? 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

export function DailyClosingView() {
  const todayStr = new Date().toISOString().split('T')[0]
  const [date, setDate] = useState(todayStr)
  const [dailySummary, setDailySummary] = useState<SalesDailySummary | null>(null)
  const [refreshTick, setRefreshTick] = useState(0)

  useEffect(() => {
    posApi.getTodaySummary().then(setDailySummary).catch(() => setDailySummary(null))
  }, [refreshTick])

  return (
    <div className="space-y-6" data-testid="daily-closing-panel">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight flex items-center gap-2">
            <Coins className="w-5 h-5 text-emerald-600" />
            Daily Collection &amp; Shift Closing
          </h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Clean payment-method split (Cash vs UPI) and official register end-of-day movements.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <input
            type="date"
            value={date}
            onChange={(e) => setDate(e.target.value)}
            className="h-8 px-2.5 rounded-lg border border-slate-300 text-xs bg-white"
          />
          <Button size="sm" variant="outline" onClick={() => setRefreshTick((t) => t + 1)} className="gap-1.5">
            <RefreshCw className="w-3.5 h-3.5" />
            Refresh
          </Button>
        </div>
      </div>

      {dailySummary && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <Card className="border-slate-200">
            <CardContent className="p-4">
              <div className="text-xs text-slate-500 font-medium flex items-center justify-between">
                <span>Today&apos;s POS Total</span>
                <IndianRupee className="w-4 h-4 text-indigo-600" />
              </div>
              <div className="mt-1.5 text-2xl font-bold text-slate-900 tabular-nums">
                {formatINR(dailySummary.totalRevenue)}
              </div>
              <div className="mt-1 text-[11px] text-slate-500 tabular-nums">
                {dailySummary.totalSalesCount} bill(s) recorded today
              </div>
            </CardContent>
          </Card>

          <Card className="border-slate-200">
            <CardContent className="p-4">
              <div className="text-xs text-slate-500 font-medium">Cash Collected</div>
              <div className="mt-1.5 text-2xl font-bold text-emerald-700 tabular-nums">
                {formatINR(dailySummary.cashRevenue)}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">Physical drawer cash</div>
            </CardContent>
          </Card>

          <Card className="border-slate-200">
            <CardContent className="p-4">
              <div className="text-xs text-slate-500 font-medium">UPI Collected</div>
              <div className="mt-1.5 text-2xl font-bold text-sky-700 tabular-nums">
                {formatINR(dailySummary.upiRevenue)}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">Digital UPI settlements</div>
            </CardContent>
          </Card>
        </div>
      )}

      <RegisterEodView key={`${date}-${refreshTick}`} startDate={date} endDate={date} lang="en" />
    </div>
  )
}
