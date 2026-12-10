import { useState, useEffect } from 'react'
import {
  Users,
  AlertCircle,
  Clock,
  Lock,
  Eye,
  EyeOff,
  Calculator,
  ShieldCheck,
  TrendingUp,
  CreditCard
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { getCustomerUdhariSummary } from '@/api/reports'
import type { CustomerUdhariSummaryDto } from '@/types/reports'
import { formatCurrency, formatIndianNumber, maskPhoneNumber } from './reportDateUtils'
import { CustomerLedgerModal } from '@/components/customer/CustomerLedgerModal'

interface CustomerUdhariViewProps {
  isOwnerOrAdmin: boolean
  lang?: 'en' | 'mr'
}

export function CustomerUdhariView({ isOwnerOrAdmin, lang = 'en' }: CustomerUdhariViewProps) {
  const [summary, setSummary] = useState<CustomerUdhariSummaryDto | null>(null)
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)
  const [showMaskedPhone, setShowMaskedPhone] = useState<boolean>(true)
  const [showKhataModal, setShowKhataModal] = useState<boolean>(false)

  useEffect(() => {
    if (isOwnerOrAdmin) {
      loadData()
    } else {
      setLoading(false)
    }
  }, [isOwnerOrAdmin])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    try {
      const data = await getCustomerUdhariSummary()
      setSummary(data)
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load customer udhari aging summary')
    } finally {
      setLoading(false)
    }
  }

  // Permission Gate
  if (!isOwnerOrAdmin) {
    return (
      <Card className="border-amber-200 bg-amber-50/30">
        <CardContent className="p-12 text-center space-y-3">
          <div className="mx-auto w-12 h-12 rounded-full bg-amber-100 flex items-center justify-center text-amber-700">
            <Lock className="w-6 h-6" />
          </div>
          <h3 className="text-lg font-bold text-slate-900">
            {lang === 'en' ? 'Owner Authorization Required' : 'फक्त दुकान मालकांसाठी'}
          </h3>
          <p className="text-sm text-slate-600 max-w-md mx-auto">
            {lang === 'en'
              ? 'Customer Udhari receivables, advances, and credit aging reports contain sensitive financial debtor information restricted to Shop Owners and Super Admins.'
              : 'ग्राहक उधारी आणि थकबाकी अहवाल संवेदनशील आर्थिक माहिती असल्याने फक्त मालकांसाठी उपलब्ध आहेत.'}
          </p>
        </CardContent>
      </Card>
    )
  }

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading customer udhari aging...' : 'उधारी विश्लेषण लोड होत आहे...'}</div>
        </CardContent>
      </Card>
    )
  }

  if (error) {
    return (
      <Card className="border-red-200 bg-red-50">
        <CardContent className="p-6 text-center text-red-700 flex items-center justify-center gap-2">
          <AlertCircle className="w-5 h-5" />
          <span>{error}</span>
        </CardContent>
      </Card>
    )
  }

  if (!summary) return null

  return (
    <div className="space-y-6">
      {/* Portfolio Mathematical Balance KPIs */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
        {/* Total Debtors */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Users className="w-3.5 h-3.5 text-blue-600" />
            {lang === 'en' ? 'Debtor Customers' : 'उधारी ग्राहक'}
          </span>
          <div className="text-2xl font-bold text-slate-900 mt-1">
            {formatIndianNumber(summary.totalCustomersWithDebt)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Active ledger accounts</div>
        </div>

        {/* Gross Receivables (D) */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <CreditCard className="w-3.5 h-3.5 text-amber-600" />
            {lang === 'en' ? 'Gross Receivables (D)' : 'एकूण येणे (D)'}
          </span>
          <div className="text-xl font-bold text-amber-700 mt-1">
            {formatCurrency(summary.totalOutstandingBalance)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Open ledger debits</div>
        </div>

        {/* Unapplied Advance (A) */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <TrendingUp className="w-3.5 h-3.5 text-emerald-600" />
            {lang === 'en' ? 'Customer Advances (A)' : 'अ‍ॅडव्हान्स जमा (A)'}
          </span>
          <div className="text-xl font-bold text-emerald-700 mt-1">
            {formatCurrency(summary.totalCustomerAdvance)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Unapplied ledger credits</div>
        </div>

        {/* Unallocated Balance (U) */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Calculator className="w-3.5 h-3.5 text-indigo-600" />
            {lang === 'en' ? 'Unallocated (U)' : 'अनिर्णित शिल्लक (U)'}
          </span>
          <div className="text-xl font-bold text-slate-800 mt-1">
            {formatCurrency(summary.agingUnallocatedBalance)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Positive balance residual</div>
        </div>

        {/* Discrepancy (Delta) */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <AlertCircle className="w-3.5 h-3.5 text-rose-600" />
            {lang === 'en' ? 'Discrepancy (Δ)' : 'मेळ फरक (Δ)'}
          </span>
          <div className="text-xl font-bold text-rose-700 mt-1">
            {formatCurrency(summary.totalReconciliationDiscrepancy)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5 flex items-center justify-between gap-2">
            <span>Signed reconciliation gap</span>
            <Button
              type="button"
              size="sm"
              variant="outline"
              onClick={() => setShowKhataModal(true)}
              className="h-6 px-2 text-[11px] text-indigo-700 border-indigo-200 hover:bg-indigo-50"
            >
              Manage Khata
            </Button>
          </div>
        </div>

      <CustomerLedgerModal
        isOpen={showKhataModal}
        onClose={() => {
          setShowKhataModal(false)
          loadData()
        }}
        tenantId={localStorage.getItem('tenant_id') || 'tenant-demo'}
      />

        {/* Net Portfolio Balance (B) */}
        <div className="bg-gradient-to-r from-blue-50 to-indigo-50 p-3.5 rounded-xl border border-blue-200 shadow-xs">
          <span className="text-xs font-bold text-blue-900 uppercase flex items-center gap-1">
            <ShieldCheck className="w-3.5 h-3.5 text-blue-700" />
            {lang === 'en' ? 'Net Portfolio (B)' : 'निव्वळ येणे बाकी (B)'}
          </span>
          <div className="text-xl font-extrabold text-blue-800 mt-1">
            {formatCurrency(summary.netPortfolioBalance)}
          </div>
          <div className="text-[11px] text-blue-600 mt-0.5 font-mono">B = D - A + U + Δ</div>
        </div>
      </div>

      {/* Accounting Identity Banner */}
      <div className="p-3 bg-blue-50/60 border border-blue-200 rounded-lg text-xs flex flex-col sm:flex-row justify-between sm:items-center gap-2">
        <div className="flex items-center gap-2 text-blue-900 font-medium">
          <Calculator className="w-4 h-4 text-blue-600 flex-shrink-0" />
          <span>
            <strong>Reconciled Identity:</strong> Net Portfolio Balance (₹{summary.netPortfolioBalance}) = Open Debits (₹{summary.totalOutstandingBalance}) &minus; Advances (₹{summary.totalCustomerAdvance}) + Unallocated (₹{summary.agingUnallocatedBalance}) + Discrepancy (₹{summary.totalReconciliationDiscrepancy})
          </span>
        </div>
        <Badge variant="outline" className="bg-white text-blue-700 border-blue-300 self-start sm:self-auto font-mono text-[10px]">
          Strict FIFO Reconciliation
        </Badge>
      </div>

      {/* Aging Distribution Cards */}
      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-lg flex items-center gap-2">
            <Clock className="w-5 h-5 text-blue-600" />
            {lang === 'en' ? 'FIFO Debt Aging Buckets' : 'थकबाकी कालावधी वर्गवारी (FIFO)'}
          </CardTitle>
          <CardDescription>
            {lang === 'en'
              ? 'Unpaid customer debits aged according to FIFO transaction settlement.'
              : 'ग्राहकांच्या थकबाकीचे मुदतीनुसार विश्लेषण.'}
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            <div className="p-3.5 bg-emerald-50/40 rounded-xl border border-emerald-200">
              <span className="text-xs font-bold text-emerald-800 uppercase">0 - 30 Days (Current)</span>
              <div className="text-2xl font-bold text-emerald-700 mt-1">
                {formatCurrency(summary.agingCurrent0To30Days)}
              </div>
              <div className="text-[11px] text-emerald-600 mt-0.5">Healthy repayment window</div>
            </div>

            <div className="p-3.5 bg-blue-50/40 rounded-xl border border-blue-200">
              <span className="text-xs font-bold text-blue-800 uppercase">31 - 60 Days</span>
              <div className="text-2xl font-bold text-blue-700 mt-1">
                {formatCurrency(summary.aging31To60Days)}
              </div>
              <div className="text-[11px] text-blue-600 mt-0.5">Moderate aging</div>
            </div>

            <div className="p-3.5 bg-amber-50/40 rounded-xl border border-amber-200">
              <span className="text-xs font-bold text-amber-800 uppercase">61 - 90 Days</span>
              <div className="text-2xl font-bold text-amber-700 mt-1">
                {formatCurrency(summary.aging61To90Days)}
              </div>
              <div className="text-[11px] text-amber-600 mt-0.5">Requires reminder call</div>
            </div>

            <div className="p-3.5 bg-rose-50/40 rounded-xl border border-rose-200">
              <span className="text-xs font-bold text-rose-800 uppercase">90+ Days (Overdue)</span>
              <div className="text-2xl font-bold text-rose-700 mt-1">
                {formatCurrency(summary.agingOver90Days)}
              </div>
              <div className="text-[11px] text-rose-600 mt-0.5">High credit risk / default</div>
            </div>
          </div>

          {/* Customer Aging Detail Table */}
          <div className="pt-2">
            <div className="flex justify-between items-center mb-3">
              <h4 className="text-sm font-bold text-slate-800">
                {lang === 'en' ? 'Debtor Ledger Accounts' : 'ग्राहक उधारी खाते यादी'}
              </h4>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setShowMaskedPhone(!showMaskedPhone)}
                className="h-7 text-xs"
              >
                {showMaskedPhone ? (
                  <span className="flex items-center gap-1.5 text-slate-600">
                    <Eye className="w-3.5 h-3.5" /> Show Full Phone Numbers
                  </span>
                ) : (
                  <span className="flex items-center gap-1.5 text-slate-600">
                    <EyeOff className="w-3.5 h-3.5" /> Mask Phone Numbers
                  </span>
                )}
              </Button>
            </div>

            {summary.topDebtors.length === 0 ? (
              <div className="text-center py-8 text-slate-400">
                {lang === 'en' ? 'No active debtor accounts in this shop.' : 'कोणतीही उधारी खाते आढळले नाहीत.'}
              </div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3 border-b">Customer Name</th>
                      <th className="px-4 py-3 border-b">Phone</th>
                      <th className="px-4 py-3 border-b text-right">Credit Limit</th>
                      <th className="px-4 py-3 border-b text-right">Outstanding (D)</th>
                      <th className="px-4 py-3 border-b text-right">0 - 30 D</th>
                      <th className="px-4 py-3 border-b text-right">31 - 60 D</th>
                      <th className="px-4 py-3 border-b text-right">61 - 90 D</th>
                      <th className="px-4 py-3 border-b text-right">90+ D</th>
                      <th className="px-4 py-3 border-b text-right">Advance (A)</th>
                      <th className="px-4 py-3 border-b text-right">Recon Gap (Δ)</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {summary.topDebtors.map(c => (
                      <tr key={c.customerId} className="hover:bg-slate-50">
                        <td className="px-4 py-2.5 font-semibold text-slate-900">{c.customerName}</td>
                        <td className="px-4 py-2.5 font-mono text-xs text-slate-600">
                          {showMaskedPhone ? maskPhoneNumber(c.customerPhone) : (c.customerPhone || '-')}
                        </td>
                        <td className="px-4 py-2.5 text-right text-slate-500 font-mono text-xs">
                          {c.creditLimit ? formatCurrency(c.creditLimit) : '-'}
                        </td>
                        <td className="px-4 py-2.5 text-right font-bold text-amber-700">
                          {formatCurrency(c.totalOutstanding)}
                        </td>
                        <td className="px-4 py-2.5 text-right text-emerald-700 font-mono text-xs">
                          {formatCurrency(c.current0To30)}
                        </td>
                        <td className="px-4 py-2.5 text-right text-blue-700 font-mono text-xs">
                          {formatCurrency(c.days31To60)}
                        </td>
                        <td className="px-4 py-2.5 text-right text-amber-600 font-mono text-xs">
                          {formatCurrency(c.days61To90)}
                        </td>
                        <td className="px-4 py-2.5 text-right text-rose-600 font-mono text-xs font-semibold">
                          {formatCurrency(c.daysOver90)}
                        </td>
                        <td className="px-4 py-2.5 text-right text-emerald-700 font-mono text-xs">
                          {c.unappliedAdvance ? formatCurrency(c.unappliedAdvance) : '-'}
                        </td>
                        <td className="px-4 py-2.5 text-right text-slate-600 font-mono text-xs">
                          {c.reconciliationDiscrepancy !== 0 ? formatCurrency(c.reconciliationDiscrepancy) : '₹0.00'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
