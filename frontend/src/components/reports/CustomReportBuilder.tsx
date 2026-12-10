import React, { useState, useEffect } from 'react'
import {
  BarChart3,
  Calendar,
  FileSpreadsheet,
  FileText,
  Layers,
  Loader2,
  Save,
  AlertTriangle,
  ArrowUpDown,
  CheckCircle2,
  X,
  ChevronLeft,
  ChevronRight
} from 'lucide-react'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import {
  runCustomReport,
  exportCustomReport,
  getSavedReports,
  saveReportTemplate
} from '@/api/reports'
import type {
  CustomReportQueryDto,
  CustomReportResultDto,
  SavedReportDto
} from '@/types/enterprise'

interface CustomReportBuilderProps {
  lang?: 'en' | 'mr'
}

interface DimensionDef {
  id: string
  labelEn: string
  labelMr: string
  descEn: string
  descMr: string
}

interface MetricDef {
  id: string
  labelEn: string
  labelMr: string
  descEn: string
  descMr: string
}

const ALL_DIMENSIONS: DimensionDef[] = [
  { id: 'DATE', labelEn: 'Date', labelMr: 'तारीख', descEn: 'Group by calendar day, month, or year (Asia/Kolkata)', descMr: 'दिवस, महिना किंवा वर्षानुसार गटबद्ध करा' },
  { id: 'SALESPERSON', labelEn: 'Salesperson', labelMr: 'विक्रेता', descEn: 'Original staff salesperson attribution', descMr: 'मूळ विक्रेता कर्मचारी' },
  { id: 'BRAND', labelEn: 'Brand', labelMr: 'ब्रँड', descEn: 'Product footwear brand attribution', descMr: 'उत्पादन ब्रँड' },
  { id: 'CATEGORY', labelEn: 'Category', labelMr: 'वर्ग', descEn: 'Footwear merchandise category', descMr: 'उत्पादन श्रेणी/वर्ग' },
  { id: 'PAYMENT_MODE', labelEn: 'Payment Mode', labelMr: 'पेमेंट मोड', descEn: 'Cash vs UPI tender dispatches', descMr: 'कॅश आणि यूपीआय व्यवहार' },
  { id: 'LOCATION', labelEn: 'Location', labelMr: 'शाखा / गोदाम', descEn: 'Store or warehouse location attribution', descMr: 'शाखा किंवा गोदाम निहाय विश्लेषण' }
]

