import { useState, useEffect } from 'react'
import {
  Coins,
  ArrowDownRight,
  ArrowUpRight,
  Receipt,
  AlertTriangle,
  Info
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { getRegisterEod } from '@/api/reports'
import type { RegisterEodDto } from '@/types/reports'
import { formatCurrency } from './reportDateUtils'

interface RegisterEodViewProps {
  startDate?: string
  endDate?: string
  locationId?: number
  lang?: 'en' | 'mr'
}

export function RegisterEodView({ startDate, endDate, locationId, lang = 'en' }: RegisterEodViewProps) {
  const [eod, setEod] = useState<RegisterEodDto | null>(null)
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    loadData()
  }, [startDate, endDate, locationId])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    try {
      const data = await getRegisterEod(startDate, endDate, locationId)
      setEod(data)
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load Register EOD summary')
    } finally {
      setLoading(false)
    }
  }

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading Daily Register EOD...' : 'दैनिक रोख नोंद लोड होत आहे...'}</div>
        </CardContent>
      </Card>
    )
  }

  if (error) {
    return (
      <Card className="border-red-200 bg-red-50">
        <CardContent className="p-6 text-center text-red-700 flex items-center justify-center gap-2">
          <AlertTriangle className="w-5 h-5" />
          <span>{error}</span>
        </CardContent>
      </Card>
    )
  }

  if (!eod) return null

  return (
    <div className="space-y-6">
      {/* Notice Banner: RECORDED MOVEMENTS ONLY */}
      <div className="bg-amber-50 border border-amber-300 rounded-xl p-4 flex items-start gap-3 text-amber-900">
        <Info className="w-5 h-5 text-amber-600 mt-0.5 flex-shrink-0" />
        <div className="space-y-1">
          <div className="flex items-center gap-2">
            <span className="font-bold text-sm">
              {lang === 'en' ? 'Cash Register Semantics:' : 'रोख नोंद मर्यादा:'}
            </span>
            <Badge variant="outline" className="bg-white text-amber-800 border-amber-400 font-mono text-[10px]">
              {eod.cashDrawerTrackingStatus || 'RECORDED_MOVEMENTS_ONLY'}
            </Badge>
            {eod.cashierStaffName && (
              <Badge variant="secondary" className="bg-amber-100 text-amber-900 border-amber-300 font-mono text-[10px]">
                {lang === 'en' ? `Cashier: ${eod.cashierStaffName}` : `कॅशियर: ${eod.cashierStaffName}`}
              </Badge>
            )}
          </div>
          <p className="text-xs text-amber-800/90 leading-relaxed">
            {eod.cashDrawerNotice}
          </p>
        </div>
      </div>

      {/* High-level EOD KPIs */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        {/* Total POS Collections */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Receipt className="w-3.5 h-3.5 text-blue-600" />
            {lang === 'en' ? 'POS Collections' : 'काऊंटर विक्री जमा'}
          </span>
          <div className="text-2xl font-bold text-slate-900 mt-1">
            {formatCurrency(eod.totalPosCollections)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Immediate checkout receipts</div>
        </div>

        {/* Udhari Settlements */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Coins className="w-3.5 h-3.5 text-emerald-600" />
            {lang === 'en' ? 'Udhari Collected' : 'उधारी वसुली जमा'}
          </span>
          <div className="text-2xl font-bold text-emerald-700 mt-1">
            {formatCurrency(eod.totalUdhariSettlements)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Customer debt settlements</div>
        </div>

        {/* Exchange Upgrades */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <ArrowUpRight className="w-3.5 h-3.5 text-teal-600" />
            {lang === 'en' ? 'Exchange Cash/UPI' : 'देवाणघेवाण वाढीव फरक'}
          </span>
          <div className="text-2xl font-bold text-teal-700 mt-1">
            {formatCurrency(eod.totalExchangeAdditionalCollected)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Additional funds received</div>
        </div>

        {/* Refunds Disbursed */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <ArrowDownRight className="w-3.5 h-3.5 text-rose-600" />
            {lang === 'en' ? 'Refunds Disbursed' : 'परतावा रोख/ऑनलाइन'}
          </span>
          <div className="text-2xl font-bold text-rose-700 mt-1">
            {formatCurrency(eod.totalRefundsDisbursed)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Returns paid to customers</div>
        </div>
      </div>

      {/* Net Recorded Movement Highlights */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {/* Net Recorded Cash Movement */}
        <div className="bg-gradient-to-br from-emerald-50 to-teal-50 p-5 rounded-xl border border-emerald-200">
          <div className="flex justify-between items-start">
            <span className="text-xs font-bold text-emerald-900 uppercase">
              {lang === 'en' ? 'Net Recorded Cash Movement' : 'निव्वळ रोख व्यवहार हालचाल'}
            </span>
            <Badge className="bg-emerald-600 text-[10px]">CASH</Badge>
          </div>
          <div className="text-3xl font-extrabold text-emerald-800 mt-2">
            {formatCurrency(eod.netRecordedCashMovement)}
          </div>
          <div className="text-xs text-emerald-700 mt-1">
            POS Cash + Udhari Cash &minus; Cash Refunds
          </div>
          <p className="text-[11px] text-emerald-600/90 mt-2">
            Cash Refunds Disbursed: {formatCurrency(eod.totalCashRefundsDisbursed)}
          </p>
        </div>

        {/* Net UPI Settlement */}
        <div className="bg-gradient-to-br from-blue-50 to-indigo-50 p-5 rounded-xl border border-blue-200">
          <div className="flex justify-between items-start">
            <span className="text-xs font-bold text-blue-900 uppercase">
              {lang === 'en' ? 'Net UPI Collections' : 'निव्वळ यूपीआय (UPI) जमा'}
            </span>
            <Badge className="bg-blue-600 text-[10px]">UPI / QR</Badge>
          </div>
          <div className="text-3xl font-extrabold text-blue-800 mt-2">
            {formatCurrency(eod.netUpiSettlement)}
          </div>
          <div className="text-xs text-blue-700 mt-1">
            POS UPI + Udhari UPI &minus; UPI Refunds
          </div>
          <p className="text-[11px] text-blue-600/90 mt-2">
            UPI Refunds Disbursed: {formatCurrency(eod.totalUpiRefundsDisbursed)}
          </p>
        </div>

        {/* Total Net Collections */}
        <div className="bg-slate-50 p-5 rounded-xl border flex flex-col justify-between">
          <div>
            <div className="flex justify-between items-start">
              <span className="text-xs font-bold text-slate-700 uppercase">
                {lang === 'en' ? 'Total Net Collections' : 'एकूण निव्वळ संकलन'}
              </span>
              <Badge variant="outline" className="text-[10px]">ALL TENDERS</Badge>
            </div>
            <div className="text-3xl font-extrabold text-slate-900 mt-2">
              {formatCurrency(eod.netTotalCollections)}
            </div>
            <div className="text-xs text-slate-500 mt-1">
              Gross Inflow: {formatCurrency(eod.totalGrossInflow)}
            </div>
          </div>
          <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t flex items-center justify-between">
            <span>Returned Goods Value:</span>
            <span className="font-semibold text-slate-700">{formatCurrency(eod.totalRecordedReturnAmount)}</span>
          </div>
        </div>
      </div>

      {/* Tender Breakdown Table */}
      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-lg flex items-center gap-2">
            <Coins className="w-5 h-5 text-blue-600" />
            {lang === 'en' ? 'Tender-Wise Collection & Movement Breakdown' : 'देयक पद्धतीनुसार सविस्तर वर्गीकरण'}
          </CardTitle>
          <CardDescription>
            {lang === 'en'
              ? 'Exact audit trail of transactions across Cash and UPI tenders.'
              : 'रोख आणि यूपीआय नुसार व्यवहारांची सविस्तर नोंद.'}
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="border rounded-lg overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                <tr>
                  <th className="px-4 py-3 border-b">Payment Method</th>
                  <th className="px-4 py-3 border-b text-center">Txn Count</th>
                  <th className="px-4 py-3 border-b text-right">POS Sales</th>
                  <th className="px-4 py-3 border-b text-right">Udhari Collected</th>
                  <th className="px-4 py-3 border-b text-right">Exchange Added</th>
                  <th className="px-4 py-3 border-b text-right">Refunds Disbursed</th>
                  <th className="px-4 py-3 border-b text-right font-bold">Net Recorded Movement</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {eod.tenders && eod.tenders.length > 0 ? (
                  eod.tenders.map((t, idx) => (
                    <tr key={idx} className="hover:bg-slate-50">
                      <td className="px-4 py-2.5 font-bold text-slate-900">
                        <Badge variant="outline" className="font-mono">
                          {t.paymentMethod}
                        </Badge>
                      </td>
                      <td className="px-4 py-2.5 text-center text-slate-600">{t.transactionCount}</td>
                      <td className="px-4 py-2.5 text-right font-medium text-slate-800">{formatCurrency(t.posSaleAmount)}</td>
                      <td className="px-4 py-2.5 text-right text-emerald-700 font-medium">{formatCurrency(t.udhariSettlementAmount)}</td>
                      <td className="px-4 py-2.5 text-right text-teal-700">{formatCurrency(t.exchangeAdditionAmount)}</td>
                      <td className="px-4 py-2.5 text-right text-rose-600">{formatCurrency(t.refundDisbursedAmount)}</td>
                      <td className="px-4 py-2.5 text-right font-bold text-blue-700 bg-blue-50/50">
                        {formatCurrency(t.netRecordedMovement)}
                      </td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={7} className="px-4 py-8 text-center text-slate-400">
                      No tender movements recorded for this date range.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
