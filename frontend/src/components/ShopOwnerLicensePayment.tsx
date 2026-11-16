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
  XCircle,
  FileText,
  Eye,
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  getPaymentInstructions,
  getMyPaymentRequests,
  submitPaymentRequest,
  fetchScreenshotBlob,
} from '@/api/license'
import type {
  PublicPaymentInstructionsDto,
  PaymentRequestDto,
  CreatePaymentRequestForm,
} from '@/types'

export function ShopOwnerLicensePayment() {
  const [instructions, setInstructions] = useState<PublicPaymentInstructionsDto | null>(null)
  const [requests, setRequests] = useState<PaymentRequestDto[]>([])
  const [loading, setLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)
  const [copiedUpi, setCopiedUpi] = useState(false)

  // Form State
  const [amount, setAmount] = useState<number>(0)
  const [utr, setUtr] = useState('')
  const [paymentDate, setPaymentDate] = useState(new Date().toISOString().split('T')[0])
  const [paymentApp, setPaymentApp] = useState('GOOGLE_PAY')
  const [paymentMethod, setPaymentMethod] = useState('UPI')
  const [remarks, setRemarks] = useState('')
  const [screenshotFile, setScreenshotFile] = useState<File | null>(null)

  // Screenshot modal preview
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)

  const loadData = async () => {
    setLoading(true)
    setMsg(null)
    try {
      const [instr, reqs] = await Promise.all([
        getPaymentInstructions(),
        getMyPaymentRequests(),
      ])
      setInstructions(instr)
      setRequests(reqs)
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
    setTimeout(() => setCopiedUpi(false), 2000)
  }

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files[0]) {
      const file = e.target.files[0]
      if (file.size > 5 * 1024 * 1024) {
        setMsg({ text: 'Screenshot size must not exceed 5 MB', type: 'error' })
        return
      }
      setScreenshotFile(file)
    }
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setSubmitting(true)
    setMsg(null)

    if (!utr.trim()) {
      setMsg({ text: 'Please enter transaction reference / UTR number', type: 'error' })
      setSubmitting(false)
      return
    }

    try {
      const form: CreatePaymentRequestForm = {
        amount: Number(amount),
        transactionReference: utr.trim(),
        paymentDate,
        paymentApp,
        paymentMethod,
        remarks: remarks.trim() || undefined,
        screenshot: screenshotFile || undefined,
      }

      await submitPaymentRequest(form)
      setMsg({
        text: 'Payment request submitted successfully! Super Admin will verify credit and update your status.',
        type: 'success',
      })
      setUtr('')
      setRemarks('')
      setScreenshotFile(null)
      loadData()
    } catch (err: any) {
      setMsg({
        text: err.response?.data?.message || err.message || 'Payment submission failed',
        type: 'error',
      })
    } finally {
      setSubmitting(false)
    }
  }

  const viewScreenshot = async (reqId: number) => {
    try {
      const blob = await fetchScreenshotBlob(reqId)
      const url = URL.createObjectURL(blob)
      setPreviewUrl(url)
    } catch (err: any) {
      setMsg({ text: 'Could not load screenshot: ' + (err.message || 'Access denied'), type: 'error' })
    }
  }

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'APPROVED':
        return <Badge className="bg-emerald-600 text-white gap-1"><CheckCircle2 className="w-3 h-3" /> Verified</Badge>
      case 'PENDING':
        return <Badge className="bg-amber-500 text-white gap-1"><Clock className="w-3 h-3" /> Under Review</Badge>
      case 'REJECTED':
        return <Badge variant="destructive" className="gap-1"><XCircle className="w-3 h-3" /> Rejected</Badge>
      default:
        return <Badge variant="outline">{status}</Badge>
    }
  }

  return (
    <div className="space-y-6">
      {/* Notifications */}
      {msg && (
        <div
          className={`p-4 rounded-lg text-xs flex justify-between items-center ${
            msg.type === 'success'
              ? 'bg-emerald-50 border border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border border-rose-200 text-rose-800'
          }`}
        >
          <span>{msg.text}</span>
          <button onClick={() => setMsg(null)} className="font-bold ml-2">×</button>
        </div>
      )}

      {/* License Status Header Card */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <Card className="border-l-4 border-l-indigo-600">
          <CardHeader className="pb-2">
            <CardDescription className="text-xs font-semibold uppercase">Current License</CardDescription>
            <CardTitle className="text-xl flex items-center gap-2">
              <ShieldCheck className="w-5 h-5 text-indigo-600" />
              {instructions?.currentLicenseStatus || 'TRIAL_ACTIVE'}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">
            Plan: {instructions?.currentPlanCode || 'YEARLY'}
          </CardContent>
        </Card>

        <Card className="border-l-4 border-l-emerald-500">
          <CardHeader className="pb-2">
            <CardDescription className="text-xs font-semibold uppercase">Annual Subscription Price</CardDescription>
            <CardTitle className="text-xl text-emerald-700 font-extrabold">
              {instructions?.yearlyPrice != null ? `₹${instructions.yearlyPrice.toFixed(2)}` : 'Not Configured'}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">12 Months Full Platform Access</CardContent>
        </Card>

        <Card className="border-l-4 border-l-amber-500">
          <CardHeader className="pb-2">
            <CardDescription className="text-xs font-semibold uppercase">License Expiry</CardDescription>
            <CardTitle className="text-base text-slate-900 font-medium">
              {instructions?.licenseExpiresAt
                ? new Date(instructions.licenseExpiresAt).toLocaleDateString()
                : 'Active Trial'}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-slate-500">
            {instructions?.canSubmitPayment ? 'Payments open for renewal' : 'Awaiting admin pricing setup'}
          </CardContent>
        </Card>
      </div>

      {/* Instructions & Submission Form Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Platform Payment Instructions */}
        <div className="lg:col-span-5 space-y-4">
          <Card className="border-slate-200">
            <CardHeader>
              <div className="flex items-center gap-2">
                <QrCode className="w-5 h-5 text-indigo-600" />
                <CardTitle className="text-base">Platform Payment Details</CardTitle>
              </div>
              <CardDescription>
                Send your yearly subscription payment via UPI or Bank Transfer.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4 text-xs">
              {instructions?.upiId ? (
                <div className="p-3 bg-indigo-50 border border-indigo-100 rounded-lg space-y-2">
                  <div className="flex justify-between items-center">
                    <span className="text-slate-600 font-medium">UPI ID:</span>
                    <div className="flex items-center gap-1 font-mono font-bold text-indigo-900">
                      <span>{instructions.upiId}</span>
                      <Button
                        size="sm"
                        variant="ghost"
                        className="h-6 w-6 p-0"
                        onClick={() => copyToClipboard(instructions.upiId!)}
                        title="Copy UPI ID"
                      >
                        {copiedUpi ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                      </Button>
                    </div>
                  </div>
                  <div className="flex justify-between items-center">
                    <span className="text-slate-600 font-medium">Account Name:</span>
                    <span className="font-semibold text-slate-800">{instructions.accountHolderName}</span>
                  </div>
                </div>
              ) : (
                <div className="p-3 bg-amber-50 border border-amber-200 text-amber-800 rounded-lg text-xs">
                  Platform UPI details are currently being updated.
                </div>
              )}

              {instructions?.bankAccountNumber && (
                <div className="p-3 bg-slate-50 border border-slate-200 rounded-lg space-y-1.5">
                  <div className="font-semibold text-slate-700">Bank Transfer Details:</div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">Bank:</span>
                    <span className="font-medium">{instructions.bankName || 'State Bank'}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">Account No:</span>
                    <span className="font-mono font-medium">{instructions.bankAccountNumber}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-500">IFSC Code:</span>
                    <span className="font-mono font-medium">{instructions.ifscCode}</span>
                  </div>
                </div>
              )}

              {instructions?.paymentInstructions && (
                <div className="p-3 bg-slate-50 border border-slate-200 rounded-lg">
                  <div className="font-semibold text-slate-700 mb-1 flex items-center gap-1">
                    <FileText className="w-3.5 h-3.5 text-slate-500" />
                    Instructions:
                  </div>
                  <p className="text-slate-600 whitespace-pre-line leading-relaxed">
                    {instructions.paymentInstructions}
                  </p>
                </div>
              )}
            </CardContent>
          </Card>
        </div>

        {/* Right Column: Submit Payment Request Form */}
        <div className="lg:col-span-7">
          <Card>
            <CardHeader>
              <div className="flex items-center gap-2">
                <CreditCard className="w-5 h-5 text-emerald-600" />
                <CardTitle className="text-base">Submit Manual Payment Details</CardTitle>
              </div>
              <CardDescription>
                After making the UPI / Bank transfer, enter your transaction reference below.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {!instructions?.canSubmitPayment ? (
                <div className="p-4 bg-amber-50 border border-amber-200 text-amber-900 rounded-lg text-xs space-y-2">
                  <div className="flex items-center gap-2 font-semibold">
                    <AlertTriangle className="w-4 h-4 text-amber-600" />
                    {instructions?.statusMessage || 'Payment submission is currently unavailable.'}
                  </div>
                  <p>Please contact platform administration to configure the yearly subscription price.</p>
                </div>
              ) : (
                <form onSubmit={handleSubmit} className="space-y-4 text-xs">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label className="block font-medium text-slate-700 mb-1">Amount Paid (₹)</label>
                      <input
                        type="number"
                        step="0.01"
                        value={amount}
                        readOnly
                        className="w-full h-9 px-3 border border-slate-300 bg-slate-50 text-slate-700 font-bold rounded-lg cursor-not-allowed"
                      />
                      <span className="text-[10px] text-slate-400">Fixed annual subscription price</span>
                    </div>

                    <div>
                      <label className="block font-medium text-slate-700 mb-1">Payment Date *</label>
                      <input
                        type="date"
                        max={new Date().toISOString().split('T')[0]}
                        value={paymentDate}
                        onChange={(e) => setPaymentDate(e.target.value)}
                        required
                        className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label className="block font-medium text-slate-700 mb-1">Payment Method</label>
                      <select
                        value={paymentMethod}
                        onChange={(e) => setPaymentMethod(e.target.value)}
                        className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                      >
                        <option value="UPI">UPI Payment</option>
                        <option value="BANK_TRANSFER">Bank Transfer (IMPS / NEFT)</option>
                      </select>
                    </div>

                    <div>
                      <label className="block font-medium text-slate-700 mb-1">App Used *</label>
                      <select
                        value={paymentApp}
                        onChange={(e) => setPaymentApp(e.target.value)}
                        className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                      >
                        <option value="GOOGLE_PAY">Google Pay</option>
                        <option value="PHONEPE">PhonePe</option>
                        <option value="PAYTM">Paytm</option>
                        <option value="BANK_TRANSFER">Direct Net Banking</option>
                        <option value="OTHER">Other UPI App</option>
                      </select>
                    </div>
                  </div>

                  <div>
                    <label className="block font-medium text-slate-700 mb-1">
                      UTR / Transaction Reference *
                    </label>
                    <input
                      type="text"
                      placeholder="e.g. 12-digit UTR (428198765432)"
                      value={utr}
                      onChange={(e) => setUtr(e.target.value)}
                      required
                      className="w-full h-9 px-3 border border-slate-300 font-mono rounded-lg focus:ring-2 focus:ring-indigo-500"
                    />
                    <span className="text-[10px] text-slate-400">
                      Enter the exact 12-digit UPI reference from your receipt
                    </span>
                  </div>

                  <div>
                    <label className="block font-medium text-slate-700 mb-1">
                      Payment Screenshot (Optional, Max 5 MB)
                    </label>
                    <div className="flex items-center gap-2">
                      <input
                        type="file"
                        accept="image/png,image/jpeg,image/webp"
                        onChange={handleFileChange}
                        className="text-xs file:mr-2 file:py-1.5 file:px-3 file:rounded-lg file:border-0 file:text-xs file:font-semibold file:bg-indigo-50 file:text-indigo-700 hover:file:bg-indigo-100"
                      />
                      {screenshotFile && (
                        <span className="text-[11px] text-emerald-700 font-medium">
                          ✓ {screenshotFile.name} ({(screenshotFile.size / 1024).toFixed(1)} KB)
                        </span>
                      )}
                    </div>
                  </div>

                  <div>
                    <label className="block font-medium text-slate-700 mb-1">Remarks (Optional)</label>
                    <input
                      type="text"
                      placeholder="e.g. Paid from HDFC UPI handle"
                      value={remarks}
                      onChange={(e) => setRemarks(e.target.value)}
                      className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                    />
                  </div>

                  <Button
                    type="submit"
                    disabled={submitting}
                    className="w-full bg-emerald-600 hover:bg-emerald-700 text-white font-semibold"
                  >
                    {submitting ? 'Submitting Payment Request...' : 'Submit Payment Request'}
                  </Button>
                </form>
              )}
            </CardContent>
          </Card>
        </div>
      </div>

      {/* Submitted Payment Requests History Table */}
      <Card>
        <CardHeader>
          <div className="flex justify-between items-center">
            <div>
              <CardTitle className="text-base">Payment Request History</CardTitle>
              <CardDescription>Track status of your submitted license payment requests.</CardDescription>
            </div>
            <Button size="sm" variant="outline" onClick={loadData} disabled={loading}>
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-100 text-slate-600 uppercase font-semibold border-b border-slate-200">
                <tr>
                  <th className="px-4 py-3">Reference / UTR</th>
                  <th className="px-4 py-3">App</th>
                  <th className="px-4 py-3">Paid Date</th>
                  <th className="px-4 py-3">Amount</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Screenshot</th>
                  <th className="px-4 py-3">Admin Notes / Rejection</th>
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
                          <span>Verified by {r.reviewedBy}</span>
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
