import { useState, useEffect } from 'react'
import {
  CreditCard,
  Search,
  RefreshCw,
  CheckCircle2,
  XCircle,
  Clock,
  Eye,
  Settings,
  AlertTriangle,
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  getAdminPlatformPaymentConfig,
  updateAdminPlatformPaymentConfig,
  getAdminPaymentRequests,
  verifyPaymentRequest,
  rejectPaymentRequest,
  fetchScreenshotBlob,
} from '@/api/license'
import type {
  PlatformPaymentConfigDto,
  PaymentRequestDto,
  PaymentRequestStatus,
} from '@/types'

export function SuperAdminPaymentManagement() {
  const [activeTab, setActiveTab] = useState<'requests' | 'settings'>('requests')

  // Config State
  const [config, setConfig] = useState<PlatformPaymentConfigDto>({
    upiId: '',
    accountHolderName: '',
    bankAccountNumber: '',
    ifscCode: '',
    bankName: '',
    paymentInstructions: '',
    isActive: true,
    yearlyPlanPrice: 4999,
  })
  const [configSaving, setConfigSaving] = useState(false)

  // Requests State
  const [requests, setRequests] = useState<PaymentRequestDto[]>([])
  const [statusFilter, setStatusFilter] = useState<string>('ALL')
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)

  // Verification Dialog
  const [verifyingRequest, setVerifyingRequest] = useState<PaymentRequestDto | null>(null)
  const [actualAmount, setActualAmount] = useState<number>(0)
  const [actualTransactionReference, setActualTransactionReference] = useState<string>('')
  const [actualPaymentDate, setActualPaymentDate] = useState<string>('')
  const [verifyNotes, setVerifyNotes] = useState('')
  const [actionLoading, setActionLoading] = useState(false)

  // Rejection Dialog
  const [rejectingRequest, setRejectingRequest] = useState<PaymentRequestDto | null>(null)
  const [rejectReason, setRejectReason] = useState('')

  // Screenshot Preview
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)

  const loadConfig = async () => {
    try {
      const data = await getAdminPlatformPaymentConfig()
      setConfig(data)
    } catch (err: any) {
      setMsg({ text: 'Failed to load platform payment configuration', type: 'error' })
    }
  }

  const loadRequests = async () => {
    setLoading(true)
    try {
      const params: any = {}
      if (statusFilter !== 'ALL') {
        params.status = statusFilter
      }
      if (search.trim()) {
        params.search = search.trim()
      }
      const data = await getAdminPaymentRequests(params)
      setRequests(data.content || [])
    } catch (err: any) {
      setMsg({ text: 'Failed to load payment requests', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadConfig()
    loadRequests()
  }, [statusFilter])

  const handleConfigSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setConfigSaving(true)
    setMsg(null)
    try {
      const updated = await updateAdminPlatformPaymentConfig(config)
      setConfig(updated)
      setMsg({ text: 'Platform payment configuration & plan price saved successfully', type: 'success' })
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Failed to save configuration', type: 'error' })
    } finally {
      setConfigSaving(false)
    }
  }

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault()
    loadRequests()
  }

  const handleVerify = async () => {
    if (!verifyingRequest) return
    if (!actualAmount || actualAmount <= 0) {
      setMsg({ text: 'Actual verified amount must be greater than zero', type: 'error' })
      return
    }
    if (!actualTransactionReference.trim()) {
      setMsg({ text: 'Actual transaction reference / UTR is required', type: 'error' })
      return
    }
    if (!actualPaymentDate) {
      setMsg({ text: 'Actual payment date is required', type: 'error' })
      return
    }

    setActionLoading(true)
    try {
      await verifyPaymentRequest(verifyingRequest.id, {
        actualAmount,
        actualTransactionReference: actualTransactionReference.trim(),
        actualPaymentDate,
        notes: verifyNotes.trim() || undefined,
      })
      setMsg({
        text: `Payment #${verifyingRequest.id} (Verified UTR: ${actualTransactionReference.trim().toUpperCase()}) verified and recorded into ledger`,
        type: 'success',
      })
      setVerifyingRequest(null)
      setVerifyNotes('')
      loadRequests()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Verification failed', type: 'error' })
    } finally {
      setActionLoading(false)
    }
  }

  const handleReject = async () => {
    if (!rejectingRequest) return
    if (!rejectReason.trim()) {
      setMsg({ text: 'Rejection reason is required', type: 'error' })
      return
    }
    setActionLoading(true)
    try {
      await rejectPaymentRequest(rejectingRequest.id, rejectReason.trim())
      setMsg({
        text: `Payment #${rejectingRequest.id} rejected with reason: ${rejectReason.trim()}`,
        type: 'success',
      })
      setRejectingRequest(null)
      setRejectReason('')
      loadRequests()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Rejection failed', type: 'error' })
    } finally {
      setActionLoading(false)
    }
  }

  const viewScreenshot = async (reqId: number) => {
    try {
      const blob = await fetchScreenshotBlob(reqId)
      const url = URL.createObjectURL(blob)
      setPreviewUrl(url)
    } catch (err: any) {
      setMsg({ text: 'Could not load screenshot: ' + (err.message || 'Access error'), type: 'error' })
    }
  }

  const getStatusBadge = (status: PaymentRequestStatus) => {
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
      {/* Tab Navigation */}
      <div className="flex border-b border-slate-200 gap-4 text-xs font-semibold">
        <button
          onClick={() => setActiveTab('requests')}
          className={`pb-2 flex items-center gap-1.5 border-b-2 transition-colors ${
            activeTab === 'requests'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <CreditCard className="w-4 h-4" />
          Tenant Payment Requests
        </button>
        <button
          onClick={() => setActiveTab('settings')}
          className={`pb-2 flex items-center gap-1.5 border-b-2 transition-colors ${
            activeTab === 'settings'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Settings className="w-4 h-4" />
          Platform Payment Details & Pricing
        </button>
      </div>

      {/* Notifications */}
      {msg && (
        <div
          className={`p-3 rounded-lg text-xs flex justify-between items-center ${
            msg.type === 'success'
              ? 'bg-emerald-50 border border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border border-rose-200 text-rose-800'
          }`}
        >
          <span>{msg.text}</span>
          <button onClick={() => setMsg(null)} className="font-bold ml-2">×</button>
        </div>
      )}

      {/* TAB 1: Payment Requests Table */}
      {activeTab === 'requests' && (
        <Card>
          <CardHeader>
            <div className="flex flex-col sm:flex-row justify-between sm:items-center gap-4">
              <div>
                <CardTitle className="text-xl">Tenant License Payment Requests</CardTitle>
                <CardDescription>
                  Review submitted manual payments, inspect bank credit, and verify or reject.
                </CardDescription>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {/* Status Filter */}
                <select
                  value={statusFilter}
                  onChange={(e) => setStatusFilter(e.target.value)}
                  className="h-9 px-2.5 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                >
                  <option value="ALL">All Statuses</option>
                  <option value="PENDING">Pending (Under Review)</option>
                  <option value="APPROVED">Verified (Approved)</option>
                  <option value="REJECTED">Rejected</option>
                </select>

                {/* Search Form */}
                <form onSubmit={handleSearch} className="flex gap-2">
                  <div className="relative">
                    <Search className="w-3.5 h-3.5 text-slate-400 absolute left-2.5 top-2.5" />
                    <input
                      type="text"
                      placeholder="Search shop or UTR..."
                      value={search}
                      onChange={(e) => setSearch(e.target.value)}
                      className="h-9 pl-8 pr-2.5 rounded-lg border border-slate-300 text-xs w-48 focus:ring-2 focus:ring-indigo-500"
                    />
                  </div>
                  <Button type="submit" size="sm" variant="default" className="h-9">Search</Button>
                  <Button type="button" size="sm" variant="outline" className="h-9" onClick={loadRequests} disabled={loading}>
                    <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
                  </Button>
                </form>
              </div>
            </div>
          </CardHeader>
          <CardContent>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-100 text-slate-600 uppercase font-semibold border-b border-slate-200">
                  <tr>
                    <th className="px-4 py-3">Store / Tenant</th>
                    <th className="px-4 py-3">Amount</th>
                    <th className="px-4 py-3">Reference / UTR</th>
                    <th className="px-4 py-3">Paid Date & App</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Screenshot</th>
                    <th className="px-4 py-3">Submitted At</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {requests.length === 0 ? (
                    <tr>
                      <td colSpan={8} className="px-4 py-6 text-center text-slate-500">
                        {loading ? 'Loading payment requests...' : 'No payment requests found.'}
                      </td>
                    </tr>
                  ) : (
                    requests.map((r) => (
                      <tr key={r.id} className="hover:bg-slate-50 transition-colors">
                        <td className="px-4 py-3">
                          <div className="font-semibold text-slate-900">{r.shopName || r.tenantId}</div>
                          <div className="font-mono text-[10px] text-slate-400">{r.tenantId}</div>
                        </td>
                        <td className="px-4 py-3 font-bold text-slate-900">
                          <div>₹{r.amount.toFixed(2)}</div>
                          {r.verifiedAmount && (
                            <div className="text-[10px] text-emerald-700 font-normal">Credited: ₹{r.verifiedAmount.toFixed(2)}</div>
                          )}
                        </td>
                        <td className="px-4 py-3 font-mono font-semibold text-indigo-900">
                          <div>{r.transactionReference}</div>
                          {r.verifiedTransactionReference && r.verifiedTransactionReference !== r.transactionReference && (
                            <div className="text-[10px] text-emerald-700 font-normal">Verified: {r.verifiedTransactionReference}</div>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <div>{r.paymentDate}</div>
                          <div className="text-[10px] text-slate-500">{r.paymentApp}</div>
                        </td>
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
                        <td className="px-4 py-3 text-slate-500">
                          {new Date(r.submittedAt).toLocaleDateString()}
                        </td>
                        <td className="px-4 py-3 text-right space-x-1.5">
                          {r.paymentRequestStatus === 'PENDING' ? (
                            <>
                              <Button
                                size="sm"
                                variant="default"
                                className="h-7 text-xs bg-emerald-600 hover:bg-emerald-700"
                                onClick={() => {
                                  setVerifyingRequest(r)
                                  setActualAmount(r.amount)
                                  setActualTransactionReference(r.transactionReference)
                                  setActualPaymentDate(r.paymentDate)
                                  setVerifyNotes('')
                                }}
                              >
                                Verify
                              </Button>
                              <Button
                                size="sm"
                                variant="destructive"
                                className="h-7 text-xs"
                                onClick={() => setRejectingRequest(r)}
                              >
                                Reject
                              </Button>
                            </>
                          ) : r.paymentRequestStatus === 'APPROVED' ? (
                            <span className="text-[11px] text-emerald-700 font-medium">✓ Verified</span>
                          ) : (
                            <span className="text-[11px] text-rose-600 font-medium" title={r.rejectionReason}>
                              ✗ Rejected
                            </span>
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
      )}

      {/* TAB 2: Platform Payment Configuration */}
      {activeTab === 'settings' && (
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Settings className="w-5 h-5 text-indigo-600" />
              <CardTitle className="text-xl">Platform Payment Details & Pricing</CardTitle>
            </div>
            <CardDescription>
              Configure the receiving UPI account, bank details, and annual license price displayed to Shop Owners.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleConfigSubmit} className="space-y-4 text-xs max-w-2xl">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block font-medium text-slate-700 mb-1">Platform UPI ID *</label>
                  <input
                    type="text"
                    value={config.upiId}
                    onChange={(e) => setConfig({ ...config, upiId: e.target.value })}
                    required
                    placeholder="e.g. platform@upi"
                    className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-medium text-slate-700 mb-1">Account Holder Name *</label>
                  <input
                    type="text"
                    value={config.accountHolderName}
                    onChange={(e) => setConfig({ ...config, accountHolderName: e.target.value })}
                    required
                    placeholder="e.g. Footwear SaaS Platform"
                    className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                <div>
                  <label className="block font-medium text-slate-700 mb-1">Bank Name (Optional)</label>
                  <input
                    type="text"
                    value={config.bankName || ''}
                    onChange={(e) => setConfig({ ...config, bankName: e.target.value })}
                    placeholder="e.g. State Bank of India"
                    className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-medium text-slate-700 mb-1">Account Number (Optional)</label>
                  <input
                    type="text"
                    value={config.bankAccountNumber || ''}
                    onChange={(e) => setConfig({ ...config, bankAccountNumber: e.target.value })}
                    placeholder="e.g. 98765432101234"
                    className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-medium text-slate-700 mb-1">IFSC Code (Optional)</label>
                  <input
                    type="text"
                    value={config.ifscCode || ''}
                    onChange={(e) => setConfig({ ...config, ifscCode: e.target.value })}
                    placeholder="e.g. SBIN0001234"
                    className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block font-medium text-slate-700 mb-1">Yearly License Price (₹) *</label>
                  <input
                    type="number"
                    step="0.01"
                    min="1"
                    value={config.yearlyPlanPrice || ''}
                    onChange={(e) => setConfig({ ...config, yearlyPlanPrice: Number(e.target.value) })}
                    required
                    placeholder="e.g. 4999.00"
                    className="w-full h-9 px-3 border border-slate-300 font-bold rounded-lg focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div className="flex items-center pt-6">
                  <label className="flex items-center gap-2 cursor-pointer font-medium text-slate-700">
                    <input
                      type="checkbox"
                      checked={config.isActive ?? true}
                      onChange={(e) => setConfig({ ...config, isActive: e.target.checked })}
                      className="rounded text-indigo-600 focus:ring-indigo-500 h-4 w-4"
                    />
                    Accept Manual Payments (Active)
                  </label>
                </div>
              </div>

              <div>
                <label className="block font-medium text-slate-700 mb-1">Payment Instructions to Shop Owners</label>
                <textarea
                  rows={4}
                  value={config.paymentInstructions || ''}
                  onChange={(e) => setConfig({ ...config, paymentInstructions: e.target.value })}
                  placeholder="Enter detailed transfer guidance and instructions for shop owners..."
                  className="w-full p-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-indigo-500"
                />
              </div>

              <Button
                type="submit"
                disabled={configSaving}
                className="bg-indigo-600 hover:bg-indigo-700 text-white font-semibold"
              >
                {configSaving ? 'Saving Platform Details...' : 'Save Payment Details & Price'}
              </Button>
            </form>
          </CardContent>
        </Card>
      )}

      {/* Verification Confirmation Modal */}
      {verifyingRequest && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4 text-xs">
            <div className="flex justify-between items-center border-b pb-2">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="w-5 h-5 text-emerald-600" />
                <h3 className="font-bold text-sm text-slate-900">Verify UPI / Bank Payment</h3>
              </div>
              <button onClick={() => setVerifyingRequest(null)} className="text-slate-400 hover:text-slate-600 font-bold">✕</button>
            </div>

            <div className="bg-slate-50 p-3 rounded-lg space-y-1.5 border border-slate-200">
              <div className="flex justify-between">
                <span className="text-slate-500">Shop:</span>
                <span className="font-bold text-slate-800">{verifyingRequest.shopName || verifyingRequest.tenantId}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Submitted UTR:</span>
                <span className="font-mono font-bold text-indigo-900">{verifyingRequest.transactionReference}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Submitted Amount:</span>
                <span className="font-extrabold text-emerald-700">₹{verifyingRequest.amount.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Submitted Date:</span>
                <span>{verifyingRequest.paymentDate} ({verifyingRequest.paymentApp})</span>
              </div>
            </div>

            <div className="space-y-3 border-t pt-2">
              <div className="font-semibold text-slate-800 text-xs">Verify Against Bank Credit</div>
              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block text-[11px] font-medium text-slate-600 mb-0.5">Actual Amount Credited (₹) *</label>
                  <input
                    type="number"
                    step="0.01"
                    min="1"
                    value={actualAmount}
                    onChange={(e) => setActualAmount(parseFloat(e.target.value) || 0)}
                    className="w-full h-8 px-2 border border-slate-300 rounded focus:ring-1 focus:ring-emerald-500"
                    required
                  />
                </div>
                <div>
                  <label className="block text-[11px] font-medium text-slate-600 mb-0.5">Actual Credit Date *</label>
                  <input
                    type="date"
                    value={actualPaymentDate}
                    onChange={(e) => setActualPaymentDate(e.target.value)}
                    className="w-full h-8 px-2 border border-slate-300 rounded focus:ring-1 focus:ring-emerald-500"
                    required
                  />
                </div>
              </div>
              <div>
                <label className="block text-[11px] font-medium text-slate-600 mb-0.5">Actual Transaction Reference / UTR *</label>
                <input
                  type="text"
                  value={actualTransactionReference}
                  onChange={(e) => setActualTransactionReference(e.target.value)}
                  className="w-full h-8 px-2 font-mono border border-slate-300 rounded focus:ring-1 focus:ring-emerald-500"
                  required
                />
              </div>
            </div>

            <div className="p-3 bg-amber-50 border border-amber-200 text-amber-900 rounded-lg flex items-start gap-2">
              <AlertTriangle className="w-4 h-4 text-amber-600 mt-0.5 shrink-0" />
              <span>
                Please ensure the credit of <strong>₹{actualAmount ? actualAmount.toFixed(2) : '0.00'}</strong> actually reflects in your platform bank account before confirming.
              </span>
            </div>

            <div>
              <label className="block font-medium text-slate-700 mb-1">Verification Notes (Optional)</label>
              <input
                type="text"
                placeholder="e.g. Bank statement credit verified on 16-Nov"
                value={verifyNotes}
                onChange={(e) => setVerifyNotes(e.target.value)}
                className="w-full h-9 px-3 border border-slate-300 rounded-lg focus:ring-2 focus:ring-emerald-500"
              />
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setVerifyingRequest(null)}>Cancel</Button>
              <Button
                variant="default"
                size="sm"
                className="bg-emerald-600 hover:bg-emerald-700"
                onClick={handleVerify}
                disabled={actionLoading}
              >
                {actionLoading ? 'Verifying...' : 'Confirm Credit & Record Payment'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* Rejection Modal */}
      {rejectingRequest && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4 text-xs">
            <div className="flex justify-between items-center border-b pb-2">
              <div className="flex items-center gap-2">
                <XCircle className="w-5 h-5 text-rose-600" />
                <h3 className="font-bold text-sm text-slate-900">Reject Payment Request</h3>
              </div>
              <button onClick={() => setRejectingRequest(null)} className="text-slate-400 hover:text-slate-600 font-bold">✕</button>
            </div>

            <p className="text-slate-600">
              Provide a clear reason for rejecting payment request #{rejectingRequest.id} (UTR: {rejectingRequest.transactionReference}). The Shop Owner will see this message.
            </p>

            <div>
              <label className="block font-medium text-slate-700 mb-1">Rejection Reason *</label>
              <textarea
                rows={3}
                placeholder="e.g. UTR not found in bank statement, or amount mismatch."
                value={rejectReason}
                onChange={(e) => setRejectReason(e.target.value)}
                required
                className="w-full p-2.5 border border-slate-300 rounded-lg focus:ring-2 focus:ring-rose-500"
              />
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setRejectingRequest(null)}>Cancel</Button>
              <Button
                variant="destructive"
                size="sm"
                onClick={handleReject}
                disabled={actionLoading}
              >
                {actionLoading ? 'Rejecting...' : 'Confirm Rejection'}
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