const ALL_METRICS: MetricDef[] = [
  { id: 'INVOICE_COUNT', labelEn: 'Completed Invoices (Distinct)', labelMr: 'पूर्ण पावत्या (स्वतंत्र)', descEn: 'Distinct completed non-cancelled invoices per group (non-additive across overlapping groups)', descMr: 'प्रत्येक गटातील एकूण पूर्ण झालेल्या स्वतंत्र पावत्या' },
  { id: 'GROSS_BILLING', labelEn: 'Gross Billing (₹)', labelMr: 'एकूण बिलिंग (₹)', descEn: 'Total gross merchandise value before discounts and tax', descMr: 'सूट आणि करापूर्वीचे एकूण बिलिंग' },
  { id: 'DISCOUNT_AMOUNT', labelEn: 'Discounts (₹)', labelMr: 'सूट रक्कम (₹)', descEn: 'Total invoice-level and line-item discounts', descMr: 'दिलेली एकूण पावती व वस्तू सूट' },
  { id: 'NET_BILLING', labelEn: 'Net Billing (₹)', labelMr: 'निव्वळ बिलिंग (₹)', descEn: 'Total invoice net billing (subtotal - total discounts + tax)', descMr: 'कर व सवलतीनंतरची निव्वळ बिलिंग रक्कम' },
  { id: 'TAXABLE_VALUE', labelEn: 'Taxable Amount (₹)', labelMr: 'करपात्र रक्कम (₹)', descEn: 'Amount subject to GST (subtotal - total discounts)', descMr: 'जीएसटी करपात्र रक्कम' },
  { id: 'TAX_AMOUNT', labelEn: 'Output GST (₹)', labelMr: 'जीएसटी कर (₹)', descEn: 'Output GST collected', descMr: 'गोळा केलेला जीएसटी कर' },
  { id: 'COLLECTIONS', labelEn: 'Immediate Collections (₹)', labelMr: 'रोख/यूपीआय जमा (₹)', descEn: 'Actual tender collections at checkout', descMr: 'प्रत्यक्ष मिळालेली रक्कम' },
  { id: 'DUE_AMOUNT', labelEn: 'Outstanding Due (₹)', labelMr: 'उर्वरित बाकी (₹)', descEn: 'Remaining credit / udhari balance', descMr: 'उधारी किंवा बाकी रक्कम' },
  { id: 'UNITS_SOLD', labelEn: 'Units Sold (Pairs)', labelMr: 'विक्री संख्या (जोड्या)', descEn: 'Total footwear physical pairs sold', descMr: 'विक्री झालेल्या एकूण जोड्या' },
  { id: 'ITEM_DISCOUNT_AMOUNT', labelEn: 'Line-Item Discounts (₹)', labelMr: 'वस्तू सूट (₹)', descEn: 'Line-item discounts only (excludes invoice-level overall discount)', descMr: 'फक्त वस्तूंवरील सूट (पावती स्तरावरील सूट वगळून)' },
  { id: 'ITEM_NET_SALES', labelEn: 'Net Item Sales Pre-Tax (₹)', labelMr: 'निव्वळ वस्तू विक्री (₹)', descEn: 'Line-item net total before invoice-level discounts and GST', descMr: 'पावती सूट आणि जीएसटी पूर्वीची निव्वळ वस्तू विक्री' }
]

