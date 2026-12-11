import { useState, useEffect } from 'react'
import {
  ShieldCheck,
  CreditCard,
  QrCode,
  Copy,
  Check,
  AlertTriangle,
  RefreshCw,
  Clock,
  CheckCircle2,
  Eye,
  Key,
  Download,
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  getPaymentInstructions,
  getMyPaymentRequests,
  submitPaymentRequest,
  fetchScreenshotBlob,
  activateLicenseKey,
  getMyLicenseStatus,
  getMyNotifications,
  createHistoricalExport,
  getHistoricalExportDownloadUrl,
} from '@/api/license'
import type {
  PublicPaymentInstructionsDto,
  PaymentRequestDto,
  CreatePaymentRequestForm,
  LicenseStatusDto,
  ActivationSuccessResponseDto,
  LicenseNotificationDto,
  HistoricalExportResponseDto,
} from '@/types'

export function ShopOwnerLicensePayment({ onLicenseActivated }: { onLicenseActivated?: () => void } = {}) {
  const [instructions, setInstructions] = useState<PublicPaymentInstructionsDto | null>(null)
  const [licenseStatus, setLicenseStatus] = useState<LicenseStatusDto | null>(null)
  const [requests, setRequests] = useState<PaymentRequestDto[]>([])
  const [notifications, setNotifications] = useState<LicenseNotificationDto[]>([])
  const [loading, setLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)
  const [copiedUpi, setCopiedUpi] = useState(false)

  // Payment Form State
  const [amount, setAmount] = useState<number>(0)
  const [utr, setUtr] = useState('')
  const [paymentDate, setPaymentDate] = useState(new Date().toISOString().split('T')[0])
  const [paymentApp, setPaymentApp] = useState('GOOGLE_PAY')
  const [paymentMethod, setPaymentMethod] = useState('UPI')
  const [remarks, setRemarks] = useState('')
  const [screenshotFile, setScreenshotFile] = useState<File | null>(null)

  // License Activation State
  const [activationKeyInput, setActivationKeyInput] = useState('')
  const [showActivationConfirm, setShowActivationConfirm] = useState(false)
  const [activating, setActivating] = useState(false)
  const [activationSuccess, setActivationSuccess] = useState<ActivationSuccessResponseDto | null>(null)

  // Historical Export State
  const [exportCategory, setExportCategory] = useState('SALES')
  const [exportFormat, setExportFormat] = useState('XLSX')
  const [exportStartDate, setExportStartDate] = useState('')
  const [exportEndDate, setExportEndDate] = useState('')
  const [exporting, setExporting] = useState(false)
  const [exportResult, setExportResult] = useState<HistoricalExportResponseDto | null>(null)

  // Screenshot preview modal
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)

  const loadData = async () => {
    setLoading(true)
    setMsg(null)
    try {
      const [instr, reqs, lic, notifs] = await Promise.all([
        getPaymentInstructions(),
        getMyPaymentRequests(),
        getMyLicenseStatus().catch(() => null),
        getMyNotifications().catch(() => []),
      ])
      setInstructions(instr)
      setRequests(reqs)
      if (lic) setLicenseStatus(lic)
      setNotifications(notifs)
      if (instr.yearlyPrice) {
        setAmount(instr.yearlyPrice)
      }
    } catch (err: any) {
      setMsg({
        text: err.response?.data?.message || err.message || 'Failed to load license & payment data',
        type: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadData()
  }, [])

  const copyToClipboard = (text: string) => {
    navigator.clipboard.writeText(text)
    setCopiedUpi(true)
    setTimeout(() => setCopiedUpi(false), 2500)
  }

  const handleSubmitPayment = async (e: React.FormEvent) => {
    e.preventDefault()
    setMsg(null)
    if (!utr.trim()) {
      setMsg({ text: 'Please enter transaction reference / UTR', type: 'error' })
      return
    }
    setSubmitting(true)
    try {
      const form: CreatePaymentRequestForm = {
        amount,
        transactionReference: utr.trim(),
        paymentDate,
        paymentApp,
        paymentMethod,
        remarks: remarks.trim() || undefined,
        screenshot: screenshotFile || undefined,
      }
      await submitPaymentRequest(form)
      setMsg({
        text: 'Payment request submitted successfully! Platform Super Admin will verify credit and generate your license key.',
        type: 'success',
      })
      setUtr('')
      setRemarks('')
      setScreenshotFile(null)
      await loadData()
      onLicenseActivated?.()
    } catch (err: any) {
      setMsg({
        text: err.response?.data?.message || err.message || 'Failed to submit payment request',
        type: 'error',
      })
    } finally {
      setSubmitting(false)
    }
  }

  const handleActivateLicense = async () => {
    if (!activationKeyInput.trim()) {
      setMsg({ text: 'Please enter your license key', type: 'error' })
      return
    }
    setActivating(true)
    setMsg(null)
    setShowActivationConfirm(false)
    try {
      const res = await activateLicenseKey(activationKeyInput.trim())
      setActivationSuccess(res)
      setActivationKeyInput('')
      setMsg({
        text: 'License activated successfully! Your store is now active for 12 calendar months.',
        type: 'success',
      })
      await loadData()
      onLicenseActivated?.()
    } catch (err: any) {
      setMsg({
        text: err.response?.data?.message || err.message || 'License activation failed',
        type: 'error',
      })
    } finally {
      setActivating(false)
    }
  }

  const handleExportData = async (e: React.FormEvent) => {
    e.preventDefault()
    setExporting(true)
    setMsg(null)
    try {
      const res = await createHistoricalExport({
        exportCategory,
        fileFormat: exportFormat,
        startDate: exportStartDate || undefined,
        endDate: exportEndDate || undefined,
      })
      setExportResult(res)
      setMsg({
        text: `Export ready! ${res.recordCount} records processed. Click below to download.`,
        type: 'success',
      })
    } catch (err: any) {
      setMsg({
        text: err.response?.data?.message || err.message || 'Failed to generate export file',
        type: 'error',
      })
    } finally {
      setExporting(false)
    }
  }

  const viewScreenshot = async (id: number) => {
    try {
      const blob = await fetchScreenshotBlob(id)
      const url = URL.createObjectURL(blob)
      setPreviewUrl(url)
    } catch {
      setMsg({ text: 'Failed to preview screenshot', type: 'error' })
    }
  }

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'APPROVED':
      case 'ACTIVE':
        return <Badge className="bg-emerald-600 hover:bg-emerald-700 text-white font-medium">ACTIVE / APPROVED</Badge>
      case 'TRIAL_ACTIVE':
        return <Badge className="bg-blue-600 hover:bg-blue-700 text-white font-medium">TRIAL ACTIVE</Badge>
      case 'GRACE_PERIOD':
        return <Badge className="bg-amber-600 hover:bg-amber-700 text-white font-medium">GRACE PERIOD</Badge>
      case 'PENDING':
        return <Badge className="bg-amber-500 hover:bg-amber-600 text-white font-medium">UNDER REVIEW</Badge>
      case 'REJECTED':
      case 'EXPIRED':
        return <Badge className="bg-rose-600 hover:bg-rose-700 text-white font-medium">{status}</Badge>
      case 'SUSPENDED':
      case 'REVOKED':
        return <Badge className="bg-red-800 text-white font-medium">{status}</Badge>
      default:
        return <Badge variant="outline">{status}</Badge>
    }
  }

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {/* Top Banner / Status Overview */}
      <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4 bg-gradient-to-r from-indigo-900 to-indigo-700 text-white p-6 rounded-2xl shadow-sm">
        <div className="space-y-1">
          <div className="flex items-center gap-3">
            <ShieldCheck className="w-8 h-8 text-indigo-300" />
            <h2 className="text-2xl font-bold tracking-tight">Footwear Shop License & Subscription</h2>
          </div>
          <p className="text-indigo-200 text-sm">
            Manage your annual store license, activate verified keys, and process renewal payments.
          </p>
        </div>
        <div className="flex items-center gap-2">
          {notifications.length > 0 && (
            <Badge className="bg-white/20 text-white hover:bg-white/30 border-0">
              {notifications.length} Alerts
            </Badge>
          )}
          {licenseStatus && getStatusBadge(licenseStatus.licenseStatus)}
          <Button variant="outline" size="sm" onClick={loadData} disabled={loading} className="bg-white/10 hover:bg-white/20 text-white border-white/20">
            <RefreshCw className={`w-4 h-4 mr-1 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </Button>
        </div>
      </div>

      {msg && (
        <div
          className={`p-4 rounded-xl border text-sm flex items-start gap-3 shadow-sm ${
            msg.type === 'success'
              ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border-rose-200 text-rose-800'
          }`}
        >
          {msg.type === 'success' ? (
            <CheckCircle2 className="w-5 h-5 shrink-0 text-emerald-600 mt-0.5" />
          ) : (
            <AlertTriangle className="w-5 h-5 shrink-0 text-rose-600 mt-0.5" />
          )}
          <span>{msg.text}</span>
        </div>
      )}

      {/* SECTION 1: Current License Status & Online Key Activation */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Card A: Current License Details */}
        <Card className="shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4">
            <CardTitle className="text-base flex items-center gap-2 text-slate-800">
              <ShieldCheck className="w-5 h-5 text-indigo-600" />
              Active Subscription Details
            </CardTitle>
            <CardDescription>Real-time status of your store subscription license</CardDescription>
          </CardHeader>
          <CardContent className="pt-6 space-y-4">
            <div className="grid grid-cols-2 gap-4 text-sm">
              <div className="p-3 bg-slate-50 rounded-lg">
                <span className="text-xs text-slate-500 block">Current Plan</span>
                <span className="font-semibold text-slate-800 text-base">{licenseStatus?.planName || 'Yearly License'}</span>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg">
                <span className="text-xs text-slate-500 block">License Status</span>
                <div className="mt-1">{licenseStatus ? getStatusBadge(licenseStatus.licenseStatus) : <Badge variant="outline">LOADING</Badge>}</div>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg">
                <span className="text-xs text-slate-500 block">Validity Expiry</span>
                <span className="font-medium text-slate-800">
                  {licenseStatus?.paidExpiresAt
                    ? new Date(licenseStatus.paidExpiresAt).toLocaleDateString()
                    : licenseStatus?.trialExpiresAt
                    ? new Date(licenseStatus.trialExpiresAt).toLocaleDateString()
                    : 'N/A'}
                </span>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg">
                <span className="text-xs text-slate-500 block">Remaining Days</span>
                <span className="font-bold text-indigo-600 text-base">
                  {licenseStatus?.remainingDays !== undefined ? `${licenseStatus.remainingDays} Days` : '0 Days'}
                </span>
              </div>
            </div>

            {licenseStatus?.inGracePeriod && (
              <div className="p-3 bg-amber-50 border border-amber-200 rounded-lg text-xs text-amber-800 flex items-center gap-2">
                <Clock className="w-4 h-4 text-amber-600 shrink-0" />
                <span>You are in a 3-day grace period. Business operations will be blocked if not renewed immediately.</span>
              </div>
            )}
          </CardContent>
        </Card>

        {/* Card B: Online License Key Activation Form */}
        <Card className="shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4">
            <CardTitle className="text-base flex items-center gap-2 text-slate-800">
              <Key className="w-5 h-5 text-indigo-600" />
              Activate License Key
            </CardTitle>
            <CardDescription>Enter or paste your 26-character key received from Super Admin</CardDescription>
          </CardHeader>
          <CardContent className="pt-6 space-y-4">
            <div className="space-y-2">
              <label className="text-xs font-semibold text-slate-700">License Key (FSMS-XXXXX-XXXXX-XXXXX-XXXXX-XX)</label>
              <input
                type="text"
                placeholder="e.g. FSMS-23456-789AB-CDEFH-JKMNP-QR"
                value={activationKeyInput}
                onChange={(e) => setActivationKeyInput(e.target.value)}
                disabled={activating}
                className="w-full font-mono uppercase px-3 py-2 text-sm border rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500 bg-white"
              />
              <span className="text-[11px] text-slate-500 block">
                Spaces and hyphens are automatically normalized on submission. Key expires 30 days after generation.
              </span>
            </div>

            <Button
              onClick={() => setShowActivationConfirm(true)}
              disabled={activating || !activationKeyInput.trim()}
              className="w-full bg-indigo-600 hover:bg-indigo-700 text-white font-medium"
            >
              {activating ? (
                <>
                  <RefreshCw className="w-4 h-4 mr-2 animate-spin" /> Verifying & Activating...
                </>
              ) : (
                <>
                  <Key className="w-4 h-4 mr-2" /> Activate Annual License
                </>
              )}
            </Button>

            {activationSuccess && (
              <div className="p-4 bg-emerald-50 border border-emerald-200 rounded-lg space-y-2 text-xs text-emerald-900 mt-3">
                <div className="font-semibold text-sm flex items-center gap-1.5 text-emerald-700">
                  <CheckCircle2 className="w-4 h-4" /> Activation Successful!
                </div>
                <div>Plan: <span className="font-medium">{activationSuccess.licensePlan}</span></div>
                <div>Expiry: <span className="font-medium">{new Date(activationSuccess.expiryDate).toLocaleString()}</span></div>
                <div>Masked Key: <span className="font-mono font-medium">{activationSuccess.maskedLicenseKey}</span></div>
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      {/* SECTION 2: Payment Submission & UPI Instructions */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Instructions */}
        <Card className="lg:col-span-1 shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4">
            <CardTitle className="text-base flex items-center gap-2 text-slate-800">
              <QrCode className="w-5 h-5 text-indigo-600" />
              Payment Instructions
            </CardTitle>
          </CardHeader>
          <CardContent className="pt-6 space-y-4 text-sm">
            <div className="p-3 bg-indigo-50/50 rounded-lg border border-indigo-100 space-y-1">
              <span className="text-xs text-indigo-700 font-semibold block">Official Platform UPI ID</span>
              <div className="flex items-center justify-between">
                <span className="font-mono font-bold text-slate-800">{instructions?.upiId || 'platform@upi'}</span>
                <Button
                  size="sm"
                  variant="ghost"
                  className="h-7 text-xs gap-1 text-indigo-600"
                  onClick={() => copyToClipboard(instructions?.upiId || 'platform@upi')}
                >
                  {copiedUpi ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                  {copiedUpi ? 'Copied' : 'Copy'}
                </Button>
              </div>
            </div>

            <div className="space-y-1 text-xs text-slate-600">
              <span className="font-semibold text-slate-700 block">Bank Account Transfer:</span>
              <div>Account Holder: <span className="font-medium text-slate-800">{instructions?.accountHolderName || 'Footwear Platform'}</span></div>
              <div>Account Number: <span className="font-mono text-slate-800">{instructions?.bankAccountNumber || 'N/A'}</span></div>
              <div>IFSC Code: <span className="font-mono text-slate-800">{instructions?.ifscCode || 'N/A'}</span></div>
              <div>Bank: <span className="text-slate-800">{instructions?.bankName || 'N/A'}</span></div>
            </div>

            <div className="p-3 bg-slate-50 rounded-lg text-xs text-slate-600 space-y-1">
              <span className="font-semibold text-slate-700 block">Required Annual Amount:</span>
              <span className="text-xl font-bold text-indigo-700">₹{instructions?.yearlyPrice?.toFixed(2) || '4,999.00'}</span>
            </div>
          </CardContent>
        </Card>

        {/* Payment Submission Form */}
        <Card className="lg:col-span-2 shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4">
            <CardTitle className="text-base flex items-center gap-2 text-slate-800">
              <CreditCard className="w-5 h-5 text-indigo-600" />
              Submit Payment Request
            </CardTitle>
            <CardDescription>Enter the 12-digit UTR/transaction reference after completing transfer</CardDescription>
          </CardHeader>
          <CardContent className="pt-6">
            <form onSubmit={handleSubmitPayment} className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Payment Amount (₹)</label>
                  <input
                    type="number"
                    disabled
                    value={amount}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-slate-50 font-medium text-slate-800"
                  />
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Payment Method</label>
                  <select
                    value={paymentMethod}
                    onChange={(e) => setPaymentMethod(e.target.value)}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                  >
                    <option value="UPI">UPI Transfer</option>
                    <option value="BANK_TRANSFER">Direct Bank Transfer</option>
                  </select>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Payment App / Channel</label>
                  <select
                    value={paymentApp}
                    onChange={(e) => setPaymentApp(e.target.value)}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                  >
                    <option value="GOOGLE_PAY">Google Pay (GPay)</option>
                    <option value="PHONEPE">PhonePe</option>
                    <option value="PAYTM">Paytm</option>
                    <option value="BANK_TRANSFER">Bank NetBanking / IMPS / NEFT</option>
                    <option value="OTHER">Other UPI App</option>
                  </select>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Payment Date</label>
                  <input
                    type="date"
                    max={new Date().toISOString().split('T')[0]}
                    value={paymentDate}
                    onChange={(e) => setPaymentDate(e.target.value)}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                  />
                </div>

                <div className="space-y-1.5 md:col-span-2">
                  <label className="text-xs font-semibold text-slate-700">
                    Transaction Reference / UTR Number <span className="text-rose-600">*</span>
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. 432109876543 (from UPI receipt)"
                    value={utr}
                    onChange={(e) => setUtr(e.target.value)}
                    className="w-full font-mono px-3 py-2 text-sm border rounded-lg bg-white"
                  />
                </div>

                <div className="space-y-1.5 md:col-span-2">
                  <label className="text-xs font-semibold text-slate-700">Payment Screenshot (Optional)</label>
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={(e) => setScreenshotFile(e.target.files?.[0] || null)}
                    className="w-full text-xs text-slate-500 file:mr-3 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-indigo-50 file:text-indigo-700 hover:file:bg-indigo-100"
                  />
                </div>
              </div>

              <Button
                type="submit"
                disabled={submitting}
                className="w-full bg-slate-900 hover:bg-slate-800 text-white font-medium"
              >
                {submitting ? (
                  <>
                    <RefreshCw className="w-4 h-4 mr-2 animate-spin" /> Submitting Request...
                  </>
                ) : (
                  'Submit Payment for Super Admin Verification'
                )}
              </Button>
            </form>
          </CardContent>
        </Card>
      </div>

      {/* SECTION 3: Historical Business Data Export (for Active or Expired Tenants) */}
      <Card className="shadow-sm border-slate-200">
        <CardHeader className="bg-slate-50 border-b pb-4">
          <CardTitle className="text-base flex items-center gap-2 text-slate-800">
            <Download className="w-5 h-5 text-indigo-600" />
            Historical Business Data Export
          </CardTitle>
          <CardDescription>
            Export sales, products, and inventory data with bilingual (English + Marathi) headers in CSV, Excel, or PDF.
          </CardDescription>
        </CardHeader>
        <CardContent className="pt-6">
          <form onSubmit={handleExportData} className="grid grid-cols-1 md:grid-cols-4 gap-4 items-end">
            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700">Export Category</label>
              <select
                value={exportCategory}
                onChange={(e) => setExportCategory(e.target.value)}
                className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
              >
                <option value="SALES">Sales Transactions</option>
                <option value="INVENTORY">Inventory & Stock</option>
                <option value="PRODUCTS">Product Catalog</option>
                <option value="RETURNS">Returns & Exchanges</option>
                <option value="ALL">Complete Store Summary</option>
              </select>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700">File Format</label>
              <select
                value={exportFormat}
                onChange={(e) => setExportFormat(e.target.value)}
                className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
              >
                <option value="XLSX">Excel Spreadsheet (.xlsx)</option>
                <option value="CSV">CSV (UTF-8 BOM)</option>
                <option value="PDF">PDF Report (Devanagari Font)</option>
              </select>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700">Date Range (Optional)</label>
              <div className="grid grid-cols-2 gap-2">
                <input
                  type="date"
                  value={exportStartDate}
                  onChange={(e) => setExportStartDate(e.target.value)}
                  className="px-2 py-1.5 text-xs border rounded-lg bg-white"
                />
                <input
                  type="date"
                  value={exportEndDate}
                  onChange={(e) => setExportEndDate(e.target.value)}
                  className="px-2 py-1.5 text-xs border rounded-lg bg-white"
                />
              </div>
            </div>

            <div>
              <Button type="submit" disabled={exporting} className="w-full bg-indigo-600 hover:bg-indigo-700 text-white font-medium text-xs h-9">
                {exporting ? <RefreshCw className="w-3.5 h-3.5 mr-1 animate-spin" /> : <Download className="w-3.5 h-3.5 mr-1" />}
                Generate Export
              </Button>
            </div>
          </form>

          {exportResult && (
            <div className="mt-4 p-3 bg-indigo-50/60 border border-indigo-100 rounded-lg flex items-center justify-between text-xs">
              <div>
                <span className="font-semibold text-slate-800">Export Ready: </span>
                <span className="text-slate-600">{exportResult.shopName} ({exportResult.exportCategory}) - {exportResult.recordCount} records</span>
                <div className="text-[11px] text-slate-500 font-mono">SHA-256: {exportResult.checksumSha256?.substring(0, 16)}... (Valid for 15m)</div>
              </div>
              <a
                href={getHistoricalExportDownloadUrl(exportResult.downloadToken)}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 px-3 py-1.5 bg-indigo-600 hover:bg-indigo-700 text-white rounded-md text-xs font-medium"
              >
                <Download className="w-3.5 h-3.5" /> Download File
              </a>
            </div>
          )}
        </CardContent>
      </Card>

      {/* SECTION 4: Payment Requests History */}
      <Card className="shadow-sm border-slate-200">
        <CardHeader className="bg-slate-50 border-b pb-4">
          <CardTitle className="text-base flex items-center gap-2 text-slate-800">
            <Clock className="w-5 h-5 text-indigo-600" />
            Payment Requests & Verification History
          </CardTitle>
        </CardHeader>
        <CardContent className="p-0">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs text-slate-700">
              <thead className="bg-slate-100 text-slate-600 font-semibold border-b">
                <tr>
                  <th className="px-4 py-3">Reference / UTR</th>
                  <th className="px-4 py-3">App</th>
                  <th className="px-4 py-3">Paid Date</th>
                  <th className="px-4 py-3">Amount</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Screenshot</th>
                  <th className="px-4 py-3">Super Admin Review</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {requests.length === 0 ? (
                  <tr>
                    <td colSpan={7} className="px-4 py-6 text-center text-slate-500">
                      No payment requests submitted yet.
                    </td>
                  </tr>
                ) : (
                  requests.map((r) => (
                    <tr key={r.id} className="hover:bg-slate-50 transition-colors">
                      <td className="px-4 py-3 font-mono font-semibold text-indigo-900">{r.transactionReference}</td>
                      <td className="px-4 py-3">{r.paymentApp}</td>
                      <td className="px-4 py-3">{r.paymentDate}</td>
                      <td className="px-4 py-3 font-bold">₹{r.amount.toFixed(2)}</td>
                      <td className="px-4 py-3">{getStatusBadge(r.paymentRequestStatus)}</td>
                      <td className="px-4 py-3">
                        {r.hasScreenshot ? (
                          <Button
                            size="sm"
                            variant="ghost"
                            className="h-7 text-xs gap-1 text-indigo-600 hover:text-indigo-800"
                            onClick={() => viewScreenshot(r.id)}
                          >
                            <Eye className="w-3.5 h-3.5" /> View
                          </Button>
                        ) : (
                          <span className="text-slate-400">None</span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-slate-600">
                        {r.rejectionReason ? (
                          <span className="text-rose-600 font-medium">{r.rejectionReason}</span>
                        ) : r.reviewedBy ? (
                          <span className="text-emerald-700 font-medium">Verified by {r.reviewedBy}</span>
                        ) : (
                          <span className="text-slate-400">Pending review</span>
                        )}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      {/* Confirmation Dialog for Key Activation */}
      {showActivationConfirm && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4">
            <h3 className="font-bold text-base text-slate-900 flex items-center gap-2">
              <AlertTriangle className="w-5 h-5 text-amber-600" />
              Confirm License Activation
            </h3>
            <p className="text-xs text-slate-600">
              Activating this license key will immediately start your 12-calendar-month paid subscription and replace any active trial.
              Keys are single-use and bound exclusively to your shop tenant.
            </p>
            <div className="p-3 bg-slate-50 rounded-lg text-xs font-mono font-semibold text-slate-800 break-all">
              {activationKeyInput.trim()}
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setShowActivationConfirm(false)}>
                Cancel
              </Button>
              <Button size="sm" className="bg-indigo-600 hover:bg-indigo-700 text-white" onClick={handleActivateLicense}>
                Confirm & Activate
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* Screenshot Preview Modal */}
      {previewUrl && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-lg w-full p-4 space-y-4">
            <div className="flex justify-between items-center border-b pb-2">
              <h3 className="font-semibold text-sm">Payment Screenshot Preview</h3>
              <button
                onClick={() => {
                  URL.revokeObjectURL(previewUrl)
                  setPreviewUrl(null)
                }}
                className="text-slate-500 hover:text-slate-700 font-bold"
              >
                ✕
              </button>
            </div>
            <div className="flex justify-center bg-slate-100 p-2 rounded-lg max-h-96 overflow-auto">
              <img src={previewUrl} alt="Payment Screenshot" className="max-h-80 object-contain rounded" />
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
