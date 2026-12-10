import { useState, useEffect } from 'react'
import {
  Users,
  Trophy,
  Receipt,
  IndianRupee,
  ShoppingBag,
  RotateCcw,
  ArrowUpDown,
  AlertCircle,
  ShieldAlert,
  FileSpreadsheet,
  FileText
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { getSalespersonPerformance, exportStaffPerformanceExcel, exportStaffPerformancePdf } from '@/api/reports'
import type { StaffPerformanceReportDto } from '@/types/reports'
import { formatCurrency, formatIndianNumber, downloadReportBlob } from './reportDateUtils'

interface StaffPerformanceViewProps {
  startDate?: string
  endDate?: string
  lang?: 'en' | 'mr'
}

type SortField = 'grossBilling' | 'completedInvoices' | 'unitsSold' | 'averageOrderValue'

export function StaffPerformanceView({ startDate, endDate, lang = 'en' }: StaffPerformanceViewProps) {
  const [report, setReport] = useState<StaffPerformanceReportDto | null>(null)
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)
  const [isAccessDenied, setIsAccessDenied] = useState<boolean>(false)
  const [sortBy, setSortBy] = useState<SortField>('grossBilling')
  const [sortOrder, setSortOrder] = useState<'asc' | 'desc'>('desc')

  useEffect(() => {
    loadData()
  }, [startDate, endDate])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    setIsAccessDenied(false)
    try {
      const data = await getSalespersonPerformance(startDate, endDate)
      setReport(data)
    } catch (err: any) {
      if (err?.response?.status === 403) {
        setIsAccessDenied(true)
      } else {
        setError(err?.response?.data?.message || 'Failed to load staff performance data')
      }
    } finally {
      setLoading(false)
    }
  }

  const handleSort = (field: SortField) => {
    if (sortBy === field) {
      setSortOrder(prev => (prev === 'asc' ? 'desc' : 'asc'))
    } else {
      setSortBy(field)
      setSortOrder('desc')
    }
  }

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading staff performance...' : 'कर्मचारी कामगिरी माहिती लोड होत आहे...'}</div>
        </CardContent>
      </Card>
    )
  }

  if (isAccessDenied) {
    return (
      <Card className="border-amber-200 bg-amber-50">
        <CardContent className="p-8 text-center text-amber-800 space-y-2">
          <div className="flex justify-center">
            <ShieldAlert className="w-8 h-8 text-amber-600" />
          </div>
          <div className="font-semibold text-base">
            {lang === 'en' ? 'Permission Denied' : 'परवानगी नाकारली'}
          </div>
          <div className="text-xs text-amber-700 max-w-md mx-auto">
            {lang === 'en'
              ? 'You do not have permission to view staff sales performance reports. Please contact your shop administrator to enable Sales Reports permission.'
              : 'आपल्याला कर्मचारी विक्री कामगिरी अहवाल पाहण्याची परवानगी नाही. कृपया विक्री अहवाल परवानगी मिळवण्यासाठी दुकान प्रशासकाशी संपर्क साधा.'}
          </div>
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

  if (!report || !report.salespersons || report.salespersons.length === 0) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-400">
          {lang === 'en' ? 'No sales performance records found in this period.' : 'या कालावधीत कोणतीही कर्मचारी विक्री नोंद आढळली नाही.'}
        </CardContent>
      </Card>
    )
  }

  // Sort Salespersons
  const sortedStaff = [...report.salespersons].sort((a, b) => {
    let valA = a[sortBy] || 0
    let valB = b[sortBy] || 0
    if (sortOrder === 'asc') {
      return valA > valB ? 1 : -1
    }
    return valA < valB ? 1 : -1
  })

  const isTenantWide = report.scope === 'TENANT_WIDE'

  const handleExport = async (format: 'excel' | 'pdf') => {
    try {
      const blob = format === 'excel'
        ? await exportStaffPerformanceExcel(startDate, endDate)
        : await exportStaffPerformancePdf(startDate, endDate)
      downloadReportBlob(blob, `staff_performance.${format === 'excel' ? 'xlsx' : 'pdf'}`)
    } catch (err: any) {
      setError(err?.response?.data?.message || `Failed to export ${format.toUpperCase()}`)
    }
  }

  return (
    <div className="space-y-6">
      {/* Export Toolbar */}
      <div className="flex justify-end gap-2">
        <Button size="sm" variant="outline" onClick={() => handleExport('excel')} className="gap-1.5">
          <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-600" />
          {lang === 'en' ? 'Export Excel' : 'एक्सेल डाउनलोड'}
        </Button>
        <Button size="sm" variant="outline" onClick={() => handleExport('pdf')} className="gap-1.5">
          <FileText className="w-3.5 h-3.5 text-rose-600" />
          {lang === 'en' ? 'Export PDF' : 'पीडीएफ डाउनलोड'}
        </Button>
      </div>
      {/* Scope Notice Banner */}
      {!isTenantWide && (
        <div className="bg-blue-50 border border-blue-200 rounded-xl p-3 text-xs text-blue-900 flex items-center gap-2">
          <Badge className="bg-blue-600 text-white font-mono text-[10px]">
            {lang === 'en' ? 'Self View' : 'स्वतःचे विश्लेषण'}
          </Badge>
          <span>
            {lang === 'en' 
              ? 'Showing only your personal sales performance metrics and counter activities.' 
              : 'केवळ आपली वैयक्तिक विक्री कामगिरी आणि काउंटर कामकाज दर्शवत आहे.'}
          </span>
        </div>
      )}

      {/* Tenant-Wide Performance Summary Cards */}
      {isTenantWide && (
        <div className="grid grid-cols-2 md:grid-cols-5 gap-3">
          {/* Total Attributed Sales */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs">
            <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
              <IndianRupee className="w-3.5 h-3.5 text-slate-700" />
              {lang === 'en' ? 'Attributed Sales' : 'एकूण विक्री'}
            </span>
            <div className="text-xl font-bold text-slate-900 mt-1">
              {formatCurrency(report.totalAttributedSales || 0)}
            </div>
            <div className="text-[11px] text-slate-400 mt-0.5">Shop-wide billing</div>
          </div>

          {/* Completed Invoices */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs">
            <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
              <Receipt className="w-3.5 h-3.5 text-blue-600" />
              {lang === 'en' ? 'Invoices' : 'पावत्या'}
            </span>
            <div className="text-xl font-bold text-slate-900 mt-1">
              {formatIndianNumber(report.totalCompletedInvoices || 0)}
            </div>
            <div className="text-[11px] text-slate-400 mt-0.5">Completed bills</div>
          </div>

          {/* Total Units Sold */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs">
            <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
              <ShoppingBag className="w-3.5 h-3.5 text-emerald-600" />
              {lang === 'en' ? 'Units Sold' : 'विक्री युनिट्स'}
            </span>
            <div className="text-xl font-bold text-emerald-700 mt-1">
              {formatIndianNumber(report.totalUnitsSold || 0)}
            </div>
            <div className="text-[11px] text-slate-400 mt-0.5">Pairs / items</div>
          </div>

          {/* Active Salespersons */}
          <div className="bg-white p-3.5 rounded-xl border shadow-xs">
            <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
              <Users className="w-3.5 h-3.5 text-purple-600" />
              {lang === 'en' ? 'Active Staff' : 'सक्रिय कर्मचारी'}
            </span>
            <div className="text-xl font-bold text-purple-800 mt-1">
              {report.activeSalespersonCount || 0}
            </div>
            <div className="text-[11px] text-slate-400 mt-0.5">With sales in period</div>
          </div>

          {/* Top Performer Highlight */}
          <div className="col-span-2 md:col-span-1 bg-gradient-to-r from-amber-50 to-orange-50 p-3.5 rounded-xl border border-amber-200 shadow-xs">
            <span className="text-xs font-bold text-amber-800 uppercase flex items-center gap-1">
              <Trophy className="w-3.5 h-3.5 text-amber-600" />
              {lang === 'en' ? 'Top Performer' : 'सर्वोत्तम कर्मचारी'}
            </span>
            <div className="text-base font-extrabold text-amber-950 mt-1 truncate">
              {report.topPerformerName || 'N/A'}
            </div>
            <div className="text-[11px] text-amber-700 mt-0.5 font-medium">
              {report.topPerformerBilling ? formatCurrency(report.topPerformerBilling) : '—'}
            </div>
          </div>
        </div>
      )}

      {/* Salesperson Performance Leaderboard Table */}
      <Card>
        <CardHeader className="pb-3">
          <div className="flex flex-col sm:flex-row justify-between sm:items-center gap-2">
            <div>
              <CardTitle className="text-lg flex items-center gap-2">
                <Users className="w-5 h-5 text-blue-600" />
                {lang === 'en' ? 'Salesperson Performance Table' : 'कर्मचारी विक्री कामगिरी तक्ता'}
              </CardTitle>
              <CardDescription>
                {lang === 'en'
                  ? 'Detailed breakdown of sales revenue, invoice volume, units sold, and original sales-origin returns.'
                  : 'विक्री महसूल, पावती संख्या, युनिट्स आणि मूळ विक्री परताव्यांचे तपशीलवार विश्लेषण.'}
              </CardDescription>
            </div>
            <div className="text-xs text-slate-500 font-medium">
              {lang === 'en' ? 'Sort by:' : 'क्रमवारी:'}{' '}
              <span className="font-semibold text-blue-600 uppercase">{sortBy}</span> ({sortOrder})
            </div>
          </div>
        </CardHeader>
        <CardContent>
          <div className="border rounded-lg overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                <tr>
                  <th className="px-4 py-3 border-b text-center">#</th>
                  <th className="px-4 py-3 border-b">
                    {lang === 'en' ? 'Salesperson Name' : 'कर्मचाऱ्याचे नाव'}
                  </th>
                  <th
                    className="px-4 py-3 border-b text-center cursor-pointer hover:bg-slate-200 transition-colors"
                    onClick={() => handleSort('completedInvoices')}
                  >
                    <span className="flex items-center justify-center gap-1">
                      {lang === 'en' ? 'Invoices' : 'पावत्या'}
                      <ArrowUpDown className="w-3 h-3 text-slate-400" />
                    </span>
                  </th>
                  <th
                    className="px-4 py-3 border-b text-center cursor-pointer hover:bg-slate-200 transition-colors"
                    onClick={() => handleSort('unitsSold')}
                  >
                    <span className="flex items-center justify-center gap-1">
                      {lang === 'en' ? 'Units Sold' : 'विक्री युनिट्स'}
                      <ArrowUpDown className="w-3 h-3 text-slate-400" />
                    </span>
                  </th>
                  <th
                    className="px-4 py-3 border-b text-right cursor-pointer hover:bg-slate-200 transition-colors"
                    onClick={() => handleSort('grossBilling')}
                  >
                    <span className="flex items-center justify-end gap-1">
                      {lang === 'en' ? 'Gross Billing' : 'एकूण बिलिंग'}
                      <ArrowUpDown className="w-3 h-3 text-slate-400" />
                    </span>
                  </th>
                  <th
                    className="px-4 py-3 border-b text-right cursor-pointer hover:bg-slate-200 transition-colors"
                    onClick={() => handleSort('averageOrderValue')}
                  >
                    <span className="flex items-center justify-end gap-1">
                      {lang === 'en' ? 'AOV' : 'सरासरी बिल'}
                      <ArrowUpDown className="w-3 h-3 text-slate-400" />
                    </span>
                  </th>
                  <th className="px-4 py-3 border-b text-center">
                    {lang === 'en' ? 'Cohort Returns' : 'बॅच परतावा'}
                  </th>
                  <th className="px-4 py-3 border-b text-center">
                    {lang === 'en' ? 'Cohort Return Rate' : 'परतावा दर (बॅच)'}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {sortedStaff.map((s, idx) => (
                  <tr key={s.staffId || `unassigned-${idx}`} className="hover:bg-slate-50 text-xs">
                    <td className="px-4 py-3 text-center font-mono font-medium text-slate-500">
                      {idx + 1}
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-slate-900">{s.staffName}</span>
                        {s.attributionType === 'UNASSIGNED' && (
                          <Badge variant="outline" className="text-[10px] bg-slate-100 text-slate-600">
                            {lang === 'en' ? 'Unassigned' : 'अनिर्देशित'}
                          </Badge>
                        )}
                      </div>
                    </td>
                    <td className="px-4 py-3 text-center font-medium text-slate-700">
                      {formatIndianNumber(s.completedInvoices)}
                    </td>
                    <td className="px-4 py-3 text-center font-semibold text-slate-800">
                      {formatIndianNumber(s.unitsSold)}
                    </td>
                    <td className="px-4 py-3 text-right font-bold text-slate-900">
                      {formatCurrency(s.grossBilling)}
                    </td>
                    <td className="px-4 py-3 text-right font-medium text-blue-900">
                      {formatCurrency(s.averageOrderValue)}
                    </td>
                    <td className="px-4 py-3 text-center text-rose-700 font-medium">
                      {s.originReturnCount > 0 ? (
                        <span>
                          {s.originReturnCount} bills ({s.originReturnedUnits} units)
                        </span>
                      ) : (
                        <span className="text-slate-400">—</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-center">
                      {s.returnRateStatus === 'AVAILABLE' && s.returnRateUnits !== null && s.returnRateUnits !== undefined ? (
                        <Badge variant="outline" className="text-[10px] bg-rose-50 text-rose-700 border-rose-200">
                          {s.returnRateUnits.toFixed(2)}%
                        </Badge>
                      ) : s.returnRateStatus === 'NO_SALES' ? (
                        <span className="text-slate-400 text-[11px]">No Sales</span>
                      ) : (
                        <span className="text-slate-400 text-[11px]">N/A</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      {/* Operational Workload: Return Processing at Counter */}
      <Card>
        <CardHeader className="pb-3">
          <div className="flex items-start justify-between">
            <div>
              <CardTitle className="text-base flex items-center gap-2 text-slate-800">
                <RotateCcw className="w-4 h-4 text-purple-600" />
                {lang === 'en' 
                  ? 'Return-Processing Operational Workload (Counter Staff)' 
                  : 'परतावा प्रक्रिया काउंटर कामकाज (प्रक्रिया करणारे कर्मचारी)'}
              </CardTitle>
              <CardDescription className="text-xs">
                {lang === 'en'
                  ? 'Operational transactions handled by cashiers at the counter. Strictly separated from original sale attribution.'
                  : 'काउंटरवर कर्मचाऱ्यांनी हाताळलेले परतावा व देवाणघेवाण व्यवहार. मूळ विक्रीपासून पूर्णपणे वेगळे ठेवले आहे.'}
              </CardDescription>
            </div>
            <Badge variant="secondary" className="font-mono text-[10px]">
              {report.returnProcessingSemantics || 'OPERATIONAL_WORKLOAD_PROCESSED_BY'}
            </Badge>
          </div>
        </CardHeader>
        <CardContent>
          <div className="border rounded-lg overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                <tr>
                  <th className="px-4 py-2.5 border-b">
                    {lang === 'en' ? 'Cashier / Staff Member' : 'कर्मचारी / रोखपाल'}
                  </th>
                  <th className="px-4 py-2.5 border-b text-center">
                    {lang === 'en' ? 'Returns Processed' : 'प्रक्रिया केलेले परतावे'}
                  </th>
                  <th className="px-4 py-2.5 border-b text-right">
                    {lang === 'en' ? 'Net Refunds Disbursed' : 'वितरित परतावा रक्कम'}
                  </th>
                  <th className="px-4 py-2.5 border-b text-right">
                    {lang === 'en' ? 'Exchanges Extra Received' : 'देवाणघेवाण जमा रक्कम'}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {report.salespersons
                  .filter(s => s.processedReturnCount > 0 || (s.staffId && s.processedReturnCount === 0))
                  .map((s, idx) => (
                    <tr key={idx} className="hover:bg-slate-50 text-xs">
                      <td className="px-4 py-2.5 font-medium text-slate-900">{s.staffName}</td>
                      <td className="px-4 py-2.5 text-center font-medium text-purple-800">
                        {formatIndianNumber(s.processedReturnCount)}
                      </td>
                      <td className="px-4 py-2.5 text-right font-semibold text-rose-700">
                        {formatCurrency(s.processedRefundAmount)}
                      </td>
                      <td className="px-4 py-2.5 text-right font-semibold text-teal-700">
                        {formatCurrency(s.processedExchangeAdditions)}
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