export function CustomReportBuilder({ lang = 'en' }: CustomReportBuilderProps) {
  // Dimension & Metric states
  const [selectedDimensions, setSelectedDimensions] = useState<string[]>(['DATE'])
  const [selectedMetrics, setSelectedMetrics] = useState<string[]>(['INVOICE_COUNT', 'NET_BILLING', 'UNITS_SOLD'])
  const [dateGrouping, setDateGrouping] = useState<string>('DAY')

  // Date range state
  const [dateRangePreset, setDateRangePreset] = useState<string>('LAST_30_DAYS')
  const [customStartDate, setCustomStartDate] = useState<string>('')
  const [customEndDate, setCustomEndDate] = useState<string>('')

  // Query Result & Pagination state
  const [reportName, setReportName] = useState<string>('Custom Sales Report')
  const [chartType, setChartType] = useState<string>('BAR')
  const pageSize = 50
  const [currentPage, setCurrentPage] = useState<number>(0)
  const [sortBy, setSortBy] = useState<string>('')
  const [sortDirection, setSortDirection] = useState<'ASC' | 'DESC'>('ASC')

  // Execution states
  const [loading, setLoading] = useState<boolean>(false)
  const [exporting, setExporting] = useState<'excel' | 'pdf' | null>(null)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const [result, setResult] = useState<CustomReportResultDto | null>(null)

  // Saved reports state
  const [savedReports, setSavedReports] = useState<SavedReportDto[]>([])
  const [showSaveModal, setShowSaveModal] = useState<boolean>(false)
  const [saveTemplateName, setSaveTemplateName] = useState<string>('')
  const [saveTemplateDesc, setSaveTemplateDesc] = useState<string>('')
  const [savingTemplate, setSavingTemplate] = useState<boolean>(false)

  // Load saved report templates on mount
  useEffect(() => {
    loadSavedReports()
  }, [])

  const loadSavedReports = async () => {
    try {
      const data = await getSavedReports()
      setSavedReports(data || [])
    } catch {
      // Ignored for unprivileged users
    }
  }

  // Calculate compatible metrics based on active dimensions
  const getCompatibleMetrics = (dims: string[]): MetricDef[] => {
    const hasPaymentMode = dims.includes('PAYMENT_MODE')
    const hasBrandOrCat = dims.includes('BRAND') || dims.includes('CATEGORY')

    if (hasPaymentMode) {
      return ALL_METRICS.filter(m => m.id === 'COLLECTIONS' || m.id === 'INVOICE_COUNT')
    }
    if (hasBrandOrCat) {
      return ALL_METRICS.filter(m =>
        ['INVOICE_COUNT', 'UNITS_SOLD', 'GROSS_BILLING', 'ITEM_DISCOUNT_AMOUNT', 'ITEM_NET_SALES'].includes(m.id)
      )
    }
    return ALL_METRICS.filter(m => m.id !== 'ITEM_DISCOUNT_AMOUNT' && m.id !== 'ITEM_NET_SALES')
  }

  const compatibleMetrics = getCompatibleMetrics(selectedDimensions)

  // Auto-prune incompatible metrics when dimensions change
  useEffect(() => {
    const compatibleIds = new Set(compatibleMetrics.map(m => m.id))
    setSelectedMetrics(prev => {
      const filtered = prev.filter(id => compatibleIds.has(id))
      return filtered.length > 0 ? filtered : [compatibleMetrics[0].id]
    })
  }, [selectedDimensions])

  // Check dimension pair compatibility
  const getDimensionValidationError = (): string | null => {
    if (selectedDimensions.length === 0) {
      return lang === 'en' ? 'Please select at least one dimension.' : 'कृपया किमान एक मिती निवडा.'
    }
    if (selectedDimensions.length > 2) {
      return lang === 'en' ? 'Maximum of 2 dimensions allowed.' : 'जास्तीत जास्त २ मिती निवडता येतील.'
    }
    if (selectedDimensions.length === 2) {
      const s = new Set(selectedDimensions)
      const valid =
        (s.has('DATE') && s.has('SALESPERSON')) ||
        (s.has('DATE') && s.has('BRAND')) ||
        (s.has('DATE') && s.has('CATEGORY')) ||
        (s.has('DATE') && s.has('PAYMENT_MODE')) ||
        (s.has('BRAND') && s.has('CATEGORY')) ||
        (s.has('SALESPERSON') && s.has('BRAND')) ||
        (s.has('SALESPERSON') && s.has('CATEGORY')) ||
        (s.has('DATE') && s.has('LOCATION')) ||
        (s.has('SALESPERSON') && s.has('LOCATION')) ||
        (s.has('BRAND') && s.has('LOCATION')) ||
        (s.has('CATEGORY') && s.has('LOCATION'))

      if (!valid) {
        return lang === 'en'
          ? 'Selected dimension pair is incompatible (Tender payment mode cannot be partitioned across merchandise items).'
          : 'निवडलेली मिती जोडी असमर्थित आहे (पेमेंट मोड उत्पादनांवर विभाजित करता येत नाही).'
      }
    }
    return null
  }

  const dimError = getDimensionValidationError()

  const handleToggleDimension = (id: string) => {
    setSelectedDimensions(prev => {
      if (prev.includes(id)) {
        if (prev.length === 1) return prev // Keep at least one
        return prev.filter(d => d !== id)
      } else {
        if (prev.length >= 2) {
          // Replace second or add up to 2
          return [prev[0], id]
        }
        return [...prev, id]
      }
    })
  }

  const handleToggleMetric = (id: string) => {
    setSelectedMetrics(prev => {
      if (prev.includes(id)) {
        if (prev.length === 1) return prev // Keep at least one
        return prev.filter(m => m !== id)
      } else {
        return [...prev, id]
      }
    })
  }

  const buildQueryPayload = (pageIndex = currentPage): CustomReportQueryDto => {
    return {
      name: reportName,
      dimensions: selectedDimensions,
      metrics: selectedMetrics,
      dateRange: dateRangePreset,
      startDate: dateRangePreset === 'CUSTOM' ? customStartDate || undefined : undefined,
      endDate: dateRangePreset === 'CUSTOM' ? customEndDate || undefined : undefined,
      dateGrouping: selectedDimensions.includes('DATE') ? dateGrouping : undefined,
      chartType,
      page: pageIndex,
      size: pageSize,
      sortBy: sortBy || undefined,
      sortDirection
    }
  }

  const handleRunReport = async (pageIndex = 0) => {
    if (dimError) {
      setErrorMessage(dimError)
      return
    }
    setLoading(true)
    setErrorMessage(null)
    try {
      const payload = buildQueryPayload(pageIndex)
      const data = await runCustomReport(payload)
      setResult(data)
      setCurrentPage(pageIndex)
    } catch (e: any) {
      setErrorMessage(e.response?.data?.message || e.message || 'Failed to execute custom report')
    } finally {
      setLoading(false)
    }
  }

  const handleSort = (colName: string) => {
    const isCurrent = sortBy === colName
    const nextDir = isCurrent && sortDirection === 'ASC' ? 'DESC' : 'ASC'
    setSortBy(colName)
    setSortDirection(nextDir)
    // Re-run with new sort
    setTimeout(() => {
      handleRunReport(0)
    }, 0)
  }

  const handleExport = async (format: 'EXCEL' | 'PDF') => {
    setExporting(format === 'EXCEL' ? 'excel' : 'pdf')
    try {
      const payload = buildQueryPayload(0)
      payload.size = 10000 // Export ceiling
      const blob = await exportCustomReport(payload, format)
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `custom_report_${selectedDimensions.join('_')}.${format === 'EXCEL' ? 'xlsx' : 'pdf'}`
      document.body.appendChild(a)
      a.click()
      document.body.removeChild(a)
      window.URL.revokeObjectURL(url)
    } catch (e: any) {
      alert(e.response?.data?.message || 'Export failed: ' + e.message)
    } finally {
      setExporting(null)
    }
  }

  const handleSaveTemplateSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!saveTemplateName.trim()) return
    setSavingTemplate(true)
    try {
      const queryConfig = JSON.stringify(buildQueryPayload())
      await saveReportTemplate({
        name: saveTemplateName.trim(),
        description: saveTemplateDesc.trim() || undefined,
        category: 'CUSTOM',
        queryConfig,
        chartType
      })
      setShowSaveModal(false)
      setSaveTemplateName('')
      setSaveTemplateDesc('')
      await loadSavedReports()
    } catch (e: any) {
      alert(e.response?.data?.message || 'Failed to save template')
    } finally {
      setSavingTemplate(false)
    }
  }

  const handleLoadSavedTemplate = (tmpl: SavedReportDto) => {
    try {
      const cfg = JSON.parse(tmpl.queryConfig)
      if (cfg.dimensions && Array.isArray(cfg.dimensions)) {
        setSelectedDimensions(cfg.dimensions)
      }
      if (cfg.metrics && Array.isArray(cfg.metrics)) {
        setSelectedMetrics(cfg.metrics)
      }
      if (cfg.dateRange) setDateRangePreset(cfg.dateRange)
      if (cfg.dateGrouping) setDateGrouping(cfg.dateGrouping)
      if (cfg.startDate) setCustomStartDate(cfg.startDate)
      if (cfg.endDate) setCustomEndDate(cfg.endDate)
      if (tmpl.name) setReportName(tmpl.name)
      if (tmpl.chartType) setChartType(tmpl.chartType)
      setErrorMessage(null)
    } catch {
      alert('Failed to parse saved report configuration')
    }
  }

  return (
    <div className="space-y-6">
      {/* Top Header Card */}
      <Card className="shadow-xs border-slate-200">
        <CardHeader className="pb-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <CardTitle className="text-xl font-bold flex items-center gap-2 text-slate-900">
                <BarChart3 className="w-5 h-5 text-blue-600" />
                {lang === 'en' ? 'Custom Report Builder' : 'सानुकूल अहवाल बिल्डर'}
              </CardTitle>
              <CardDescription className="text-xs text-slate-500 mt-1">
                {lang === 'en'
                  ? 'Build secure, multi-dimensional aggregation queries across sales, staff, brands, and categories.'
                  : 'विक्री, कर्मचारी, ब्रँड आणि श्रेणीनुसार सुरक्षित सानुकूल अहवाल तयार करा.'}
              </CardDescription>
            </div>

            {/* Saved Templates Loader */}
            {savedReports.length > 0 && (
              <div className="flex items-center gap-2">
                <label className="text-xs text-slate-500 font-semibold">{lang === 'en' ? 'Templates:' : 'टेम्पलेट्स:'}</label>
                <select
                  className="text-xs border rounded-md px-2.5 py-1.5 bg-white text-slate-800 shadow-2xs max-w-xs"
                  onChange={e => {
                    const id = Number(e.target.value)
                    const tmpl = savedReports.find(s => s.id === id)
                    if (tmpl) handleLoadSavedTemplate(tmpl)
                  }}
                  defaultValue=""
                >
                  <option value="" disabled>{lang === 'en' ? 'Load saved template...' : 'जतन केलेला टेम्पलेट निवडा...'}</option>
                  {savedReports.map(s => (
                    <option key={s.id} value={s.id}>{s.name}</option>
                  ))}
                </select>
              </div>
            )}
          </div>
        </CardHeader>

        <CardContent className="space-y-6">
          {/* 1. Dimension Selector */}
          <div>
            <div className="flex items-center justify-between mb-2">
              <label className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
                <Layers className="w-3.5 h-3.5 text-blue-600" />
                {lang === 'en' ? '1. Select Dimensions (Max 2)' : '१. मिती निवडा (जास्तीत जास्त २)'}
              </label>
              <span className="text-[11px] text-slate-500">
                {selectedDimensions.length} / 2 {lang === 'en' ? 'selected' : 'निवडले'}
              </span>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-2.5">
              {ALL_DIMENSIONS.map(dim => {
                const active = selectedDimensions.includes(dim.id)
                return (
                  <button
                    key={dim.id}
                    type="button"
                    onClick={() => handleToggleDimension(dim.id)}
                    className={`p-3 rounded-lg border text-left transition-all ${
                      active
                        ? 'border-blue-600 bg-blue-50/70 text-blue-900 shadow-2xs ring-1 ring-blue-600'
                        : 'border-slate-200 bg-white hover:bg-slate-50 text-slate-700'
                    }`}
                  >
                    <div className="flex items-center justify-between">
                      <span className="font-bold text-xs">{lang === 'en' ? dim.labelEn : dim.labelMr}</span>
                      {active && <CheckCircle2 className="w-3.5 h-3.5 text-blue-600" />}
                    </div>
                    <p className="text-[10px] text-slate-500 mt-1 line-clamp-1">
                      {lang === 'en' ? dim.descEn : dim.descMr}
                    </p>
                  </button>
                )
              })}
            </div>

            {/* DATE Sub-selector when DATE is active */}
            {selectedDimensions.includes('DATE') && (
              <div className="mt-3 flex items-center gap-2 bg-slate-50 border rounded-lg p-2.5 text-xs">
                <span className="font-semibold text-slate-700">
                  {lang === 'en' ? 'Date Grouping Interval:' : 'तारीख गटवारी प्रकार:'}
                </span>
                <div className="flex gap-1.5">
                  {(['DAY', 'MONTH', 'YEAR'] as const).map(interval => (
                    <button
                      key={interval}
                      type="button"
                      onClick={() => setDateGrouping(interval)}
                      className={`px-3 py-1 rounded-md text-[11px] font-semibold transition-all ${
                        dateGrouping === interval
                          ? 'bg-blue-600 text-white shadow-2xs'
                          : 'bg-white border text-slate-600 hover:bg-slate-100'
                      }`}
                    >
                      {interval === 'DAY' ? (lang === 'en' ? 'Daily (YYYY-MM-DD)' : 'दररोज') :
                       interval === 'MONTH' ? (lang === 'en' ? 'Monthly (YYYY-MM)' : 'मासिक') :
                       (lang === 'en' ? 'Yearly (YYYY)' : 'वार्षिक')}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {dimError && (
              <div className="mt-2 text-xs text-rose-600 flex items-center gap-1.5 font-medium">
                <AlertTriangle className="w-4 h-4 shrink-0" />
                <span>{dimError}</span>
              </div>
            )}
          </div>

          {/* 2. Metric Selector */}
          <div>
            <div className="flex items-center justify-between mb-2">
              <label className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
                <BarChart3 className="w-3.5 h-3.5 text-emerald-600" />
                {lang === 'en' ? '2. Select Metrics' : '२. मेट्रिक्स निवडा'}
              </label>
              <span className="text-[11px] text-slate-500">
                {selectedMetrics.length} {lang === 'en' ? 'selected' : 'निवडले'}
              </span>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2">
              {compatibleMetrics.map(m => {
                const active = selectedMetrics.includes(m.id)
                return (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => handleToggleMetric(m.id)}
                    className={`px-3 py-2 rounded-md border text-left text-xs transition-all ${
                      active
                        ? 'border-emerald-600 bg-emerald-50 text-emerald-950 font-semibold ring-1 ring-emerald-600'
                        : 'border-slate-200 bg-white hover:bg-slate-50 text-slate-700'
                    }`}
                  >
                    <div className="flex items-center justify-between">
                      <span className="truncate">{lang === 'en' ? m.labelEn : m.labelMr}</span>
                      {active && <CheckCircle2 className="w-3 h-3 text-emerald-600 shrink-0 ml-1" />}
                    </div>
                  </button>
                )
              })}
            </div>
          </div>

          {/* 3. Date Range Selector */}
          <div>
            <label className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5 mb-2">
              <Calendar className="w-3.5 h-3.5 text-purple-600" />
              {lang === 'en' ? '3. Reporting Period (Asia/Kolkata)' : '३. अहवाल कालावधी'}
            </label>

            <div className="flex flex-wrap items-center gap-2">
              {[
                { id: 'TODAY', labelEn: 'Today', labelMr: 'आज' },
                { id: 'YESTERDAY', labelEn: 'Yesterday', labelMr: 'काल' },
                { id: 'LAST_7_DAYS', labelEn: 'Last 7 Days', labelMr: 'मागील ७ दिवस' },
                { id: 'LAST_30_DAYS', labelEn: 'Last 30 Days', labelMr: 'मागील ३० दिवस' },
                { id: 'THIS_MONTH', labelEn: 'This Month', labelMr: 'चालू महिना' },
                { id: 'PREVIOUS_MONTH', labelEn: 'Previous Month', labelMr: 'मागील महिना' },
                { id: 'CUSTOM', labelEn: 'Custom Range', labelMr: 'सानुकूल कालावधी' }
              ].map(p => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => setDateRangePreset(p.id)}
                  className={`px-3 py-1.5 rounded-md text-xs font-medium transition-all ${
                    dateRangePreset === p.id
                      ? 'bg-purple-600 text-white shadow-2xs'
                      : 'bg-slate-100 hover:bg-slate-200 text-slate-700'
                  }`}
                >
                  {lang === 'en' ? p.labelEn : p.labelMr}
                </button>
              ))}
            </div>

            {dateRangePreset === 'CUSTOM' && (
              <div className="mt-3 flex items-center gap-3 bg-slate-50 border p-3 rounded-lg text-xs max-w-md">
                <div>
                  <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                    {lang === 'en' ? 'Start Date' : 'सुरुवातीची तारीख'}
                  </label>
                  <input
                    type="date"
                    value={customStartDate}
                    onChange={e => setCustomStartDate(e.target.value)}
                    className="border rounded-md px-2 py-1 bg-white text-slate-800 text-xs"
                  />
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                    {lang === 'en' ? 'End Date' : 'शेवटची तारीख'}
                  </label>
                  <input
                    type="date"
                    value={customEndDate}
                    onChange={e => setCustomEndDate(e.target.value)}
                    className="border rounded-md px-2 py-1 bg-white text-slate-800 text-xs"
                  />
                </div>
              </div>
            )}
          </div>

          {/* Action Bar */}
          <div className="pt-2 border-t flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <Button
                type="button"
                onClick={() => handleRunReport(0)}
                disabled={loading || !!dimError}
                className="bg-blue-600 hover:bg-blue-700 text-white flex items-center gap-2 text-xs font-semibold px-4 py-2"
              >
                {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : <BarChart3 className="w-4 h-4" />}
                {loading ? (lang === 'en' ? 'Executing Query...' : 'अहवाल चालवत आहे...') : (lang === 'en' ? 'Run Custom Report' : 'अहवाल चालवा')}
              </Button>

              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setShowSaveModal(true)}
                disabled={loading || !!dimError}
                className="text-xs flex items-center gap-1.5"
              >
                <Save className="w-3.5 h-3.5 text-slate-600" />
                {lang === 'en' ? 'Save Template' : 'टेम्पलेट जतन करा'}
              </Button>
            </div>

            {/* Export Buttons */}
            {result && result.rows.length > 0 && (
              <div className="flex items-center gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => handleExport('EXCEL')}
                  disabled={exporting !== null}
                  className="text-xs flex items-center gap-1.5 border-emerald-300 text-emerald-800 hover:bg-emerald-50"
                >
                  <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-600" />
                  {exporting === 'excel' ? 'Exporting...' : 'Excel (.xlsx)'}
                </Button>

                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => handleExport('PDF')}
                  disabled={exporting !== null}
                  className="text-xs flex items-center gap-1.5 border-rose-300 text-rose-800 hover:bg-rose-50"
                >
                  <FileText className="w-3.5 h-3.5 text-rose-600" />
                  {exporting === 'pdf' ? 'Exporting...' : 'PDF (.pdf)'}
                </Button>
              </div>
            )}
          </div>

          {/* Error Message */}
          {errorMessage && (
            <div className="p-3 bg-rose-50 border border-rose-200 rounded-lg text-xs text-rose-800 flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0" />
              <span>{errorMessage}</span>
            </div>
          )}
        </CardContent>
      </Card>

      {/* 4. Results & Preview Section */}
      {result && (
        <Card className="shadow-xs border-slate-200">
          <CardHeader className="pb-3">
            <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-2">
              <div>
                <CardTitle className="text-base font-bold text-slate-900">
                  {result.name}
                </CardTitle>
                <CardDescription className="text-xs text-slate-500">
                  {lang === 'en' ? 'Period:' : 'कालावधी:'} {result.startDate} {lang === 'en' ? 'to' : 'ते'} {result.endDate} (Asia/Kolkata) • {result.totalRows} {lang === 'en' ? 'total records' : 'एकूण नोंदी'}
                </CardDescription>
              </div>
            </div>
          </CardHeader>

          <CardContent className="space-y-4">
            {/* Summary Totals Banner */}
            {result.summaryTotals && Object.keys(result.summaryTotals).length > 0 && (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-slate-50 p-3.5 rounded-lg border">
                {Object.entries(result.summaryTotals).map(([k, v]) => (
                  <div key={k}>
                    <span className="text-[11px] font-semibold text-slate-500 block truncate">{k}</span>
                    <span className="text-base font-bold text-slate-800">{String(v)}</span>
                  </div>
                ))}
              </div>
            )}

            {/* Results Table */}
            {result.rows.length === 0 ? (
              <div className="text-center py-12 text-slate-500 text-xs">
                {lang === 'en' ? 'No sales records found for the selected dimensions and date range.' : 'निवडलेल्या निकषांसाठी कोणतीही विक्री नोंद आढळली नाही.'}
              </div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-100 text-slate-700 font-semibold uppercase text-[11px] border-b">
                    <tr>
                      {result.headers.map((h, i) => (
                        <th
                          key={i}
                          onClick={() => handleSort(h)}
                          className="px-3.5 py-2.5 cursor-pointer hover:bg-slate-200 transition-colors select-none"
                          title="Click to sort"
                        >
                          <div className="flex items-center gap-1.5">
                            <span>{h}</span>
                            <ArrowUpDown className="w-3 h-3 text-slate-400" />
                          </div>
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {result.rows.map((row, rIdx) => (
                      <tr key={rIdx} className="hover:bg-slate-50 transition-colors">
                        {result.headers.map((h, cIdx) => (
                          <td key={cIdx} className="px-3.5 py-2 text-slate-800 font-medium whitespace-nowrap">
                            {row[h] !== undefined ? String(row[h]) : '-'}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {/* Pagination Controls */}
            {result.totalPages !== undefined && result.totalPages > 1 && (
              <div className="flex items-center justify-between text-xs text-slate-600 pt-2">
                <span>
                  {lang === 'en'
                    ? `Page ${currentPage + 1} of ${result.totalPages} (${result.totalRows} total)`
                    : `पान ${currentPage + 1} पैकी ${result.totalPages} (एकूण ${result.totalRows})`}
                </span>
                <div className="flex items-center gap-1">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={currentPage === 0 || loading}
                    onClick={() => handleRunReport(currentPage - 1)}
                    className="h-7 w-7 p-0"
                  >
                    <ChevronLeft className="w-3.5 h-3.5" />
                  </Button>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={currentPage >= result.totalPages - 1 || loading}
                    onClick={() => handleRunReport(currentPage + 1)}
                    className="h-7 w-7 p-0"
                  >
                    <ChevronRight className="w-3.5 h-3.5" />
                  </Button>
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}

      {/* Save Template Modal */}
      {showSaveModal && (
        <div className="fixed inset-0 z-50 bg-slate-900/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl border w-full max-w-sm overflow-hidden animate-in fade-in zoom-in-95">
            <div className="px-5 py-4 border-b flex items-center justify-between bg-slate-50">
              <h4 className="font-bold text-sm text-slate-900 flex items-center gap-2">
                <Save className="w-4 h-4 text-blue-600" />
                {lang === 'en' ? 'Save Report Template' : 'अहवाल टेम्पलेट जतन करा'}
              </h4>
              <button
                type="button"
                onClick={() => setShowSaveModal(false)}
                className="text-slate-400 hover:text-slate-600"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveTemplateSubmit} className="p-5 space-y-3.5 text-xs">
              <div>
                <label className="block font-semibold text-slate-700 mb-1">
                  {lang === 'en' ? 'Template Name' : 'टेम्पलेट नाव'}
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Monthly Brand Revenue"
                  value={saveTemplateName}
                  onChange={e => setSaveTemplateName(e.target.value)}
                  className="w-full border rounded-md px-3 py-1.5 text-slate-800 text-xs"
                />
              </div>

              <div>
                <label className="block font-semibold text-slate-700 mb-1">
                  {lang === 'en' ? 'Description (Optional)' : 'वर्णन (पर्यायी)'}
                </label>
                <textarea
                  rows={2}
                  placeholder="Notes about this report..."
                  value={saveTemplateDesc}
                  onChange={e => setSaveTemplateDesc(e.target.value)}
                  className="w-full border rounded-md px-3 py-1.5 text-slate-800 text-xs"
                />
              </div>

              <div className="pt-2 border-t flex items-center justify-end gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setShowSaveModal(false)}
                  disabled={savingTemplate}
                >
                  {lang === 'en' ? 'Cancel' : 'रद्द करा'}
                </Button>
                <Button
                  type="submit"
                  size="sm"
                  disabled={savingTemplate || !saveTemplateName.trim()}
                  className="bg-blue-600 hover:bg-blue-700 text-white"
                >
                  {savingTemplate ? 'Saving...' : (lang === 'en' ? 'Save Template' : 'जतन करा')}
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
