import { useState, useEffect } from 'react'
import { Card, CardHeader, CardTitle, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  Clock,
  Mail,
  FileText,
  Play,
  Trash2,
  AlertCircle,
  CheckCircle2,
  RefreshCw,
  Plus,
  Send,
  X
} from 'lucide-react'
import {
  getScheduledReports,
  createScheduledReport,
  deleteScheduledReport,
  runScheduledReportNow,
  getSavedReports
} from '@/api/reports'
import type { ScheduledReportDto, SavedReportDto } from '@/types/enterprise'

interface ScheduledReportsViewProps {
  lang: 'en' | 'mr'
}

const REPORT_CATEGORIES = [
  { id: 'SALES', labelEn: 'Sales Overview', labelMr: 'विक्री सारांश' },
  { id: 'PRODUCTS', labelEn: 'Product Performance', labelMr: 'उत्पादन कामगिरी' },
  { id: 'INVENTORY', labelEn: 'Inventory Valuation', labelMr: 'इन्व्हेंटरी मूल्यांकन' },
  { id: 'REGISTER_EOD', labelEn: 'Register EOD Daily Summary', labelMr: 'दैनिक रोख नोंद (ईओडी)' },
  { id: 'CUSTOMERS', labelEn: 'Customer Insights', labelMr: 'ग्राहक माहिती' },
  { id: 'UDHARI', labelEn: 'Customer Udhari Aging (Owner Only)', labelMr: 'ग्राहक उधारी (केवळ मालक)' },
  { id: 'GST', labelEn: 'GST Compliance Summary (Owner Only)', labelMr: 'जीएसटी कर अहवाल (केवळ मालक)' },
  { id: 'BRANDS_CATEGORIES', labelEn: 'Brand & Category Contribution', labelMr: 'ब्रँड आणि श्रेणी योगदान' },
  { id: 'SALESPERSON_PERFORMANCE', labelEn: 'Staff & Salesperson Performance', labelMr: 'कर्मचारी विक्री कामगिरी' },
  { id: 'LOCATION_CONSOLIDATION', labelEn: 'Multi-Store & Warehouse Consolidation', labelMr: 'बहु-शाखा आणि गोदाम एकत्रित' },
  { id: 'PURCHASES', labelEn: 'Purchases & GRN Summary', labelMr: 'खरेदी आणि जीआरएन सारांश' },
  { id: 'CUSTOM', labelEn: 'Saved Custom Report', labelMr: 'जतन केलेला कस्टम अहवाल' }
]

