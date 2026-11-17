import { useState, useEffect } from 'react'
import { 
  BarChart3, 
  TrendingUp, 
  FileSpreadsheet,
  AlertTriangle,
  Lock,
  Globe
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { 
  getPerformanceScore, 
  getCategoryReport, 
  runCustomReport, 
  exportCustomReport, 
  getStaffReportPermissions, 
  saveStaffReportPermission 
} from '@/api/reports'
import type { 
  BusinessPerformanceScoreDto, 
  CategoryReportDto, 
  CustomReportResultDto, 
  StaffReportPermissionDto 
} from '@/types/enterprise'

const CATEGORIES = [
  { id: 'SALES', labelEn: '1. Sales Reports', labelMr: '१. विक्री अहवाल' },
  { id: 'INVENTORY', labelEn: '2. Inventory Reports', labelMr: '२. इन्व्हेंटरी अहवाल' },
  { id: 'PRODUCTS', labelEn: '3. Product & Article Performance', labelMr: '३. उत्पादन आणि आर्टिकल' },
  { id: 'RETURNS', labelEn: '4. Returns & Exchanges', labelMr: '४. परतावा आणि देवाणघेवाण' },
  { id: 'PAYMENTS', labelEn: '5. Payment Modes & Cash Register', labelMr: '५. देयक पद्धती आणि रोख नोंद' },
  { id: 'CUSTOMERS', labelEn: '6. Customer Insights', labelMr: '६. ग्राहक माहिती' },
  { id: 'FAST_SLOW', labelEn: '7. Fast & Slow Moving Stock', labelMr: '७. जलद आणि मंद माल' },
  { id: 'LOW_STOCK', labelEn: '8. Low Stock & Out of Stock', labelMr: '८. कमी साठा सूचना' },
  { id: 'BRANDS_CATEGORIES', labelEn: '9. Brands & Categories', labelMr: '९. ब्रँड आणि श्रेणी' },
  { id: 'HOURLY_RUSH', labelEn: '10. Hourly POS Rush Hours', labelMr: '१०. गर्दीच्या वेळा' },
  { id: 'REGISTER_EOD', labelEn: '11. Daily Summary (EOD Register)', labelMr: '११. दैनिक सारांश (ईओडी)' },
  { id: 'PURCHASES', labelEn: '12. Purchases & Suppliers (Notice)', labelMr: '१२. खरेदी आणि पुरवठादार' }
]

export function ReportsDashboard() {
  const [lang, setLang] = useState<'en' | 'mr'>('en')
  const [selectedCategory, setSelectedCategory] = useState<string>('SALES')
  const [score, setScore] = useState<BusinessPerformanceScoreDto | null>(null)
  const [report, setReport] = useState<CategoryReportDto | null>(null)
  const [loading, setLoading] = useState<boolean>(false)
  const [customResult, setCustomResult] = useState<CustomReportResultDto | null>(null)
  const [staffPerms, setStaffPerms] = useState<StaffReportPermissionDto[]>([])
  const [activeTab, setActiveTab] = useState<'standard' | 'custom' | 'scheduled' | 'permissions'>('standard')

  // Custom Builder Form
  const [customDimension, setCustomDimension] = useState<string>('DATE')
  const [customMetric, setCustomMetric] = useState<string>('SALES_REVENUE')
  const [customRange, setCustomRange] = useState<string>('LAST_30_DAYS')

  useEffect(() => {
    loadCategoryReport(selectedCategory)
    loadScore()
  }, [selectedCategory])

  const loadScore = async () => {
    try {
      const data = await getPerformanceScore()
      setScore(data)
    } catch {
      // Owner only or restricted
    }
  }

  const loadCategoryReport = async (cat: string) => {
    setLoading(true)
    try {
      const data = await getCategoryReport(cat)
      setReport(data)
    } catch (e) {
      console.error(e)
    } finally {
      setLoading(false)
    }
  }

  const handleRunCustom = async () => {
    setLoading(true)
    try {
      const res = await runCustomReport({
        dimensions: [customDimension],
        metrics: [customMetric],
        dateRange: customRange,
        chartType: 'BAR'
      })
      setCustomResult(res)
    } catch (e: any) {
      alert(e.response?.data?.message || 'Failed to run custom report')
    } finally {
      setLoading(false)
    }
  }

  const handleExportExcel = async () => {
    try {
      const blob = await exportCustomReport({
        dimensions: [customDimension],
        metrics: [customMetric],
        dateRange: customRange,
        chartType: 'BAR'
      })
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `custom_report_${customDimension}.xlsx`
      a.click()
    } catch (e: any) {
      alert('Failed to export report')
    }
  }

  const loadStaffPerms = async () => {
    try {
      const data = await getStaffReportPermissions()
      setStaffPerms(data)
    } catch {}
  }

  return (
    <div className="space-y-6">
      {/* Top Header & Localization */}
      <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4 bg-white p-5 rounded-xl border shadow-sm">
        <div>
          <h2 className="text-2xl font-bold flex items-center gap-2 text-slate-900">
            <BarChart3 className="w-6 h-6 text-blue-600" />
            {lang === 'en' ? 'Enterprise Reports & Analytics' : 'एंटरप्राइझ अहवाल आणि विश्लेषण'}
          </h2>
          <p className="text-sm text-slate-500">
            {lang === 'en' 
              ? 'Multi-dimensional analytics, 12 categories, daily performance score, and whitelist report builder.' 
              : 'बहुआयामी विश्लेषण, १२ श्रेणी, दैनिक कामगिरी गुण आणि सानुकूल अहवाल.'}
          </p>
        </div>
        <div className="flex items-center gap-3">
          <Button 
            variant="outline" 
            size="sm" 
            onClick={() => setLang(lang === 'en' ? 'mr' : 'en')}
            className="flex items-center gap-2"
          >
            <Globe className="w-4 h-4 text-slate-600" />
            {lang === 'en' ? 'मराठी मध्ये पहा' : 'View in English'}
          </Button>
          <div className="flex bg-slate-100 p-1 rounded-lg">
            <button 
              onClick={() => setActiveTab('standard')} 
              className={`px-3 py-1.5 text-xs font-semibold rounded-md ${activeTab === 'standard' ? 'bg-white shadow-sm text-blue-700' : 'text-slate-600'}`}
            >
              {lang === 'en' ? '12 Categories' : '१२ श्रेणी'}
            </button>
            <button 
              onClick={() => setActiveTab('custom')} 
              className={`px-3 py-1.5 text-xs font-semibold rounded-md ${activeTab === 'custom' ? 'bg-white shadow-sm text-blue-700' : 'text-slate-600'}`}
            >
              {lang === 'en' ? 'Custom Builder' : 'सानुकूल बिल्डर'}
            </button>
            <button 
              onClick={() => { setActiveTab('permissions'); loadStaffPerms(); }} 
              className={`px-3 py-1.5 text-xs font-semibold rounded-md ${activeTab === 'permissions' ? 'bg-white shadow-sm text-blue-700' : 'text-slate-600'}`}
            >
              {lang === 'en' ? 'Staff Permissions' : 'कर्मचारी परवानग्या'}
            </button>
          </div>
        </div>
      </div>

      {/* Owner-Only Business Performance Score Card */}
      {score && (
        <Card className="border-blue-200 bg-gradient-to-r from-blue-50 to-indigo-50/40">
          <CardHeader className="pb-2">
            <div className="flex justify-between items-center">
              <div className="flex items-center gap-2">
                <TrendingUp className="w-5 h-5 text-blue-700" />
                <CardTitle className="text-lg text-blue-900">
                  {lang === 'en' ? 'Shop Performance Score (Owner Only)' : 'दुकान कामगिरी गुण (फक्त मालक)'}
                </CardTitle>
                <Badge className="bg-blue-600">0 - 100 Daily</Badge>
              </div>
              {score.alert5PercentDrop && (
                <Badge variant="destructive" className="flex items-center gap-1 animate-pulse">
                  <AlertTriangle className="w-3.5 h-3.5" />
                  {lang === 'en' ? 'Alert: 5%+ Score Drop' : 'सूचना: गुणांमध्ये ५% पेक्षा जास्त घट'}
                </Badge>
              )}
            </div>
            <CardDescription>
              {lang === 'en' 
                ? `Calculated daily Asia/Kolkata across Sales, Margin, Inventory, and Repeat Customers. Date: ${score.scoreDate}` 
                : `विक्री, नफा, इन्व्हेंटरी आणि ग्राहक यावर आधारित दैनिक मूल्यांकन. तारीख: ${score.scoreDate}`}
            </CardDescription>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-2 md:grid-cols-6 gap-3 pt-2">
              <div className="bg-white p-3 rounded-xl border text-center">
                <span className="text-xs font-semibold text-slate-500 uppercase">{lang === 'en' ? 'Total Score' : 'एकूण गुण'}</span>
                <div className="text-3xl font-extrabold text-blue-700 mt-1">{score.totalScore}/100</div>
                <div className="text-xs font-medium text-slate-500 mt-1">
                  Change: {score.scoreChange ? (score.scoreChange > 0 ? `+${score.scoreChange}` : score.scoreChange) : '0'}
                </div>
              </div>
              <div className="bg-white p-3 rounded-xl border text-center">
                <span className="text-xs font-semibold text-slate-500 uppercase">{lang === 'en' ? 'Sales (25)' : 'विक्री (२५)'}</span>
                <div className="text-2xl font-bold text-slate-800 mt-1">{score.salesScore}/25</div>
              </div>
              <div className="bg-white p-3 rounded-xl border text-center">
                <span className="text-xs font-semibold text-slate-500 uppercase">{lang === 'en' ? 'Profit (20)' : 'नफा (२०)'}</span>
                <div className="text-2xl font-bold text-slate-800 mt-1">{score.profitScore}/20</div>
              </div>
              <div className="bg-white p-3 rounded-xl border text-center">
                <span className="text-xs font-semibold text-slate-500 uppercase">{lang === 'en' ? 'Inventory (25)' : 'साठा (२५)'}</span>
                <div className="text-2xl font-bold text-slate-800 mt-1">{score.inventoryScore}/25</div>
              </div>
              <div className="bg-white p-3 rounded-xl border text-center">
                <span className="text-xs font-semibold text-slate-500 uppercase">{lang === 'en' ? 'Customers (20)' : 'ग्राहक (२०)'}</span>
                <div className="text-2xl font-bold text-slate-800 mt-1">{score.customerScore}/20</div>
              </div>
              <div className="bg-white p-3 rounded-xl border text-center">
                <span className="text-xs font-semibold text-slate-500 uppercase">{lang === 'en' ? 'Collections (10)' : 'वसुली (१०)'}</span>
                <div className="text-2xl font-bold text-slate-800 mt-1">{score.expenseScore}/10</div>
              </div>
            </div>
          </CardContent>
        </Card>
      )}

      {/* Tab 1: Standard 12 Category Reports */}
      {activeTab === 'standard' && (
        <div className="grid grid-cols-1 md:grid-cols-4 gap-6">
          {/* Categories Sidebar */}
          <div className="space-y-1 bg-white p-3 rounded-xl border shadow-sm">
            <h3 className="text-xs font-bold uppercase text-slate-400 px-3 py-2">
              {lang === 'en' ? '12 Report Modules' : '१२ अहवाल विभाग'}
            </h3>
            {CATEGORIES.map(c => (
              <button
                key={c.id}
                onClick={() => setSelectedCategory(c.id)}
                className={`w-full text-left px-3 py-2.5 rounded-lg text-sm font-medium transition-colors ${
                  selectedCategory === c.id 
                    ? 'bg-blue-600 text-white shadow-sm' 
                    : 'text-slate-700 hover:bg-slate-100'
                }`}
              >
                {lang === 'en' ? c.labelEn : c.labelMr}
              </button>
            ))}
          </div>

          {/* Main Report View */}
          <div className="md:col-span-3 space-y-4">
            {loading ? (
              <Card><CardContent className="p-8 text-center text-slate-500">Loading report data...</CardContent></Card>
            ) : report ? (
              <Card>
                <CardHeader>
                  <div className="flex justify-between items-center">
                    <div>
                      <CardTitle className="text-xl">
                        {CATEGORIES.find(c => c.id === report.category)?.labelEn}
                      </CardTitle>
                      <CardDescription>
                        Generated: {report.generatedAt.substring(0, 19).replace('T', ' ')} IST
                      </CardDescription>
                    </div>
                    <Badge variant="outline" className="font-mono">{report.period}</Badge>
                  </div>
                </CardHeader>
                <CardContent className="space-y-6">
                  {/* Summary Metric Pills */}
                  {report.summaryMetrics && Object.keys(report.summaryMetrics).length > 0 && (
                    <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                      {Object.entries(report.summaryMetrics).map(([k, v]) => (
                        <div key={k} className="p-3 bg-slate-50 rounded-lg border">
                          <div className="text-xs font-semibold text-slate-500 uppercase">{k}</div>
                          <div className="text-lg font-bold text-slate-900 mt-1">{String(v)}</div>
                        </div>
                      ))}
                    </div>
                  )}

                  {/* Table View */}
                  {report.tableRows && report.tableRows.length > 0 ? (
                    <div className="border rounded-lg overflow-x-auto">
                      <table className="w-full text-sm text-left">
                        <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                          <tr>
                            {report.tableHeaders.map((h, i) => (
                              <th key={i} className="px-4 py-3 border-b">{h}</th>
                            ))}
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-slate-100">
                          {report.tableRows.map((r, rIdx) => (
                            <tr key={rIdx} className="hover:bg-slate-50">
                              {report.tableHeaders.map((h, cIdx) => (
                                <td key={cIdx} className="px-4 py-2.5 font-medium text-slate-800">
                                  {r[h] !== undefined ? String(r[h]) : '-'}
                                </td>
                              ))}
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : (
                    <div className="text-center py-8 text-slate-400">
                      No transaction or catalog records found for this category.
                    </div>
                  )}
                </CardContent>
              </Card>
            ) : null}
          </div>
        </div>
      )}

      {/* Tab 2: Whitelist Custom Report Builder */}
      {activeTab === 'custom' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-xl">
              {lang === 'en' ? 'Whitelist Custom Report Builder' : 'सानुकूल अहवाल बिल्डर'}
            </CardTitle>
            <CardDescription>
              {lang === 'en' 
                ? 'Build secure custom aggregation queries without raw SQL. Select dimensions, metrics, and date ranges.' 
                : 'सुरक्षित सानुकूल अहवाल तयार करा. मिती, मेट्रिक्स आणि तारीख निवडा.'}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-6">
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4 bg-slate-50 p-4 rounded-xl border">
              <div>
                <label className="text-xs font-bold text-slate-600 uppercase">Dimension</label>
                <select 
                  className="w-full mt-1 p-2 border rounded-md bg-white text-sm"
                  value={customDimension}
                  onChange={e => setCustomDimension(e.target.value)}
                >
                  <option value="DATE">Date (Daily Trend)</option>
                  <option value="PAYMENT_MODE">Payment Mode (Cash vs UPI)</option>
                </select>
              </div>
              <div>
                <label className="text-xs font-bold text-slate-600 uppercase">Primary Metric</label>
                <select 
                  className="w-full mt-1 p-2 border rounded-md bg-white text-sm"
                  value={customMetric}
                  onChange={e => setCustomMetric(e.target.value)}
                >
                  <option value="SALES_REVENUE">Sales Revenue (₹)</option>
                  <option value="TRANSACTIONS_COUNT">Transaction Count</option>
                </select>
              </div>
              <div>
                <label className="text-xs font-bold text-slate-600 uppercase">Date Range</label>
                <select 
                  className="w-full mt-1 p-2 border rounded-md bg-white text-sm"
                  value={customRange}
                  onChange={e => setCustomRange(e.target.value)}
                >
                  <option value="LAST_30_DAYS">Last 30 Days</option>
                  <option value="LAST_7_DAYS">Last 7 Days</option>
                  <option value="TODAY">Today Only</option>
                </select>
              </div>
            </div>

            <div className="flex gap-3">
              <Button onClick={handleRunCustom} disabled={loading} className="flex items-center gap-2">
                <BarChart3 className="w-4 h-4" />
                {loading ? 'Running Query...' : 'Run Custom Report'}
              </Button>
              {customResult && (
                <Button variant="outline" onClick={handleExportExcel} className="flex items-center gap-2">
                  <FileSpreadsheet className="w-4 h-4 text-emerald-600" />
                  Export to Excel (.xlsx)
                </Button>
              )}
            </div>

            {/* Custom Query Result Table */}
            {customResult && (
              <div className="space-y-4 pt-2">
                <div className="border rounded-lg overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                      <tr>
                        {customResult.headers.map((h, i) => (
                          <th key={i} className="px-4 py-3 border-b">{h}</th>
                        ))}
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {customResult.rows.map((r, rIdx) => (
                        <tr key={rIdx} className="hover:bg-slate-50">
                          {customResult.headers.map((h, cIdx) => (
                            <td key={cIdx} className="px-4 py-2.5 font-medium text-slate-800">
                              {r[h] !== undefined ? String(r[h]) : '-'}
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}

      {/* Tab 3: Staff Permissions Manager (Default OFF) */}
      {activeTab === 'permissions' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-xl flex items-center gap-2">
              <Lock className="w-5 h-5 text-slate-700" />
              {lang === 'en' ? 'Staff Financial Permissions' : 'कर्मचारी आर्थिक परवानग्या'}
            </CardTitle>
            <CardDescription>
              {lang === 'en' 
                ? 'All financial metrics (Sales revenue, profit, expenses, collections, custom builder) are DEFAULT OFF for staff users.' 
                : 'सर्व आर्थिक मेट्रिक्स कर्मचाऱ्यांसाठी डीफॉल्ट बंद आहेत.'}
            </CardDescription>
          </CardHeader>
          <CardContent>
            {staffPerms.length === 0 ? (
              <div className="text-center py-8 text-slate-400">
                No staff members configured in this shop. Staff financial permissions default to OFF automatically.
              </div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3">Staff Username</th>
                      <th className="px-4 py-3 text-center">View Sales</th>
                      <th className="px-4 py-3 text-center">View Profit</th>
                      <th className="px-4 py-3 text-center">View Collections</th>
                      <th className="px-4 py-3 text-center">Export</th>
                      <th className="px-4 py-3 text-center">Custom Builder</th>
                      <th className="px-4 py-3 text-center">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {staffPerms.map((p, idx) => (
                      <tr key={p.userId}>
                        <td className="px-4 py-3 font-semibold">{p.username}</td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canViewSales} 
                            onChange={e => {
                              const updated = [...staffPerms]
                              updated[idx].canViewSales = e.target.checked
                              setStaffPerms(updated)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canViewProfit} 
                            onChange={e => {
                              const updated = [...staffPerms]
                              updated[idx].canViewProfit = e.target.checked
                              setStaffPerms(updated)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canViewCollections} 
                            onChange={e => {
                              const updated = [...staffPerms]
                              updated[idx].canViewCollections = e.target.checked
                              setStaffPerms(updated)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canExport} 
                            onChange={e => {
                              const updated = [...staffPerms]
                              updated[idx].canExport = e.target.checked
                              setStaffPerms(updated)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canCreateCustom} 
                            onChange={e => {
                              const updated = [...staffPerms]
                              updated[idx].canCreateCustom = e.target.checked
                              setStaffPerms(updated)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <Button 
                            size="sm" 
                            variant="outline"
                            onClick={async () => {
                              await saveStaffReportPermission(p)
                              alert('Permissions saved successfully')
                            }}
                          >
                            Save
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  )
}
