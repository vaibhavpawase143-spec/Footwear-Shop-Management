import { useState, useEffect } from 'react'
import { Building2, AlertTriangle, RefreshCw, ArrowUpDown, ChevronLeft, ChevronRight, Loader2, FileSpreadsheet, FileText } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { getPlatformConsolidation, exportPlatformConsolidationExcel, exportPlatformConsolidationPdf } from '@/api/reports'
import type { PlatformConsolidationDto } from '@/types/enterprise'
import { computePresetRange, downloadReportBlob, type DatePreset, type DateRangeResult } from './reportDateUtils'

interface PlatformConsolidationViewProps {
  lang?: 'en' | 'mr'
}

export function PlatformConsolidationView({ lang = 'en' }: PlatformConsolidationViewProps) {
  const [dateRange, setDateRange] = useState<DateRangeResult>(() => computePresetRange('LAST_30_DAYS'))
  const [tenantFilterInput, setTenantFilterInput] = useState<string>('')
  const [sortBy, setSortBy] = useState<string>('netBilling')
  const [sortDirection, setSortDirection] = useState<'ASC' | 'DESC'>('DESC')
  const [page, setPage] = useState<number>(0)
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)
  const [data, setData] = useState<PlatformConsolidationDto | null>(null)

  const formatInr = (val: number | undefined | null) => {
    const num = Number(val || 0)
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(num)
  }

  const loadData = async (targetPage: number = page) => {
    setLoading(true)
    setError(null)
    try {
      const tenantIds = tenantFilterInput
        .split(',')
        .map(s => s.trim())
        .filter(Boolean)

      const res = await getPlatformConsolidation({
        startDate: dateRange.startIso,
        endDate: dateRange.endIso,
        tenantIds,
        sortBy,
        sortDirection,
        page: targetPage,
        size: 20
      })
      setData(res)
      setPage(targetPage)
    } catch (e: any) {
      setError(e.response?.data?.message || e.message || 'Failed to load platform consolidation')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadData(0)
  }, [dateRange.startIso, dateRange.endIso, sortBy, sortDirection])

  const handleSort = (field: string) => {
    if (sortBy === field) {
      setSortDirection(prev => (prev === 'ASC' ? 'DESC' : 'ASC'))
    } else {
      setSortBy(field)
      setSortDirection('DESC')
    }
  }

  const presets: { id: DatePreset; en: string; mr: string }[] = [
    { id: 'TODAY', en: 'Today', mr: 'आज' },
    { id: 'LAST_7_DAYS', en: 'Last 7 Days', mr: 'मागील ७ दिवस' },
    { id: 'LAST_30_DAYS', en: 'Last 30 Days', mr: 'मागील ३० दिवस' },
    { id: 'THIS_MONTH', en: 'This Month', mr: 'हा महिना' }
  ]

  return (
    <div className="space-y-5">
      <Card className="border-indigo-200 shadow-xs">
        <CardHeader className="pb-3">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <CardTitle className="text-lg font-bold flex items-center gap-2 text-slate-900">
                <Building2 className="w-5 h-5 text-indigo-600" />
                {lang === 'en'
                  ? 'Platform Multi-Tenant Consolidation (Super Admin)'
                  : 'प्लॅटफॉर्म बहु-दुकान एकत्रित अहवाल (सुपर अ‍ॅडमिन)'}
                <Badge variant="outline" className="text-[10px] border-indigo-300 text-indigo-700 bg-indigo-50">
                  V28 Option A
                </Badge>
              </CardTitle>
              <CardDescription className="text-xs mt-1">
                {lang === 'en'
                  ? 'Consolidated sales, returns, collections, customer dues, and inventory valuation across active tenant shops (Asia/Kolkata).'
                  : 'सर्व सक्रिय दुकानांमधील एकत्रित विक्री, परतावा, उधारी आणि साठा मूल्यांकन.'}
              </CardDescription>
            </div>
            <div className="flex items-center gap-2">
              <Button
                size="sm"
                variant="outline"
                onClick={async () => {
                  try {
                    const tenantIds = tenantFilterInput.split(',').map(s => s.trim()).filter(Boolean)
                    const blob = await exportPlatformConsolidationExcel({
                      startDate: dateRange.startIso,
                      endDate: dateRange.endIso,
                      tenantIds: tenantIds.length > 0 ? tenantIds : undefined,
                      sortBy,
                      sortDirection
                    })
                    downloadReportBlob(blob, 'platform_consolidation.xlsx')
                  } catch (e: any) {
                    setError(e?.response?.data?.message || 'Failed to export Excel')
                  }
                }}
                disabled={loading}
                className="gap-1.5"
              >
                <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-600" />
                {lang === 'en' ? 'Excel' : 'एक्सेल'}
              </Button>
              <Button
                size="sm"
                variant="outline"
                onClick={async () => {
                  try {
                    const tenantIds = tenantFilterInput.split(',').map(s => s.trim()).filter(Boolean)
                    const blob = await exportPlatformConsolidationPdf({
                      startDate: dateRange.startIso,
                      endDate: dateRange.endIso,
                      tenantIds: tenantIds.length > 0 ? tenantIds : undefined,
                      sortBy,
                      sortDirection
                    })
                    downloadReportBlob(blob, 'platform_consolidation.pdf')
                  } catch (e: any) {
                    setError(e?.response?.data?.message || 'Failed to export PDF')
                  }
                }}
                disabled={loading}
                className="gap-1.5"
              >
                <FileText className="w-3.5 h-3.5 text-rose-600" />
                {lang === 'en' ? 'PDF' : 'पीडीएफ'}
              </Button>
              <Button size="sm" variant="outline" onClick={() => loadData(page)} disabled={loading} className="gap-1.5">
                {loading ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
                {lang === 'en' ? 'Refresh' : 'रीफ्रेश'}
              </Button>
            </div>
          </div>
        </CardHeader>

        <CardContent className="space-y-4">
          {/* V28 Unsupported Data Gap Notice */}
          <div className="p-3 rounded-lg bg-amber-50 border border-amber-200 text-xs text-amber-900 flex items-start gap-2.5">
            <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
            <div>
              <div className="font-bold">
                {lang === 'en'
                  ? 'Schema Scope Notice (Flyway V28 Frozen):'
                  : 'डेटाबेस व्याप्ती सूचना (Flyway V28):'}
              </div>
              <p className="mt-0.5 text-amber-800">
                {lang === 'en'
                  ? 'Intra-tenant multi-branch stores, godowns/warehouses, and inter-store stock transfers are not modeled in V28 (UNSUPPORTED_DATA_GAP). Each active tenant represents one independent shop.'
                  : 'V28 मध्ये एकाच दुकानांतर्गत शाखा, गोदामे आणि स्टॉक ट्रान्सफर मॉडेल केलेले नाहीत (UNSUPPORTED_DATA_GAP).'}
              </p>
              {data?.unsupportedDataGaps && data.unsupportedDataGaps.length > 0 && (
                <div className="flex flex-wrap gap-1.5 mt-1.5">
                  {data.unsupportedDataGaps.map(gap => (
                    <Badge key={gap} variant="outline" className="text-[10px] bg-white border-amber-300 text-amber-800 font-mono">
                      {gap}
                    </Badge>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Date Presets & Tenant Filter */}
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-1.5">
              {presets.map(p => (
                <Button
                  key={p.id}
                  type="button"
                  size="sm"
                  variant={dateRange.preset === p.id ? 'default' : 'outline'}
                  onClick={() => setDateRange(computePresetRange(p.id))}
                  className="text-xs h-8"
                >
                  {lang === 'en' ? p.en : p.mr}
                </Button>
              ))}
            </div>

            <div className="flex items-center gap-2">
              <input
                type="text"
                value={tenantFilterInput}
                onChange={e => setTenantFilterInput(e.target.value)}
                placeholder={lang === 'en' ? 'Filter tenant IDs (comma-separated)' : 'टेनंट आयडी फिल्टर'}
                className="border rounded-md px-2.5 py-1.5 text-xs w-60"
              />
              <Button size="sm" variant="secondary" onClick={() => loadData(0)} disabled={loading} className="text-xs h-8">
                {lang === 'en' ? 'Apply' : 'लागू करा'}
              </Button>
            </div>
          </div>

          {error && (
            <div className="p-3 bg-rose-50 border border-rose-200 rounded-lg text-xs text-rose-800">
              {error}
            </div>
          )}

          {/* Consolidated KPI Cards */}
          {data && (
            <>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Active Tenants' : 'सक्रिय दुकाने'}
                  </span>
                  <div className="text-xl font-bold text-slate-900 mt-1">
                    {data.matchedTenants} / {data.totalActiveTenants}
                  </div>
                </div>
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Consolidated Net Billing' : 'एकूण निव्वळ बिलिंग'}
                  </span>
                  <div className="text-xl font-bold text-indigo-700 mt-1">{formatInr(data.totalNetBilling)}</div>
                  <div className="text-[11px] text-slate-500">{data.totalInvoices} invoices • {data.totalUnitsSold} pairs</div>
                </div>
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Collections & Udhari' : 'वसुली व उधारी'}
                  </span>
                  <div className="text-xl font-bold text-emerald-700 mt-1">{formatInr(data.totalCollections)}</div>
                  <div className="text-[11px] text-amber-700">Due: {formatInr(data.totalOutstandingUdhari)}</div>
                </div>
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <span className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Stock Retail Valuation' : 'साठा किरकोळ मूल्य'}
                  </span>
                  <div className="text-xl font-bold text-slate-900 mt-1">{formatInr(data.totalStockRetailValuation)}</div>
                  <div className="text-[11px] text-slate-500">{data.totalStockUnits} physical units</div>
                </div>
              </div>

              {/* Per-Tenant Breakdown Table */}
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-100 border-b text-slate-700 font-semibold">
                    <tr>
                      <th className="px-3 py-2.5 cursor-pointer" onClick={() => handleSort('tenantName')}>
                        <span className="inline-flex items-center gap-1">Shop / Tenant <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                      <th className="px-3 py-2.5 text-right cursor-pointer" onClick={() => handleSort('invoiceCount')}>
                        <span className="inline-flex items-center gap-1">Invoices <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                      <th className="px-3 py-2.5 text-right cursor-pointer" onClick={() => handleSort('unitsSold')}>
                        <span className="inline-flex items-center gap-1">Units <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                      <th className="px-3 py-2.5 text-right cursor-pointer" onClick={() => handleSort('netBilling')}>
                        <span className="inline-flex items-center gap-1">Net Billing <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                      <th className="px-3 py-2.5 text-right cursor-pointer" onClick={() => handleSort('collections')}>
                        <span className="inline-flex items-center gap-1">Collections <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                      <th className="px-3 py-2.5 text-right cursor-pointer" onClick={() => handleSort('outstandingUdhari')}>
                        <span className="inline-flex items-center gap-1">Udhari Due <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                      <th className="px-3 py-2.5 text-right cursor-pointer" onClick={() => handleSort('stockRetailValuation')}>
                        <span className="inline-flex items-center gap-1">Stock Value <ArrowUpDown className="w-3 h-3" /></span>
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y">
                    {data.tenants.length === 0 ? (
                      <tr>
                        <td colSpan={7} className="px-4 py-8 text-center text-slate-500">
                          {lang === 'en' ? 'No active tenants matched.' : 'कोणतेही सक्रिय दुकान आढळले नाही.'}
                        </td>
                      </tr>
                    ) : (
                      data.tenants.map(t => (
                        <tr key={t.tenantId} className="hover:bg-slate-50">
                          <td className="px-3 py-2.5">
                            <div className="font-semibold text-slate-900">{t.tenantName}</div>
                            <div className="text-[10px] text-slate-500 font-mono">{t.tenantId}</div>
                          </td>
                          <td className="px-3 py-2.5 text-right font-medium">{t.invoiceCount}</td>
                          <td className="px-3 py-2.5 text-right">{t.unitsSold}</td>
                          <td className="px-3 py-2.5 text-right font-semibold text-slate-900">{formatInr(t.netBilling)}</td>
                          <td className="px-3 py-2.5 text-right text-emerald-700">{formatInr(t.collections)}</td>
                          <td className="px-3 py-2.5 text-right text-amber-700">{formatInr(t.outstandingUdhari)}</td>
                          <td className="px-3 py-2.5 text-right">{formatInr(t.stockRetailValuation)}</td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>

              {/* Pagination */}
              <div className="flex items-center justify-between text-xs text-slate-500">
                <span>
                  Page {data.page + 1} of {data.totalPages} ({data.totalElements} tenants)
                </span>
                <div className="flex items-center gap-1">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={page <= 0 || loading}
                    onClick={() => loadData(page - 1)}
                    className="h-7 w-7 p-0"
                  >
                    <ChevronLeft className="w-3.5 h-3.5" />
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={page >= data.totalPages - 1 || loading}
                    onClick={() => loadData(page + 1)}
                    className="h-7 w-7 p-0"
                  >
                    <ChevronRight className="w-3.5 h-3.5" />
                  </Button>
                </div>
              </div>
            </>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
