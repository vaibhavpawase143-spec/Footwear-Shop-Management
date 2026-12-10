import { useState, useEffect } from 'react'
import {
  TrendingUp,
  Receipt,
  IndianRupee,
  CreditCard,
  Percent,
  Clock,
  ArrowDownRight,
  ArrowUpRight,
  AlertCircle,
  BarChart2,
  Calendar,
  GitCompare,
  ArrowRight
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { getSalesOverview, getSalesTrend, getHourlyRush, getSalesComparison } from '@/api/reports'
import type {
  SalesOverviewDto,
  SalesTrendItemDto,
  HourlyRushItemDto,
  ComparativeSalesOverviewDto,
  ComparisonMode,
  ComparativeMetricDto
} from '@/types/reports'
import { formatCurrency, formatIndianNumber } from './reportDateUtils'

interface SalesAnalyticsViewProps {
  startDate?: string
  endDate?: string
  locationId?: number
  lang?: 'en' | 'mr'
}

type ActiveComparison = 'OFF' | ComparisonMode

export function SalesAnalyticsView({ startDate, endDate, locationId, lang = 'en' }: SalesAnalyticsViewProps) {
  const [overview, setOverview] = useState<SalesOverviewDto | null>(null)
  const [trend, setTrend] = useState<SalesTrendItemDto[]>([])
  const [rush, setRush] = useState<HourlyRushItemDto[]>([])
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)
  const [activeSubTab, setActiveSubTab] = useState<'trend' | 'rush' | 'comparison'>('trend')

  // Comparison State
  const [comparisonMode, setComparisonMode] = useState<ActiveComparison>('OFF')
  const [comparisonData, setComparisonData] = useState<ComparativeSalesOverviewDto | null>(null)
  const [comparisonLoading, setComparisonLoading] = useState<boolean>(false)
  const [comparisonError, setComparisonError] = useState<string | null>(null)

  useEffect(() => {
    loadData()
  }, [startDate, endDate, locationId])

  useEffect(() => {
    if (comparisonMode !== 'OFF') {
      loadComparison(comparisonMode)
      if (activeSubTab !== 'comparison' && activeSubTab !== 'rush') {
        setActiveSubTab('comparison')
      }
    } else {
      setComparisonData(null)
      setComparisonError(null)
      if (activeSubTab === 'comparison') {
        setActiveSubTab('trend')
      }
    }
  }, [comparisonMode, startDate, endDate, locationId])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    try {
      const [ovData, trData, rushData] = await Promise.all([
        getSalesOverview(startDate, endDate, locationId),
        getSalesTrend(startDate, endDate, locationId),
        getHourlyRush(startDate, endDate, locationId)
      ])
      setOverview(ovData)
      setTrend(trData || [])
      setRush(rushData || [])
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load sales analytics data')
    } finally {
      setLoading(false)
    }
  }

  const loadComparison = async (mode: ComparisonMode) => {
    setComparisonLoading(true)
    setComparisonError(null)
    try {
      const data = locationId !== undefined
        ? await getSalesComparison(startDate, endDate, mode, locationId)
        : await getSalesComparison(startDate, endDate, mode)
      setComparisonData(data)
    } catch (err: any) {
      setComparisonError(err?.response?.data?.message || 'Failed to load comparative analytics')
    } finally {
      setComparisonLoading(false)
    }
  }

  function renderGrowthBadge(metric: ComparativeMetricDto) {
    if (metric.status === 'NEW_ACTIVITY') {
      return (
        <Badge variant="outline" className="text-[10px] font-semibold bg-purple-50 text-purple-700 border-purple-200">
          {lang === 'en' ? 'New Activity' : 'नवीन नोंद'}
        </Badge>
      )
    }
    if (metric.status === 'NO_CHANGE') {
      return (
        <Badge variant="outline" className="text-[10px] font-semibold bg-slate-50 text-slate-600 border-slate-200">
          0.00% {lang === 'en' ? '(No Change)' : '(बदल नाही)'}
        </Badge>
      )
    }
    if (metric.status === 'NOT_APPLICABLE' || metric.percentageChange === null || metric.percentageChange === undefined) {
      return (
        <Badge variant="outline" className="text-[10px] font-semibold bg-amber-50 text-amber-700 border-amber-200">
          N/A
        </Badge>
      )
    }

    const isPositive = metric.percentageChange >= 0
    return (
      <Badge
        variant="outline"
        className={`text-[10px] font-semibold flex items-center gap-0.5 ${
          isPositive
            ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
            : 'bg-rose-50 text-rose-700 border-rose-200'
        }`}
      >
        {isPositive ? <ArrowUpRight className="w-3 h-3" /> : <ArrowDownRight className="w-3 h-3" />}
        {isPositive ? `+${metric.percentageChange.toFixed(2)}%` : `${metric.percentageChange.toFixed(2)}%`}
      </Badge>
    )
  }

  function formatDelta(delta: number, isCurrency: boolean = true) {
    const sign = delta > 0 ? '+' : ''
    if (isCurrency) {
      return `${sign}${formatCurrency(delta)}`
    }
    return `${sign}${formatIndianNumber(delta)}`
  }

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading sales analytics...' : 'विक्री विश्लेषण लोड होत आहे...'}</div>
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

  const maxBilling = trend.reduce((max, t) => Math.max(max, t.grossBilling || 0), 0) || 1
  const maxRushUnits = rush.reduce((max, r) => Math.max(max, r.unitsSold || 0), 0) || 1

  return (
    <div className="space-y-6">
      {/* Comparison Selector Control Bar */}
      <div className="bg-slate-50 border rounded-xl p-3 flex flex-col md:flex-row items-start md:items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <GitCompare className="w-4 h-4 text-blue-600" />
          <span className="text-xs font-semibold text-slate-700">
            {lang === 'en' ? 'Period Comparison:' : 'कालावधी तुलना:'}
          </span>
        </div>
        <div className="flex flex-wrap items-center gap-1.5 bg-slate-200/70 p-1 rounded-lg">
          <button
            type="button"
            onClick={() => setComparisonMode('OFF')}
            className={`px-2.5 py-1 text-xs font-medium rounded-md transition-colors ${
              comparisonMode === 'OFF'
                ? 'bg-white shadow-xs text-slate-900 font-semibold'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            {lang === 'en' ? 'Comparison Off' : 'तुलना बंद'}
          </button>
          <button
            type="button"
            onClick={() => setComparisonMode('PREVIOUS_PERIOD')}
            className={`px-2.5 py-1 text-xs font-medium rounded-md transition-colors ${
              comparisonMode === 'PREVIOUS_PERIOD'
                ? 'bg-blue-600 shadow-xs text-white font-semibold'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            {lang === 'en' ? 'Previous Period (PoP)' : 'मागील कालावधी'}
          </button>
          <button
            type="button"
            onClick={() => setComparisonMode('PREVIOUS_MONTH')}
            className={`px-2.5 py-1 text-xs font-medium rounded-md transition-colors ${
              comparisonMode === 'PREVIOUS_MONTH'
                ? 'bg-blue-600 shadow-xs text-white font-semibold'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            {lang === 'en' ? 'Previous Month (MoM)' : 'मागील महिना'}
          </button>
          <button
            type="button"
            onClick={() => setComparisonMode('SAME_PERIOD_LAST_YEAR')}
            className={`px-2.5 py-1 text-xs font-medium rounded-md transition-colors ${
              comparisonMode === 'SAME_PERIOD_LAST_YEAR'
                ? 'bg-blue-600 shadow-xs text-white font-semibold'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            {lang === 'en' ? 'Same Period Last Year (YoY)' : 'मागील वर्ष'}
          </button>
        </div>
      </div>

      {/* Comparison Active Status Banner */}
      {comparisonMode !== 'OFF' && comparisonData && (
        <div className="bg-blue-50 border border-blue-200 rounded-xl p-3 text-xs text-blue-900 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Badge className="bg-blue-600 text-white font-mono text-[10px]">
              {comparisonMode}
            </Badge>
            <span>
              {lang === 'en' ? 'Comparing sales with previous matching window' : 'मागील जुळणाऱ्या कालावधीशी तुलना दर्शवत आहे'}
            </span>
          </div>
          <div className="text-slate-600 text-[11px] flex items-center gap-1.5 font-mono">
            <span className="font-semibold text-blue-950">
              {comparisonData.currentPeriodStart ? comparisonData.currentPeriodStart.substring(0, 10) : ''}
            </span>
            <ArrowRight className="w-3 h-3 text-slate-400" />
            <span className="text-slate-500">
              Prior: {comparisonData.comparisonPeriodStart ? comparisonData.comparisonPeriodStart.substring(0, 10) : ''}
            </span>
          </div>
        </div>
      )}

      {/* Comparison Loading / Error Banner */}
      {comparisonLoading && (
        <div className="p-4 bg-slate-50 border rounded-xl text-center text-xs text-slate-500 flex items-center justify-center gap-2">
          <div className="animate-spin w-4 h-4 border-2 border-blue-600 border-t-transparent rounded-full"></div>
          <span>{lang === 'en' ? 'Calculating comparative metrics...' : 'तुलनात्मक मेट्रिक्स मोजत आहे...'}</span>
        </div>
      )}

      {comparisonError && (
        <div className="p-4 bg-red-50 border border-red-200 rounded-xl text-center text-xs text-red-700 flex items-center justify-center gap-2">
          <AlertCircle className="w-4 h-4" />
          <span>{comparisonError}</span>
        </div>
      )}

      {/* 5 Comparative KPI Cards (When Comparison is Active) */}
      {comparisonMode !== 'OFF' && comparisonData && !comparisonLoading && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
          {/* Gross Billing */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                  <IndianRupee className="w-3.5 h-3.5 text-slate-700" />
                  {lang === 'en' ? 'Gross Billing' : 'एकूण बिलिंग'}
                </span>
                {renderGrowthBadge(comparisonData.grossBilling)}
              </div>
              <div className="text-xl font-bold text-slate-900 mt-2">
                {formatCurrency(comparisonData.grossBilling.currentValue)}
              </div>
            </div>
            <div className="mt-2 pt-2 border-t text-[11px] text-slate-500 flex justify-between items-center">
              <span>Prior: {formatCurrency(comparisonData.grossBilling.comparisonValue)}</span>
              <span className={`font-medium ${comparisonData.grossBilling.absoluteDelta >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                {formatDelta(comparisonData.grossBilling.absoluteDelta, true)}
              </span>
            </div>
          </div>

          {/* Invoices */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                  <Receipt className="w-3.5 h-3.5 text-blue-600" />
                  {lang === 'en' ? 'Invoices' : 'पावत्या'}
                </span>
                {renderGrowthBadge(comparisonData.invoiceCount)}
              </div>
              <div className="text-xl font-bold text-slate-900 mt-2">
                {formatIndianNumber(comparisonData.invoiceCount.currentValue)}
              </div>
            </div>
            <div className="mt-2 pt-2 border-t text-[11px] text-slate-500 flex justify-between items-center">
              <span>Prior: {formatIndianNumber(comparisonData.invoiceCount.comparisonValue)}</span>
              <span className={`font-medium ${comparisonData.invoiceCount.absoluteDelta >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                {formatDelta(comparisonData.invoiceCount.absoluteDelta, false)} bills
              </span>
            </div>
          </div>

          {/* Average Order Value (AOV) */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                  <TrendingUp className="w-3.5 h-3.5 text-blue-600" />
                  {lang === 'en' ? 'Avg Order (AOV)' : 'सरासरी बिल'}
                </span>
                {renderGrowthBadge(comparisonData.averageOrderValue)}
              </div>
              <div className="text-xl font-bold text-blue-900 mt-2">
                {formatCurrency(comparisonData.averageOrderValue.currentValue)}
              </div>
            </div>
            <div className="mt-2 pt-2 border-t text-[11px] text-slate-500 flex justify-between items-center">
              <span>Prior: {formatCurrency(comparisonData.averageOrderValue.comparisonValue)}</span>
              <span className={`font-medium ${comparisonData.averageOrderValue.absoluteDelta >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                {formatDelta(comparisonData.averageOrderValue.absoluteDelta, true)}
              </span>
            </div>
          </div>

          {/* Actual Collections */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                  <CreditCard className="w-3.5 h-3.5 text-emerald-600" />
                  {lang === 'en' ? 'Collections' : 'जमा रक्कम'}
                </span>
                {renderGrowthBadge(comparisonData.actualCollections)}
              </div>
              <div className="text-xl font-bold text-emerald-700 mt-2">
                {formatCurrency(comparisonData.actualCollections.currentValue)}
              </div>
            </div>
            <div className="mt-2 pt-2 border-t text-[11px] text-slate-500 flex justify-between items-center">
              <span>Prior: {formatCurrency(comparisonData.actualCollections.comparisonValue)}</span>
              <span className={`font-medium ${comparisonData.actualCollections.absoluteDelta >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                {formatDelta(comparisonData.actualCollections.absoluteDelta, true)}
              </span>
            </div>
          </div>

          {/* Net Billing Value */}
          <div className="bg-blue-50/60 p-3.5 rounded-xl border border-blue-200 shadow-xs flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-blue-950 uppercase">
                  {lang === 'en' ? 'Net Billing' : 'निव्वळ बिलिंग'}
                </span>
                {renderGrowthBadge(comparisonData.netBillingValue)}
              </div>
              <div className="text-xl font-extrabold text-blue-800 mt-2">
                {formatCurrency(comparisonData.netBillingValue.currentValue)}
              </div>
            </div>
            <div className="mt-2 pt-2 border-t border-blue-100 text-[11px] text-blue-900 flex justify-between items-center">
              <span>Prior: {formatCurrency(comparisonData.netBillingValue.comparisonValue)}</span>
              <span className={`font-medium ${comparisonData.netBillingValue.absoluteDelta >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                {formatDelta(comparisonData.netBillingValue.absoluteDelta, true)}
              </span>
            </div>
          </div>
        </div>
      )}

      {/* 11 Overview KPIs (Always available as comprehensive baseline) */}
      {overview && (
        <div className="space-y-3">
          <div className="grid grid-cols-2 md:grid-cols-4 lg:grid-cols-6 gap-3">
            {/* Total Invoices */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <Receipt className="w-3.5 h-3.5 text-blue-600" />
                {lang === 'en' ? 'Invoices' : 'पावत्या'}
              </span>
              <div className="text-2xl font-bold text-slate-900 mt-1">
                {formatIndianNumber(overview.totalInvoices)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Completed bills</div>
            </div>

            {/* Gross Billing */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <IndianRupee className="w-3.5 h-3.5 text-slate-700" />
                {lang === 'en' ? 'Gross Billing' : 'एकूण बिलिंग'}
              </span>
              <div className="text-xl font-bold text-slate-900 mt-1">
                {formatCurrency(overview.grossBillingAmount)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Total invoice value</div>
            </div>

            {/* Discounts */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <Percent className="w-3.5 h-3.5 text-amber-600" />
                {lang === 'en' ? 'Discounts' : 'सवलत'}
              </span>
              <div className="text-xl font-bold text-amber-700 mt-1">
                {formatCurrency(overview.discountTotal)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Given at checkout</div>
            </div>

            {/* Taxable Sales */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <BarChart2 className="w-3.5 h-3.5 text-indigo-600" />
                {lang === 'en' ? 'Taxable Sales' : 'करपात्र विक्री'}
              </span>
              <div className="text-xl font-bold text-slate-900 mt-1">
                {formatCurrency(overview.taxableSalesValue)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Pre-tax base value</div>
            </div>

            {/* Output Tax (GST) */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <IndianRupee className="w-3.5 h-3.5 text-purple-600" />
                {lang === 'en' ? 'GST Collected' : 'जीएसटी कर'}
              </span>
              <div className="text-xl font-bold text-purple-800 mt-1">
                {formatCurrency(overview.outputTaxTotal)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">CGST + SGST + IGST</div>
            </div>

            {/* Collections Received */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <CreditCard className="w-3.5 h-3.5 text-emerald-600" />
                {lang === 'en' ? 'Collections' : 'रोख/ऑनलाइन जमा'}
              </span>
              <div className="text-xl font-bold text-emerald-700 mt-1">
                {formatCurrency(overview.actualCollections)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Immediate payments</div>
            </div>

            {/* Customer Due (Credit) */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <AlertCircle className="w-3.5 h-3.5 text-red-600" />
                {lang === 'en' ? 'Customer Due' : 'उधारी शिल्लक'}
              </span>
              <div className="text-xl font-bold text-red-700 mt-1">
                {formatCurrency(overview.outstandingDueAmount)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Unpaid invoice credit</div>
            </div>

            {/* Refunds Disbursed */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <ArrowDownRight className="w-3.5 h-3.5 text-rose-600" />
                {lang === 'en' ? 'Refunds Disbursed' : 'परतावा रोख'}
              </span>
              <div className="text-xl font-bold text-rose-700 mt-1">
                {formatCurrency(overview.totalRefunds)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Customer returns</div>
            </div>

            {/* Exchanges Addition */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <ArrowUpRight className="w-3.5 h-3.5 text-teal-600" />
                {lang === 'en' ? 'Exchanges Extra' : 'देवाणघेवाण फरक'}
              </span>
              <div className="text-xl font-bold text-teal-700 mt-1">
                {formatCurrency(overview.additionalExchangesReceived)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Upgrades received</div>
            </div>

            {/* Average Order Value (AOV) */}
            <div className="bg-white p-3.5 rounded-xl border shadow-xs">
              <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
                <TrendingUp className="w-3.5 h-3.5 text-blue-600" />
                {lang === 'en' ? 'Avg Order (AOV)' : 'सरासरी बिल मूल्य'}
              </span>
              <div className="text-xl font-bold text-blue-900 mt-1">
                {formatCurrency(overview.averageInvoiceValue)}
              </div>
              <div className="text-[11px] text-slate-400 mt-0.5">Per invoice avg</div>
            </div>

            {/* Net Billing Activity (Special Highlight) */}
            <div className="col-span-2 bg-gradient-to-r from-blue-50 to-indigo-50 p-3.5 rounded-xl border border-blue-200 shadow-xs">
              <div className="flex justify-between items-start">
                <span className="text-xs font-bold text-blue-900 uppercase">
                  {lang === 'en' ? 'Net Billing Value' : 'निव्वळ बिलिंग मूल्य'}
                </span>
                <Badge variant="outline" className="text-[10px] bg-white text-blue-700 border-blue-300">
                  Transaction-Period Net Billing Activity
                </Badge>
              </div>
              <div className="text-2xl font-extrabold text-blue-800 mt-1">
                {formatCurrency(overview.netBillingValue)}
              </div>
              <div className="text-[11px] text-blue-600 mt-0.5">
                Gross Billing ({formatCurrency(overview.grossBillingAmount)}) &minus; Refunds ({formatCurrency(overview.totalRefunds)}) + Exchanges ({formatCurrency(overview.additionalExchangesReceived)})
              </div>
            </div>
          </div>

          {/* Audit / COGS & Profit Bar */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
            <div className="p-2.5 bg-slate-50 border rounded-lg flex items-center justify-between gap-2 text-slate-600">
              <div className="flex items-center gap-2">
                <Badge variant="secondary" className="font-mono text-[10px]">
                  {overview.cogsStatus || 'UNSUPPORTED_DATA_GAP'}
                </Badge>
                <span>{overview.cogsMessage}</span>
              </div>
              {overview.cogsStatus === 'AVAILABLE' && (
                <span className="font-bold text-slate-900 whitespace-nowrap">
                  COGS: ₹{Number(overview.totalCogs || 0).toFixed(2)}
                </span>
              )}
            </div>
            <div className="p-2.5 bg-slate-50 border rounded-lg flex items-center justify-between gap-2 text-slate-600">
              <div className="flex items-center gap-2">
                <Badge variant="secondary" className="font-mono text-[10px]">
                  {overview.profitStatus || 'UNSUPPORTED_DATA_GAP'}
                </Badge>
                <span>{overview.profitMessage}</span>
              </div>
              {overview.profitStatus === 'AVAILABLE' && (
                <span className="font-bold text-emerald-700 whitespace-nowrap">
                  Gross: ₹{Number(overview.grossProfit || 0).toFixed(2)} | Exp: ₹{Number(overview.totalExpenses || 0).toFixed(2)} | Net: ₹{Number(overview.netProfit || 0).toFixed(2)}
                </span>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Sub Tabs: Daily Trend, Comparison Overlay, Hourly Rush */}
      <Card>
        <CardHeader className="pb-3">
          <div className="flex flex-col sm:flex-row justify-between sm:items-center gap-3">
            <div>
              <CardTitle className="text-lg flex items-center gap-2">
                <TrendingUp className="w-5 h-5 text-blue-600" />
                {lang === 'en' ? 'Sales Dynamics & Trend Analysis' : 'विक्री गती आणि कल विश्लेषण'}
              </CardTitle>
              <CardDescription>
                {lang === 'en' 
                  ? 'Visual representation of daily billing trends, period comparisons, and store rush hours.' 
                  : 'दैनिक विक्री कल, कालावधी तुलना आणि गर्दीच्या तासांचे दृश्य सादरीकरण.'}
              </CardDescription>
            </div>
            <div className="flex flex-wrap bg-slate-100 p-1 rounded-lg self-start">
              <button
                type="button"
                onClick={() => setActiveSubTab('trend')}
                className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                  activeSubTab === 'trend' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <span className="flex items-center gap-1.5">
                  <Calendar className="w-3.5 h-3.5" />
                  {lang === 'en' ? 'Daily Trend' : 'दैनिक कल'}
                </span>
              </button>
              {comparisonMode !== 'OFF' && (
                <button
                  type="button"
                  onClick={() => setActiveSubTab('comparison')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    activeSubTab === 'comparison' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  <span className="flex items-center gap-1.5">
                    <GitCompare className="w-3.5 h-3.5" />
                    {lang === 'en' ? 'Dual Trend Overlay' : 'तुलनात्मक कल'}
                  </span>
                </button>
              )}
              <button
                type="button"
                onClick={() => setActiveSubTab('rush')}
                className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                  activeSubTab === 'rush' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <span className="flex items-center gap-1.5">
                  <Clock className="w-3.5 h-3.5" />
                  {lang === 'en' ? 'Hourly Rush Hours' : 'गर्दीचे तास (0-23)'}
                </span>
              </button>
            </div>
          </div>
        </CardHeader>
        <CardContent>
          {/* SubTab 1: Single Daily Trend */}
          {activeSubTab === 'trend' && (
            <div className="space-y-4">
              {trend.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  {lang === 'en' ? 'No daily sales transactions recorded in this period.' : 'या कालावधीत कोणतीही विक्री नोंद आढळली नाही.'}
                </div>
              ) : (
                <>
                  {/* Visual Trend Bars */}
                  <div className="space-y-2 bg-slate-50 p-4 rounded-xl border">
                    <div className="text-xs font-semibold text-slate-500 uppercase mb-2">
                      {lang === 'en' ? 'Billing Distribution per Day' : 'प्रति दिवस बिलिंग वितरण'}
                    </div>
                    {trend.map((t, i) => {
                      const pct = Math.round(((t.grossBilling || 0) / maxBilling) * 100)
                      return (
                        <div key={i} className="flex items-center gap-3 text-xs">
                          <span className="font-mono w-24 text-slate-600">{t.periodBucket}</span>
                          <div className="flex-1 bg-slate-200 rounded-full h-4 overflow-hidden relative">
                            <div
                              className="bg-blue-600 h-full rounded-full transition-all duration-300"
                              style={{ width: `${Math.max(pct, 2)}%` }}
                            ></div>
                          </div>
                          <span className="font-semibold text-slate-900 w-28 text-right">
                            {formatCurrency(t.grossBilling)}
                          </span>
                          <span className="text-slate-500 text-[11px] w-20 text-right">
                            ({t.invoiceCount} bills)
                          </span>
                        </div>
                      )
                    })}
                  </div>

                  {/* Daily Summary Table */}
                  <div className="border rounded-lg overflow-x-auto">
                    <table className="w-full text-sm text-left">
                      <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                        <tr>
                          <th className="px-4 py-3 border-b">Period (IST)</th>
                          <th className="px-4 py-3 border-b text-center">Invoices</th>
                          <th className="px-4 py-3 border-b text-right">Gross Billing</th>
                          <th className="px-4 py-3 border-b text-right">Taxable Amount</th>
                          <th className="px-4 py-3 border-b text-right">GST Collected</th>
                          <th className="px-4 py-3 border-b text-right">Immediate Paid</th>
                          <th className="px-4 py-3 border-b text-right">Due / Credit</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {trend.map((t, idx) => (
                          <tr key={idx} className="hover:bg-slate-50">
                            <td className="px-4 py-2.5 font-medium font-mono text-slate-800">{t.periodBucket}</td>
                            <td className="px-4 py-2.5 text-center">{formatIndianNumber(t.invoiceCount)}</td>
                            <td className="px-4 py-2.5 text-right font-semibold text-slate-900">{formatCurrency(t.grossBilling)}</td>
                            <td className="px-4 py-2.5 text-right text-slate-700">{formatCurrency(t.taxableAmount)}</td>
                            <td className="px-4 py-2.5 text-right text-purple-700">{formatCurrency(t.taxAmount)}</td>
                            <td className="px-4 py-2.5 text-right text-emerald-700 font-medium">{formatCurrency(t.paidAmount)}</td>
                            <td className="px-4 py-2.5 text-right text-red-600 font-medium">{formatCurrency(t.dueAmount)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </>
              )}
            </div>
          )}

          {/* SubTab 2: Comparative Dual-Series Trend Overlay */}
          {activeSubTab === 'comparison' && comparisonData && (
            <div className="space-y-4">
              <div className="flex items-center justify-between text-xs text-slate-600 bg-slate-50 p-3 rounded-lg border">
                <div className="flex items-center gap-4">
                  <div className="flex items-center gap-1.5">
                    <span className="w-3 h-3 rounded-sm bg-blue-600 inline-block"></span>
                    <span className="font-semibold text-slate-900">
                      {lang === 'en' ? 'Current Period' : 'चालू कालावधी'}
                    </span>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <span className="w-3 h-3 rounded-sm bg-slate-400 inline-block"></span>
                    <span className="font-semibold text-slate-700">
                      {lang === 'en' ? 'Comparison Period' : 'तुलना कालावधी'}
                    </span>
                  </div>
                </div>
                <span className="text-[11px] text-slate-500 font-mono">
                  Mode: {comparisonData.comparisonMode}
                </span>
              </div>

              {/* Combined Day-by-Day Comparative Table */}
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3 border-b text-center">Day #</th>
                      <th className="px-4 py-3 border-b">Current Date</th>
                      <th className="px-4 py-3 border-b text-right">Current Gross</th>
                      <th className="px-4 py-3 border-b">Comparison Date</th>
                      <th className="px-4 py-3 border-b text-right">Comparison Gross</th>
                      <th className="px-4 py-3 border-b text-right">Delta (₹)</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {Array.from({
                      length: Math.max(
                        comparisonData.currentTrend?.length || 0,
                        comparisonData.comparisonTrend?.length || 0
                      )
                    }).map((_, idx) => {
                      const cur = comparisonData.currentTrend?.[idx]
                      const comp = comparisonData.comparisonTrend?.[idx]
                      const curGross = cur?.grossBilling || 0
                      const compGross = comp?.grossBilling || 0
                      const delta = curGross - compGross

                      return (
                        <tr key={idx} className="hover:bg-slate-50 text-xs">
                          <td className="px-4 py-2.5 text-center font-mono font-medium text-slate-500">
                            Day {idx + 1}
                          </td>
                          <td className="px-4 py-2.5 font-mono text-blue-900 font-medium">
                            {cur?.periodBucket || '—'}
                          </td>
                          <td className="px-4 py-2.5 text-right font-semibold text-slate-900">
                            {cur ? formatCurrency(curGross) : '—'}
                          </td>
                          <td className="px-4 py-2.5 font-mono text-slate-600">
                            {comp?.periodBucket || '—'}
                          </td>
                          <td className="px-4 py-2.5 text-right text-slate-600">
                            {comp ? formatCurrency(compGross) : '—'}
                          </td>
                          <td className={`px-4 py-2.5 text-right font-semibold ${delta >= 0 ? 'text-emerald-700' : 'text-rose-700'}`}>
                            {formatDelta(delta, true)}
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* SubTab 3: Hourly Rush */}
          {activeSubTab === 'rush' && (
            <div className="space-y-4">
              {rush.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  {lang === 'en' ? 'No hourly rush data recorded.' : 'गर्दीच्या तासांची कोणतीही नोंद नाही.'}
                </div>
              ) : (
                <>
                  {/* Hourly Rush Chart */}
                  <div className="space-y-2 bg-slate-50 p-4 rounded-xl border">
                    <div className="text-xs font-semibold text-slate-500 uppercase mb-2">
                      {lang === 'en' ? 'Peak Store Rush Hours (Units Sold)' : 'गर्दीचे तास (विक्री केलेले युनिट्स)'}
                    </div>
                    {rush.map((r, i) => {
                      const pct = maxRushUnits > 0 ? Math.round(((r.unitsSold || 0) / maxRushUnits) * 100) : 0
                      return (
                        <div key={i} className="flex items-center gap-3 text-xs">
                          <span className="font-mono w-28 text-slate-700">{r.timeSlotLabel || `${r.hourOfDay}:00`}</span>
                          <div className="flex-1 bg-slate-200 rounded-full h-4 overflow-hidden relative">
                            <div
                              className="bg-amber-500 h-full rounded-full transition-all duration-300"
                              style={{ width: r.unitsSold > 0 ? `${Math.max(pct, 2)}%` : '0%' }}
                            ></div>
                          </div>
                          <span className="font-semibold text-slate-900 w-24 text-right">
                            {formatIndianNumber(r.unitsSold)} units
                          </span>
                          <span className="text-slate-600 w-28 text-right font-mono">
                            {formatCurrency(r.billingAmount)}
                          </span>
                          <span className="text-slate-400 text-[11px] w-16 text-right">
                            {r.invoiceCount} bills
                          </span>
                        </div>
                      )
                    })}
                  </div>

                  {/* Hourly Table */}
                  <div className="border rounded-lg overflow-x-auto">
                    <table className="w-full text-sm text-left">
                      <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                        <tr>
                          <th className="px-4 py-3 border-b">Hour Slot</th>
                          <th className="px-4 py-3 border-b text-center">Bills Count</th>
                          <th className="px-4 py-3 border-b text-center">Units Sold</th>
                          <th className="px-4 py-3 border-b text-right">Total Billing Amount</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {rush.map((r, idx) => (
                          <tr key={idx} className="hover:bg-slate-50">
                            <td className="px-4 py-2.5 font-medium font-mono text-slate-800">{r.timeSlotLabel}</td>
                            <td className="px-4 py-2.5 text-center">{formatIndianNumber(r.invoiceCount)}</td>
                            <td className="px-4 py-2.5 text-center font-semibold text-amber-700">{formatIndianNumber(r.unitsSold)}</td>
                            <td className="px-4 py-2.5 text-right font-semibold text-slate-900">{formatCurrency(r.billingAmount)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </>
              )}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