export function ScheduledReportsView({ lang }: ScheduledReportsViewProps) {
  const [schedules, setSchedules] = useState<ScheduledReportDto[]>([])
  const [savedReports, setSavedReports] = useState<SavedReportDto[]>([])
  const [loading, setLoading] = useState<boolean>(true)
  const [actionLoadingId, setActionLoadingId] = useState<number | null>(null)
  const [showCreateModal, setShowCreateModal] = useState<boolean>(false)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const [successMessage, setSuccessMessage] = useState<string | null>(null)

  // Form State
  const [formCategory, setFormCategory] = useState<string>('SALES')
  const [selectedReportId, setSelectedReportId] = useState<string>('')
  const [formReportName, setFormReportName] = useState<string>('Sales Overview')
  const [formFrequency, setFormFrequency] = useState<string>('DAILY')
  const [formDeliveryTime, setFormDeliveryTime] = useState<string>('09:00')
  const [formRecipientEmail, setFormRecipientEmail] = useState<string>('')
  const [formExportFormat, setFormExportFormat] = useState<string>('PDF')
  const [submitting, setSubmitting] = useState<boolean>(false)

  const loadSchedules = async () => {
    setLoading(true)
    setErrorMessage(null)
    try {
      const data = await getScheduledReports()
      setSchedules(data || [])
      try {
        if (typeof getSavedReports === 'function') {
          const saved = await getSavedReports()
          setSavedReports(saved || [])
        }
      } catch {
        // Non-blocking: user may not have custom report permissions or test mock may omit getSavedReports
      }
    } catch (e: any) {
      setErrorMessage(e.response?.data?.message || 'Failed to load scheduled reports')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadSchedules()
  }, [])

  const handleRunNow = async (id: number) => {
    setActionLoadingId(id)
    setErrorMessage(null)
    setSuccessMessage(null)
    try {
      const res = await runScheduledReportNow(id)
      setSuccessMessage(
        lang === 'en'
          ? `Report executed and delivered successfully to ${res.recipientEmail || 'recipient'}.`
          : `अहवाल यशस्वीरित्या तयार केला गेला आणि पाठवला गेला.`
      )
      await loadSchedules()
    } catch (e: any) {
      setErrorMessage(e.response?.data?.message || 'Failed to run scheduled report')
    } finally {
      setActionLoadingId(null)
    }
  }

  const handleDelete = async (id: number) => {
    if (!window.confirm(lang === 'en' ? 'Delete this scheduled report?' : 'हा शेड्युल केलेला अहवाल हटवायचा का?')) {
      return
    }
    setActionLoadingId(id)
    try {
      await deleteScheduledReport(id)
      await loadSchedules()
    } catch (e: any) {
      setErrorMessage(e.response?.data?.message || 'Failed to delete schedule')
    } finally {
      setActionLoadingId(null)
    }
  }

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (formCategory === 'CUSTOM' && !selectedReportId) {
      setErrorMessage(lang === 'en' ? 'Please select a saved custom report template' : 'कृपया जतन केलेला कस्टम अहवाल निवडा')
      return
    }
    if (!formRecipientEmail.trim() || !formRecipientEmail.includes('@')) {
      setErrorMessage(lang === 'en' ? 'Please enter a valid recipient email' : 'कृपया वैध ईमेल प्रविष्ट करा')
      return
    }
    setSubmitting(true)
    setErrorMessage(null)
    try {
      await createScheduledReport({
        reportId: formCategory === 'CUSTOM' && selectedReportId ? Number(selectedReportId) : undefined,
        reportName: formReportName,
        frequency: formFrequency,
        deliveryTimeIst: formDeliveryTime,
        recipientEmail: formRecipientEmail.trim(),
        exportFormat: formExportFormat
      })
      setShowCreateModal(false)
      setFormRecipientEmail('')
      setSelectedReportId('')
      setSuccessMessage(lang === 'en' ? 'New scheduled report created successfully!' : 'नवीन शेड्युल यशस्वीरित्या तयार केले!')
      await loadSchedules()
    } catch (e: any) {
      setErrorMessage(e.response?.data?.message || 'Failed to create schedule')
    } finally {
      setSubmitting(false)
    }
  }

  const formatIsoToIst = (isoString?: string) => {
    if (!isoString) return '-'
    try {
      const d = new Date(isoString)
      return d.toLocaleString('en-IN', {
        timeZone: 'Asia/Kolkata',
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hour12: true
      })
    } catch {
      return isoString
    }
  }

  return (
    <div className="space-y-6">
      {/* Header & Action Bar */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4 bg-white p-5 rounded-xl border shadow-xs">
        <div>
          <h3 className="text-lg font-bold flex items-center gap-2 text-slate-900">
            <Mail className="w-5 h-5 text-blue-600" />
            {lang === 'en' ? 'Automated Scheduled Report Delivery' : 'स्वयंचलित अहवाल वितरण (ईमेल)'}
          </h3>
          <p className="text-xs text-slate-500 mt-1">
            {lang === 'en'
              ? 'Automatically generate and deliver Excel/PDF reports to email recipients at configured Asia/Kolkata (IST) times.'
              : 'निवडलेल्या वेळी (IST) ईमेलवर स्वयंचलित एक्सेल व पीडीएफ अहवाल पाठवा.'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={loadSchedules}
            disabled={loading}
            className="flex items-center gap-1.5 text-xs"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            {lang === 'en' ? 'Refresh' : 'रीफ्रेश'}
          </Button>
          <Button
            size="sm"
            onClick={() => setShowCreateModal(true)}
            className="flex items-center gap-1.5 text-xs bg-blue-600 hover:bg-blue-700 text-white"
          >
            <Plus className="w-3.5 h-3.5" />
            {lang === 'en' ? 'New Schedule' : 'नवीन शेड्युल'}
          </Button>
        </div>
      </div>

      {/* Notifications */}
      {errorMessage && (
        <div className="p-3 text-xs bg-rose-50 border border-rose-200 text-rose-700 rounded-lg flex items-center justify-between">
          <div className="flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0 text-rose-600" />
            <span>{errorMessage}</span>
          </div>
          <button type="button" onClick={() => setErrorMessage(null)} className="text-rose-500 hover:text-rose-700">
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {successMessage && (
        <div className="p-3 text-xs bg-emerald-50 border border-emerald-200 text-emerald-700 rounded-lg flex items-center justify-between">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 shrink-0 text-emerald-600" />
            <span>{successMessage}</span>
          </div>
          <button type="button" onClick={() => setSuccessMessage(null)} className="text-emerald-500 hover:text-emerald-700">
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {/* Schedules List Card */}
      <Card>
        <CardHeader className="pb-3 border-b">
          <CardTitle className="text-sm font-semibold flex items-center justify-between">
            <span className="flex items-center gap-2">
              <Clock className="w-4 h-4 text-slate-500" />
              {lang === 'en' ? 'Active Schedules & Delivery History' : 'सक्रिय शेड्युल आणि वितरण माहिती'}
            </span>
            <Badge variant="outline" className="text-xs bg-slate-50 text-slate-700 font-normal">
              {schedules.length} {lang === 'en' ? 'configured' : 'शेड्युल'}
            </Badge>
          </CardTitle>
        </CardHeader>
        <CardContent className="pt-4">
          {loading && schedules.length === 0 ? (
            <div className="py-12 text-center text-slate-400 text-xs">
              <RefreshCw className="w-6 h-6 animate-spin mx-auto mb-2 text-slate-300" />
              {lang === 'en' ? 'Loading scheduled reports...' : 'शेड्युल लोड करत आहे...'}
            </div>
          ) : schedules.length === 0 ? (
            <div className="py-12 text-center text-slate-400 text-xs">
              <Mail className="w-8 h-8 mx-auto mb-2 text-slate-300" />
              <p className="font-medium text-slate-600">
                {lang === 'en' ? 'No scheduled reports configured yet.' : 'कोणतेही शेड्युल अहवाल अद्याप कॉन्फिगर केलेले नाहीत.'}
              </p>
              <p className="text-slate-400 mt-1">
                {lang === 'en' ? 'Click "+ New Schedule" above to automate daily, weekly, or monthly report emails.' : 'स्वयंचलित ईमेल अहवालांसाठी "+ नवीन शेड्युल" वर क्लिक करा.'}
              </p>
            </div>
          ) : (
            <div className="border rounded-lg overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead className="bg-slate-100 text-slate-700 font-semibold uppercase">
                  <tr>
                    <th className="px-3 py-2.5 border-b">Report Name</th>
                    <th className="px-3 py-2.5 border-b text-center">Format</th>
                    <th className="px-3 py-2.5 border-b text-center">Frequency</th>
                    <th className="px-3 py-2.5 border-b text-center">Time (IST)</th>
                    <th className="px-3 py-2.5 border-b">Recipient</th>
                    <th className="px-3 py-2.5 border-b">Next Scheduled Run</th>
                    <th className="px-3 py-2.5 border-b">Last Execution</th>
                    <th className="px-3 py-2.5 border-b text-center">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {schedules.map(item => (
                    <tr key={item.id} className="hover:bg-slate-50">
                      <td className="px-3 py-3 font-medium text-slate-900">
                        <div className="flex items-center gap-1.5">
                          <FileText className="w-3.5 h-3.5 text-blue-500" />
                          <span>{item.reportName}</span>
                        </div>
                      </td>
                      <td className="px-3 py-3 text-center">
                        <Badge
                          variant="outline"
                          className={
                            item.exportFormat === 'EXCEL' || item.exportFormat === 'XLSX'
                              ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                              : 'bg-rose-50 text-rose-700 border-rose-200'
                          }
                        >
                          {item.exportFormat}
                        </Badge>
                      </td>
                      <td className="px-3 py-3 text-center">
                        <span className="font-semibold text-slate-700">{item.frequency}</span>
                      </td>
                      <td className="px-3 py-3 text-center font-mono text-slate-800">
                        {item.deliveryTimeIst}
                      </td>
                      <td className="px-3 py-3 text-slate-700">
                        <span className="truncate max-w-[180px] inline-block font-mono text-[11px]">
                          {item.recipientEmail}
                        </span>
                      </td>
                      <td className="px-3 py-3 text-slate-700">
                        <span className="text-slate-900 font-medium">
                          {formatIsoToIst(item.nextRunAt)}
                        </span>
                      </td>
                      <td className="px-3 py-3">
                        <div className="space-y-1">
                          <div className="flex items-center gap-1.5">
                            <Badge
                              variant="outline"
                              className={
                                item.lastStatus === 'SUCCESS'
                                  ? 'bg-emerald-50 text-emerald-700 border-emerald-300'
                                  : item.lastStatus === 'FAILED'
                                  ? 'bg-rose-50 text-rose-700 border-rose-300'
                                  : 'bg-amber-50 text-amber-700 border-amber-300'
                              }
                            >
                              {item.lastStatus}
                            </Badge>
                            <span className="text-[11px] text-slate-500">
                              {formatIsoToIst(item.lastRunAt)}
                            </span>
                          </div>
                          {item.lastError && (
                            <p className="text-[10px] text-rose-600 truncate max-w-[200px]" title={item.lastError}>
                              {item.lastError}
                            </p>
                          )}
                        </div>
                      </td>
                      <td className="px-3 py-3 text-center">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => handleRunNow(item.id)}
                            disabled={actionLoadingId === item.id}
                            className="h-7 px-2 text-[11px] text-blue-700 border-blue-200 hover:bg-blue-50 flex items-center gap-1"
                            title={lang === 'en' ? 'Trigger manual execution now' : 'आत्ता चालवा'}
                          >
                            <Play className={`w-3 h-3 ${actionLoadingId === item.id ? 'animate-spin' : ''}`} />
                            <span>{lang === 'en' ? 'Run Now' : 'चालवा'}</span>
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => handleDelete(item.id)}
                            disabled={actionLoadingId === item.id}
                            className="h-7 w-7 p-0 text-slate-400 hover:text-rose-600"
                            title={lang === 'en' ? 'Delete schedule' : 'हटवा'}
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </CardContent>
      </Card>

      {/* New Schedule Modal Dialog */}
      {showCreateModal && (
        <div className="fixed inset-0 z-50 bg-slate-900/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl border w-full max-w-md overflow-hidden animate-in fade-in zoom-in-95 duration-150">
            <div className="px-5 py-4 border-b flex items-center justify-between bg-slate-50">
              <h4 className="font-bold text-sm text-slate-900 flex items-center gap-2">
                <Plus className="w-4 h-4 text-blue-600" />
                {lang === 'en' ? 'Create Automated Scheduled Report' : 'नवीन शेड्युल अहवाल तयार करा'}
              </h4>
              <button
                type="button"
                onClick={() => setShowCreateModal(false)}
                className="text-slate-400 hover:text-slate-600 text-sm"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateSubmit} className="p-5 space-y-4 text-xs">
              {/* Category */}
              <div>
                <label className="block font-semibold text-slate-700 mb-1">
                  {lang === 'en' ? 'Report Category' : 'अहवाल प्रकार'}
                </label>
                <select
                  aria-label={lang === 'en' ? 'Report Category' : 'अहवाल प्रकार'}
                  value={formCategory}
                  onChange={e => {
                    const cat = e.target.value
                    setFormCategory(cat)
                    if (cat === 'CUSTOM') {
                      if (savedReports.length > 0) {
                        setSelectedReportId(String(savedReports[0].id))
                        setFormReportName(savedReports[0].name)
                      } else {
                        setSelectedReportId('')
                        setFormReportName('Saved Custom Report')
                      }
                    } else {
                      setSelectedReportId('')
                      const found = REPORT_CATEGORIES.find(c => c.id === cat)
                      if (found) {
                        setFormReportName(lang === 'en' ? found.labelEn : found.labelMr)
                      }
                    }
                  }}
                  className="w-full border rounded-md px-3 py-2 bg-white text-slate-800 text-xs focus:ring-2 focus:ring-blue-500"
                >
                  {REPORT_CATEGORIES.map(c => (
                    <option key={c.id} value={c.id}>
                      {lang === 'en' ? c.labelEn : c.labelMr}
                    </option>
                  ))}
                </select>
              </div>

              {formCategory === 'CUSTOM' && (
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">
                    {lang === 'en' ? 'Saved Custom Report Template' : 'जतन केलेला कस्टम अहवाल'}
                  </label>
                  {savedReports.length === 0 ? (
                    <p className="text-xs text-amber-700 bg-amber-50 border border-amber-200 rounded-md px-3 py-2">
                      {lang === 'en'
                        ? 'No saved custom reports found. Create one in the Custom Builder tab first.'
                        : 'कोणतेही जतन केलेले कस्टम अहवाल आढळले नाहीत.'}
                    </p>
                  ) : (
                    <select
                      aria-label={lang === 'en' ? 'Saved Custom Report Template' : 'जतन केलेला कस्टम अहवाल'}
                      value={selectedReportId}
                      onChange={e => {
                        const id = e.target.value
                        setSelectedReportId(id)
                        const matched = savedReports.find(r => String(r.id) === id)
                        if (matched) {
                          setFormReportName(matched.name)
                        }
                      }}
                      className="w-full border rounded-md px-3 py-2 bg-white text-slate-800 text-xs focus:ring-2 focus:ring-blue-500"
                    >
                      {savedReports.map(r => (
                        <option key={r.id} value={String(r.id)}>
                          {r.name}
                        </option>
                      ))}
                    </select>
                  )}
                </div>
              )}

              {/* Report Name */}
              <div>
                <label className="block font-semibold text-slate-700 mb-1">
                  {lang === 'en' ? 'Schedule Display Name' : 'अहवालाचे नाव'}
                </label>
                <input
                  type="text"
                  required
                  value={formReportName}
                  onChange={e => setFormReportName(e.target.value)}
                  className="w-full border rounded-md px-3 py-2 text-slate-800 text-xs focus:ring-2 focus:ring-blue-500"
                />
              </div>

              {/* Frequency & Time */}
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">
                    {lang === 'en' ? 'Frequency' : 'वारंवारता'}
                  </label>
                  <select
                    value={formFrequency}
                    onChange={e => setFormFrequency(e.target.value)}
                    className="w-full border rounded-md px-3 py-2 bg-white text-slate-800 text-xs"
                  >
                    <option value="DAILY">{lang === 'en' ? 'Daily' : 'दररोज'}</option>
                    <option value="WEEKLY">{lang === 'en' ? 'Weekly (Monday)' : 'साप्ताहिक (सोमवार)'}</option>
                    <option value="MONTHLY">{lang === 'en' ? 'Monthly (1st)' : 'मासिक (१ तारीख)'}</option>
                  </select>
                </div>
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">
                    {lang === 'en' ? 'Time (IST)' : 'वेळ (IST)'}
                  </label>
                  <input
                    type="time"
                    required
                    value={formDeliveryTime}
                    onChange={e => setFormDeliveryTime(e.target.value)}
                    className="w-full border rounded-md px-3 py-2 text-slate-800 text-xs font-mono"
                  />
                </div>
                <p className="text-[10px] text-slate-500 mt-1 col-span-2">
                  {lang === 'en'
                    ? '• Daily: previous completed IST day. • Weekly: previous completed Monday-to-Monday week. • Monthly: previous completed calendar month (delivered on 1st). • Best-effort delivery.'
                    : '• दररोज: मागील पूर्ण झालेला दिवस. • साप्ताहिक: मागील पूर्ण झालेला आठवडा (सोमवार). • मासिक: मागील पूर्ण झालेला महिना (१ तारीख). • सर्वोत्तम-प्रयत्न वितरण (Best-effort).'}
                </p>
              </div>

              {/* Format & Recipient */}
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">
                    {lang === 'en' ? 'Export Format' : 'स्वरूप'}
                  </label>
                  <select
                    value={formExportFormat}
                    onChange={e => setFormExportFormat(e.target.value)}
                    className="w-full border rounded-md px-3 py-2 bg-white text-slate-800 text-xs"
                  >
                    <option value="PDF">PDF (.pdf)</option>
                    <option value="EXCEL">Excel (.xlsx)</option>
                  </select>
                </div>
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">
                    {lang === 'en' ? 'Recipient Email' : 'प्राप्तकर्ता ईमेल'}
                  </label>
                  <input
                    type="email"
                    required
                    placeholder="owner@store.com"
                    value={formRecipientEmail}
                    onChange={e => setFormRecipientEmail(e.target.value)}
                    className="w-full border rounded-md px-3 py-2 text-slate-800 text-xs"
                  />
                </div>
              </div>

              {/* Actions */}
              <div className="pt-3 border-t flex items-center justify-end gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setShowCreateModal(false)}
                  disabled={submitting}
                >
                  {lang === 'en' ? 'Cancel' : 'रद्द करा'}
                </Button>
                <Button
                  type="submit"
                  size="sm"
                  disabled={submitting}
                  className="bg-blue-600 hover:bg-blue-700 text-white flex items-center gap-1.5"
                >
                  <Send className="w-3.5 h-3.5" />
                  {submitting ? (lang === 'en' ? 'Saving...' : 'जतन करत आहे...') : (lang === 'en' ? 'Save Schedule' : 'शेड्युल जतन करा')}
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
