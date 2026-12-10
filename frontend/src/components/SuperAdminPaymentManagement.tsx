import { useState, useEffect } from 'react'
import {
  CheckCircle2,
  Eye,
  Settings,
  AlertTriangle,
  Key,
  Lock,
  Unlock,
  Copy,
  Check,
  Download,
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
  getKeyConfirmationDetails,
  generateLicenseKey,
  issueDirectLicenseKey,
  regenerateLicenseKey,
  listAdminLicenseKeys,
  listActiveActivationLocks,
  unlockActivationLock,
  suspendTenantLicense,
  resumeTenantLicense,
  revokeTenantLicense,
} from '@/api/license'
import type {
  PlatformPaymentConfigDto,
  PaymentRequestDto,
  LicenseKeyConfirmationDto,
  GeneratedLicenseKeyResponseDto,
  AdminLicenseKeyDetailDto,
  ActivationLockDto,
  TenantProfileResponse,
} from '@/types'
import { getAdminTenants } from '@/api/tenant'

export function SuperAdminPaymentManagement() {
  const [activeTab, setActiveTab] = useState<'requests' | 'keys' | 'locks' | 'settings'>('requests')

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

  // Key Generation Confirmation Dialog
  const [confirmingKeyReq, setConfirmingKeyReq] = useState<LicenseKeyConfirmationDto | null>(null)
  const [keyGenerating, setKeyGenerating] = useState(false)
  const [newlyGeneratedKey, setNewlyGeneratedKey] = useState<GeneratedLicenseKeyResponseDto | null>(null)
  const [copiedKey, setCopiedKey] = useState(false)

  // Keys Tab State
  const [licenseKeys, setLicenseKeys] = useState<AdminLicenseKeyDetailDto[]>([])
  const [keyStatusFilter, setKeyStatusFilter] = useState('ALL')
  const [regeneratingKeyId, setRegeneratingKeyId] = useState<number | null>(null)
  const [regenerateReason, setRegenerateReason] = useState('')
  const [tenants, setTenants] = useState<TenantProfileResponse[]>([])
  const [directTenantId, setDirectTenantId] = useState('')
  const [directMonths, setDirectMonths] = useState(12)
  const [directNote, setDirectNote] = useState('')
  const [directIssuing, setDirectIssuing] = useState(false)

  // Locks Tab State
  const [locks, setLocks] = useState<ActivationLockDto[]>([])
  const [unlockingLockId, setUnlockingLockId] = useState<number | null>(null)
  const [unlockReason, setUnlockReason] = useState('')

  // Screenshot Preview
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)

  const loadConfig = async () => {
    try {
      const data = await getAdminPlatformPaymentConfig()
      setConfig(data)
    } catch {
      setMsg({ text: 'Failed to load platform payment configuration', type: 'error' })
    }
  }

  const loadRequests = async () => {
    try {
      const params: any = {}
      if (statusFilter !== 'ALL') params.status = statusFilter
      const data = await getAdminPaymentRequests(params)
      setRequests(data.content)
    } catch {
      setMsg({ text: 'Failed to load payment requests', type: 'error' })
    }
  }

  const loadLicenseKeys = async () => {
    try {
      const params: any = {}
      if (keyStatusFilter !== 'ALL') params.status = keyStatusFilter
      const data = await listAdminLicenseKeys(params)
      setLicenseKeys(data)
    } catch {
      setMsg({ text: 'Failed to load license keys', type: 'error' })
    }
  }

  const loadLocks = async () => {
    try {
      const data = await listActiveActivationLocks()
      setLocks(data)
    } catch {
      setMsg({ text: 'Failed to load activation locks', type: 'error' })
    }
  }

  useEffect(() => {
    loadConfig()
    loadRequests()
    loadLicenseKeys()
    loadLocks()
    getAdminTenants(undefined, 0, 100)
      .then((res) => setTenants((res.content || []).filter((t) => t.id !== 'platform')))
      .catch(() => {})
  }, [])

  const handleDirectIssueKey = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!directTenantId) return
    setDirectIssuing(true)
    setMsg(null)
    try {
      const res = await issueDirectLicenseKey({
        tenantId: directTenantId,
        validityMonths: directMonths,
        referenceNote: directNote.trim() || undefined,
        idempotencyKey: `direct-${directTenantId}-${Date.now()}`,
      })
      setNewlyGeneratedKey(res)
      setDirectNote('')
      setMsg({ text: `License key issued for ${res.shopName}`, type: 'success' })
      loadLicenseKeys()
    } catch (err: any) {
      setMsg({ text: err?.response?.data?.message || 'Failed to issue license key', type: 'error' })
    } finally {
      setDirectIssuing(false)
    }
  }

  useEffect(() => {
    if (activeTab === 'requests') loadRequests()
    if (activeTab === 'keys') loadLicenseKeys()
    if (activeTab === 'locks') loadLocks()
  }, [activeTab, statusFilter, keyStatusFilter])

  const openVerifyDialog = (r: PaymentRequestDto) => {
    setVerifyingRequest(r)
    setActualAmount(r.planPriceSnapshot || r.amount)
    setActualTransactionReference(r.transactionReference)
    setActualPaymentDate(r.paymentDate || new Date().toISOString().split('T')[0])
    setVerifyNotes('')
  }

  const handleVerifySubmit = async () => {
    if (!verifyingRequest) return
    setActionLoading(true)
    try {
      await verifyPaymentRequest(verifyingRequest.id, {
        actualAmount,
        actualTransactionReference: actualTransactionReference.trim(),
        actualPaymentDate,
        notes: verifyNotes.trim() || undefined,
      })
      setMsg({ text: `Payment request #${verifyingRequest.id} verified successfully! Ready for key generation.`, type: 'success' })
      setVerifyingRequest(null)
      await loadRequests()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Payment verification failed', type: 'error' })
    } finally {
      setActionLoading(false)
    }
  }

  const handleRejectSubmit = async () => {
    if (!rejectingRequest || !rejectReason.trim()) return
    setActionLoading(true)
    try {
      await rejectPaymentRequest(rejectingRequest.id, rejectReason.trim())
      setMsg({ text: `Payment request #${rejectingRequest.id} rejected.`, type: 'success' })
      setRejectingRequest(null)
      setRejectReason('')
      await loadRequests()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Failed to reject payment request', type: 'error' })
    } finally {
      setActionLoading(false)
    }
  }

  const handleOpenKeyConfirm = async (reqId: number) => {
    try {
      const details = await getKeyConfirmationDetails(reqId)
      setConfirmingKeyReq(details)
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || 'Could not fetch confirmation details', type: 'error' })
    }
  }

  const handleGenerateKeySubmit = async () => {
    if (!confirmingKeyReq) return
    setKeyGenerating(true)
    try {
      const res = await generateLicenseKey(confirmingKeyReq.paymentRequestId)
      setNewlyGeneratedKey(res)
      setConfirmingKeyReq(null)
      setMsg({ text: `License key generated for ${res.shopName}! Copy and share with the shop owner.`, type: 'success' })
      await loadRequests()
      await loadLicenseKeys()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Key generation failed', type: 'error' })
    } finally {
      setKeyGenerating(false)
    }
  }

  const handleRegenerateKeySubmit = async () => {
    if (!regeneratingKeyId || !regenerateReason.trim()) return
    setActionLoading(true)
    try {
      const res = await regenerateLicenseKey(regeneratingKeyId, regenerateReason.trim())
      setNewlyGeneratedKey(res)
      setRegeneratingKeyId(null)
      setRegenerateReason('')
      setMsg({ text: `License key regenerated successfully!`, type: 'success' })
      await loadLicenseKeys()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Regeneration failed', type: 'error' })
    } finally {
      setActionLoading(false)
    }
  }

  const handleUnlockSubmit = async () => {
    if (!unlockingLockId || !unlockReason.trim()) return
    setActionLoading(true)
    try {
      await unlockActivationLock(unlockingLockId, unlockReason.trim())
      setMsg({ text: 'Activation lock removed successfully.', type: 'success' })
      setUnlockingLockId(null)
      setUnlockReason('')
      await loadLocks()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Unlock failed', type: 'error' })
    } finally {
      setActionLoading(false)
    }
  }

  const handleSaveConfig = async (e: React.FormEvent) => {
    e.preventDefault()
    setConfigSaving(true)
    try {
      await updateAdminPlatformPaymentConfig(config)
      setMsg({ text: 'Platform payment configuration updated successfully.', type: 'success' })
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Failed to update configuration', type: 'error' })
    } finally {
      setConfigSaving(false)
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

  const exportKeysToCsv = () => {
    const headers = ['ID,Tenant ID,Shop Name,Masked Key,Status,Generated By,Generated At,Expires At,Activated At']
    const rows = licenseKeys.map((k) =>
      `"${k.id}","${k.tenantId}","${k.shopName}","${k.maskedKey}","${k.status}","${k.generatedBy}","${k.generatedAt}","${k.expiresAt || ''}","${k.activatedAt || ''}"`
    )
    const csvContent = '\uFEFF' + [headers, ...rows].join('\n')
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.setAttribute('download', `license_keys_${new Date().toISOString().split('T')[0]}.csv`)
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
  }

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'APPROVED':
      case 'ACTIVATED':
        return <Badge className="bg-emerald-600 hover:bg-emerald-700 text-white font-medium">{status}</Badge>
      case 'GENERATED':
        return <Badge className="bg-blue-600 hover:bg-blue-700 text-white font-medium">KEY GENERATED</Badge>
      case 'PENDING':
        return <Badge className="bg-amber-500 hover:bg-amber-600 text-white font-medium">UNDER REVIEW</Badge>
      case 'REJECTED':
      case 'EXPIRED':
      case 'INVALIDATED':
        return <Badge className="bg-rose-600 hover:bg-rose-700 text-white font-medium">{status}</Badge>
      default:
        return <Badge variant="outline">{status}</Badge>
    }
  }

  return (
    <div className="space-y-6 max-w-7xl mx-auto pb-12">
      {/* Top Header */}
      <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4 bg-slate-900 text-white p-6 rounded-2xl shadow-sm">
        <div className="space-y-1">
          <div className="flex items-center gap-3">
            <Key className="w-8 h-8 text-amber-400" />
            <h2 className="text-2xl font-bold tracking-tight">Platform License & Payment Management</h2>
          </div>
          <p className="text-slate-400 text-sm">
            Verify manual bank/UPI credits, generate secure cryptographic keys, monitor activation locks, and configure platform pricing.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button
            size="sm"
            variant={activeTab === 'requests' ? 'default' : 'outline'}
            onClick={() => setActiveTab('requests')}
            className={activeTab === 'requests' ? 'bg-amber-500 text-slate-900 font-bold' : 'text-slate-200 border-slate-700'}
          >
            Payments
          </Button>
          <Button
            size="sm"
            variant={activeTab === 'keys' ? 'default' : 'outline'}
            onClick={() => setActiveTab('keys')}
            className={activeTab === 'keys' ? 'bg-amber-500 text-slate-900 font-bold' : 'text-slate-200 border-slate-700'}
          >
            License Keys
          </Button>
          <Button
            size="sm"
            variant={activeTab === 'locks' ? 'default' : 'outline'}
            onClick={() => setActiveTab('locks')}
            className={activeTab === 'locks' ? 'bg-amber-500 text-slate-900 font-bold' : 'text-slate-200 border-slate-700'}
          >
            Locks {locks.length > 0 && <span className="ml-1 px-1.5 py-0.5 bg-rose-600 text-white rounded-full text-[10px]">{locks.length}</span>}
          </Button>
          <Button
            size="sm"
            variant={activeTab === 'settings' ? 'default' : 'outline'}
            onClick={() => setActiveTab('settings')}
            className={activeTab === 'settings' ? 'bg-amber-500 text-slate-900 font-bold' : 'text-slate-200 border-slate-700'}
          >
            Settings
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

      {/* TAB 1: Payment Verification & Key Generation */}
      {activeTab === 'requests' && (
        <Card className="shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4 flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base text-slate-800">Incoming Payment Requests</CardTitle>
              <CardDescription>Inspect manual UPI/bank credits before approving and generating license keys</CardDescription>
            </div>
            <div className="flex items-center gap-2">
              <select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
                className="text-xs border rounded-lg px-2.5 py-1.5 bg-white"
              >
                <option value="ALL">All Statuses</option>
                <option value="PENDING">Pending Review</option>
                <option value="APPROVED">Approved / Key Pending</option>
                <option value="REJECTED">Rejected</option>
              </select>
            </div>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-700">
                <thead className="bg-slate-100 text-slate-600 font-semibold border-b">
                  <tr>
                    <th className="px-4 py-3">Tenant / Shop</th>
                    <th className="px-4 py-3">Reference / UTR</th>
                    <th className="px-4 py-3">Amount</th>
                    <th className="px-4 py-3">App</th>
                    <th className="px-4 py-3">Paid Date</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Screenshot</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {requests.length === 0 ? (
                    <tr>
                      <td colSpan={8} className="px-4 py-6 text-center text-slate-500">
                        No payment requests match criteria.
                      </td>
                    </tr>
                  ) : (
                    requests.map((r) => (
                      <tr key={r.id} className="hover:bg-slate-50 transition-colors">
                        <td className="px-4 py-3">
                          <span className="font-semibold text-slate-900 block">{r.shopName || r.tenantId}</span>
                          <span className="text-[11px] text-slate-500 font-mono">{r.tenantId}</span>
                        </td>
                        <td className="px-4 py-3 font-mono font-medium">{r.transactionReference}</td>
                        <td className="px-4 py-3 font-bold text-slate-900">₹{r.amount.toFixed(2)}</td>
                        <td className="px-4 py-3">{r.paymentApp}</td>
                        <td className="px-4 py-3">{r.paymentDate}</td>
                        <td className="px-4 py-3">{getStatusBadge(r.paymentRequestStatus)}</td>
                        <td className="px-4 py-3">
                          {r.hasScreenshot ? (
                            <Button
                              size="sm"
                              variant="ghost"
                              className="h-7 text-xs gap-1 text-indigo-600"
                              onClick={() => viewScreenshot(r.id)}
                            >
                              <Eye className="w-3.5 h-3.5" /> View
                            </Button>
                          ) : (
                            <span className="text-slate-400">None</span>
                          )}
                        </td>
                        <td className="px-4 py-3 text-right space-x-1.5">
                          {r.paymentRequestStatus === 'PENDING' && (
                            <>
                              <Button
                                size="sm"
                                className="h-7 text-xs bg-emerald-600 hover:bg-emerald-700 text-white"
                                onClick={() => openVerifyDialog(r)}
                              >
                                Verify Credit
                              </Button>
                              <Button
                                size="sm"
                                variant="outline"
                                className="h-7 text-xs border-rose-300 text-rose-600 hover:bg-rose-50"
                                onClick={() => {
                                  setRejectingRequest(r)
                                  setRejectReason('')
                                }}
                              >
                                Reject
                              </Button>
                            </>
                          )}
                          {r.paymentRequestStatus === 'APPROVED' && (
                            <Button
                              size="sm"
                              className="h-7 text-xs bg-indigo-600 hover:bg-indigo-700 text-white font-medium"
                              onClick={() => handleOpenKeyConfirm(r.id)}
                            >
                              <Key className="w-3.5 h-3.5 mr-1" /> Generate Key
                            </Button>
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

      {/* TAB 2: Generated License Keys */}
      {activeTab === 'keys' && (
        <div className="space-y-4">
          <Card className="shadow-sm border-slate-200">
            <CardHeader className="bg-slate-50 border-b pb-3">
              <CardTitle className="text-sm text-slate-800 flex items-center gap-2">
                <Key className="w-4 h-4 text-indigo-600" />
                Issue Shop-Bound License Key
              </CardTitle>
              <CardDescription className="text-xs">
                Quickly generate a license key for any registered shop without waiting for a payment upload.
              </CardDescription>
            </CardHeader>
            <CardContent className="pt-4">
              <form onSubmit={handleDirectIssueKey} className="grid grid-cols-1 md:grid-cols-12 gap-3 items-end text-xs">
                <div className="md:col-span-4 space-y-1">
                  <label className="font-semibold text-slate-700 block">Select Shop *</label>
                  <select
                    required
                    value={directTenantId}
                    onChange={(e) => setDirectTenantId(e.target.value)}
                    className="w-full h-9 px-2.5 rounded-lg border border-slate-300 bg-white"
                  >
                    <option value="">-- Choose Shop --</option>
                    {tenants.map((t) => (
                      <option key={t.id} value={t.id}>
                        {t.name} ({t.id})
                      </option>
                    ))}
                  </select>
                </div>
                <div className="md:col-span-2 space-y-1">
                  <label className="font-semibold text-slate-700 block">Validity</label>
                  <select
                    value={directMonths}
                    onChange={(e) => setDirectMonths(Number(e.target.value))}
                    className="w-full h-9 px-2.5 rounded-lg border border-slate-300 bg-white"
                  >
                    <option value={1}>1 Month</option>
                    <option value={3}>3 Months</option>
                    <option value={6}>6 Months</option>
                    <option value={12}>12 Months (1 Year)</option>
                    <option value={24}>24 Months (2 Years)</option>
                  </select>
                </div>
                <div className="md:col-span-4 space-y-1">
                  <label className="font-semibold text-slate-700 block">Purchase / Payment Note (Optional)</label>
                  <input
                    type="text"
                    value={directNote}
                    onChange={(e) => setDirectNote(e.target.value)}
                    placeholder="e.g. UPI Ref / Cash / Renewal"
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 bg-white"
                  />
                </div>
                <div className="md:col-span-2">
                  <Button type="submit" disabled={directIssuing || !directTenantId} className="w-full h-9 gap-1.5">
                    <Key className="w-3.5 h-3.5" />
                    {directIssuing ? 'Issuing...' : 'Issue Key'}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>

          <Card className="shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4 flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base text-slate-800">Generated License Keys</CardTitle>
              <CardDescription>All cryptographically hashed license keys and activation records</CardDescription>
            </div>
            <div className="flex items-center gap-2">
              <Button size="sm" variant="outline" onClick={exportKeysToCsv} className="h-8 text-xs gap-1">
                <Download className="w-3.5 h-3.5" /> Export CSV
              </Button>
              <select
                value={keyStatusFilter}
                onChange={(e) => setKeyStatusFilter(e.target.value)}
                className="text-xs border rounded-lg px-2.5 py-1.5 bg-white"
              >
                <option value="ALL">All Statuses</option>
                <option value="GENERATED">Generated (Pending Activation)</option>
                <option value="ACTIVATED">Activated</option>
                <option value="EXPIRED">Expired</option>
                <option value="INVALIDATED">Invalidated</option>
              </select>
            </div>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-700">
                <thead className="bg-slate-100 text-slate-600 font-semibold border-b">
                  <tr>
                    <th className="px-4 py-3">Tenant / Shop</th>
                    <th className="px-4 py-3">Masked License Key</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Generated At</th>
                    <th className="px-4 py-3">Activation Deadline</th>
                    <th className="px-4 py-3">Activated At</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {licenseKeys.length === 0 ? (
                    <tr>
                      <td colSpan={7} className="px-4 py-6 text-center text-slate-500">
                        No license keys match criteria.
                      </td>
                    </tr>
                  ) : (
                    licenseKeys.map((k) => (
                      <tr key={k.id} className="hover:bg-slate-50 transition-colors">
                        <td className="px-4 py-3">
                          <span className="font-semibold text-slate-900 block">{k.shopName}</span>
                          <span className="text-[11px] text-slate-500 font-mono">{k.tenantId}</span>
                        </td>
                        <td className="px-4 py-3 font-mono font-bold text-indigo-900">{k.maskedKey}</td>
                        <td className="px-4 py-3">{getStatusBadge(k.status)}</td>
                        <td className="px-4 py-3">{new Date(k.generatedAt).toLocaleDateString()}</td>
                        <td className="px-4 py-3">
                          {k.expiresAt ? (
                            <span className={new Date(k.expiresAt) < new Date() ? 'text-rose-600 font-semibold' : ''}>
                              {new Date(k.expiresAt).toLocaleDateString()}
                            </span>
                          ) : (
                            'N/A'
                          )}
                        </td>
                        <td className="px-4 py-3">{k.activatedAt ? new Date(k.activatedAt).toLocaleDateString() : 'Pending'}</td>
                        <td className="px-4 py-3 text-right">
                          <div className="flex items-center justify-end gap-1.5 flex-wrap">
                            {k.status !== 'ACTIVATED' && (
                              <Button
                                size="sm"
                                variant="outline"
                                className="h-7 text-xs border-amber-300 text-amber-700 hover:bg-amber-50"
                                onClick={() => {
                                  setRegeneratingKeyId(k.id)
                                  setRegenerateReason('')
                                }}
                              >
                                Regenerate
                              </Button>
                            )}
                            <Button
                              size="sm"
                              variant="outline"
                              className="h-7 text-xs border-orange-300 text-orange-700 hover:bg-orange-50"
                              onClick={async () => {
                                const reason = window.prompt(`Reason to suspend license for ${k.tenantId}:`, 'Payment overdue')
                                if (!reason) return
                                try {
                                  await suspendTenantLicense(k.tenantId, reason)
                                  setMsg({ text: `License suspended for ${k.tenantId}`, type: 'success' })
                                  await loadLicenseKeys()
                                } catch (err: any) {
                                  setMsg({ text: err.response?.data?.message || 'Suspend failed', type: 'error' })
                                }
                              }}
                            >
                              Suspend
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              className="h-7 text-xs border-emerald-300 text-emerald-700 hover:bg-emerald-50"
                              onClick={async () => {
                                try {
                                  await resumeTenantLicense(k.tenantId, 'Resumed by Super Admin')
                                  setMsg({ text: `License resumed for ${k.tenantId}`, type: 'success' })
                                  await loadLicenseKeys()
                                } catch (err: any) {
                                  setMsg({ text: err.response?.data?.message || 'Resume failed', type: 'error' })
                                }
                              }}
                            >
                              Resume
                            </Button>
                            <Button
                              size="sm"
                              variant="outline"
                              className="h-7 text-xs border-rose-300 text-rose-700 hover:bg-rose-50"
                              onClick={async () => {
                                const reason = window.prompt(`Reason to permanently revoke license for ${k.tenantId}:`, 'Policy violation')
                                if (!reason) return
                                try {
                                  await revokeTenantLicense(k.tenantId, reason)
                                  setMsg({ text: `License revoked for ${k.tenantId}`, type: 'success' })
                                  await loadLicenseKeys()
                                } catch (err: any) {
                                  setMsg({ text: err.response?.data?.message || 'Revoke failed', type: 'error' })
                                }
                              }}
                            >
                              Revoke
                            </Button>
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
        </div>
      )}

      {/* TAB 3: Activation Lock Monitoring */}
      {activeTab === 'locks' && (
        <Card className="shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4">
            <CardTitle className="text-base text-slate-800 flex items-center gap-2">
              <Lock className="w-5 h-5 text-rose-600" />
              Active Activation Rate-Limit Locks
            </CardTitle>
            <CardDescription>
              Stores or IP addresses locked out for 30 minutes following 5 failed activation attempts. Super Admins can manually unlock with a mandatory reason.
            </CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-700">
                <thead className="bg-slate-100 text-slate-600 font-semibold border-b">
                  <tr>
                    <th className="px-4 py-3">Tenant / Shop</th>
                    <th className="px-4 py-3">Locked IP</th>
                    <th className="px-4 py-3">Failed Attempts</th>
                    <th className="px-4 py-3">Locked At</th>
                    <th className="px-4 py-3">Locked Until</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {locks.length === 0 ? (
                    <tr>
                      <td colSpan={6} className="px-4 py-6 text-center text-slate-500">
                        No active activation locks.
                      </td>
                    </tr>
                  ) : (
                    locks.map((l) => (
                      <tr key={l.id} className="hover:bg-slate-50 transition-colors">
                        <td className="px-4 py-3">
                          <span className="font-semibold text-slate-900 block">{l.shopName}</span>
                          <span className="text-[11px] text-slate-500 font-mono">{l.tenantId}</span>
                        </td>
                        <td className="px-4 py-3 font-mono">{l.lockedIp}</td>
                        <td className="px-4 py-3 font-bold text-rose-600">{l.failedAttempts}</td>
                        <td className="px-4 py-3">{new Date(l.lockStartTime).toLocaleTimeString()}</td>
                        <td className="px-4 py-3 font-medium text-amber-700">{new Date(l.unlockTime).toLocaleTimeString()}</td>
                        <td className="px-4 py-3 text-right">
                          <Button
                            size="sm"
                            className="h-7 text-xs bg-slate-900 hover:bg-slate-800 text-white"
                            onClick={() => {
                              setUnlockingLockId(l.id)
                              setUnlockReason('')
                            }}
                          >
                            <Unlock className="w-3.5 h-3.5 mr-1" /> Manual Unlock
                          </Button>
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

      {/* TAB 4: Platform Settings */}
      {activeTab === 'settings' && (
        <Card className="shadow-sm border-slate-200">
          <CardHeader className="bg-slate-50 border-b pb-4">
            <CardTitle className="text-base text-slate-800 flex items-center gap-2">
              <Settings className="w-5 h-5 text-indigo-600" />
              Platform License Pricing & UPI Bank Details
            </CardTitle>
            <CardDescription>Configure official bank credentials and yearly subscription fee</CardDescription>
          </CardHeader>
          <CardContent className="pt-6">
            <form onSubmit={handleSaveConfig} className="space-y-4 max-w-2xl">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Official UPI ID</label>
                  <input
                    type="text"
                    required
                    value={config.upiId}
                    onChange={(e) => setConfig({ ...config, upiId: e.target.value })}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                  />
                </div>
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Account Holder Name</label>
                  <input
                    type="text"
                    required
                    value={config.accountHolderName}
                    onChange={(e) => setConfig({ ...config, accountHolderName: e.target.value })}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                  />
                </div>
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Bank Account Number</label>
                  <input
                    type="text"
                    value={config.bankAccountNumber || ''}
                    onChange={(e) => setConfig({ ...config, bankAccountNumber: e.target.value })}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white font-mono"
                  />
                </div>
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">IFSC Code</label>
                  <input
                    type="text"
                    value={config.ifscCode || ''}
                    onChange={(e) => setConfig({ ...config, ifscCode: e.target.value })}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white font-mono uppercase"
                  />
                </div>
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Bank Name</label>
                  <input
                    type="text"
                    value={config.bankName || ''}
                    onChange={(e) => setConfig({ ...config, bankName: e.target.value })}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                  />
                </div>
                <div className="space-y-1.5">
                  <label className="text-xs font-semibold text-slate-700">Active Yearly Plan Price (₹)</label>
                  <input
                    type="number"
                    required
                    min={1}
                    value={config.yearlyPlanPrice || 4999}
                    onChange={(e) => setConfig({ ...config, yearlyPlanPrice: parseFloat(e.target.value) || 0 })}
                    className="w-full px-3 py-2 text-sm border rounded-lg bg-white font-bold text-indigo-700"
                  />
                </div>
              </div>

              <div className="space-y-1.5">
                <label className="text-xs font-semibold text-slate-700">Payment Instructions for Shop Owners</label>
                <textarea
                  rows={3}
                  value={config.paymentInstructions || ''}
                  onChange={(e) => setConfig({ ...config, paymentInstructions: e.target.value })}
                  className="w-full px-3 py-2 text-sm border rounded-lg bg-white"
                />
              </div>

              <Button type="submit" disabled={configSaving} className="bg-slate-900 hover:bg-slate-800 text-white font-medium">
                {configSaving ? 'Saving Configuration...' : 'Save Configuration'}
              </Button>
            </form>
          </CardContent>
        </Card>
      )}

      {/* DIALOG 1: Key Generation Confirmation Dialog (Section 2) */}
      {confirmingKeyReq && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4">
            <h3 className="font-bold text-base text-slate-900 flex items-center gap-2">
              <Key className="w-5 h-5 text-indigo-600" />
              Confirm License Key Generation
            </h3>
            <div className="p-3 bg-slate-50 border rounded-lg space-y-2 text-xs">
              <div className="flex justify-between">
                <span className="text-slate-500">Shop Name:</span>
                <span className="font-semibold text-slate-800">{confirmingKeyReq.shopName}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Tenant ID:</span>
                <span className="font-mono text-slate-800">{confirmingKeyReq.tenantId}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Verified Payment Amount:</span>
                <span className="font-bold text-emerald-600">₹{confirmingKeyReq.verifiedPaymentAmount.toFixed(2)}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">License Plan:</span>
                <span className="font-medium text-slate-800">{confirmingKeyReq.planName}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Subscription Validity:</span>
                <span className="font-medium text-slate-800">{confirmingKeyReq.validityMonths} Calendar Months</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Activation Deadline:</span>
                <span className="font-medium text-amber-700">{confirmingKeyReq.activationDeadlineDays} Calendar Days</span>
              </div>
            </div>

            <p className="text-xs text-slate-500">
              One Super Admin approval is required. The plaintext key will only be shown ONCE upon generation.
            </p>

            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setConfirmingKeyReq(null)}>
                Cancel
              </Button>
              <Button
                size="sm"
                className="bg-indigo-600 hover:bg-indigo-700 text-white font-medium"
                disabled={keyGenerating}
                onClick={handleGenerateKeySubmit}
              >
                {keyGenerating ? 'Generating...' : 'Confirm & Generate Key'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* DIALOG 2: One-Time Plaintext Key Display (Section 2) */}
      {newlyGeneratedKey && (
        <div className="fixed inset-0 bg-black/70 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-2xl max-w-lg w-full p-6 space-y-4 border-2 border-indigo-500">
            <div className="flex items-center gap-2 text-indigo-700">
              <CheckCircle2 className="w-6 h-6" />
              <h3 className="font-bold text-lg">Cryptographic License Key Generated</h3>
            </div>
            <p className="text-xs text-slate-600">
              IMPORTANT: This plaintext key is displayed <strong>ONLY ONCE</strong>. It is cryptographically hashed with SHA-256 and will never be stored or shown again.
            </p>

            <div className="p-4 bg-slate-900 text-amber-400 rounded-xl font-mono text-center text-sm font-bold tracking-wider break-all select-all flex items-center justify-between">
              <span>{newlyGeneratedKey.rawKey}</span>
              <Button
                size="sm"
                variant="ghost"
                className="text-white hover:bg-slate-800 h-8 ml-2"
                onClick={() => {
                  if (newlyGeneratedKey.rawKey) {
                    navigator.clipboard.writeText(newlyGeneratedKey.rawKey)
                    setCopiedKey(true)
                    setTimeout(() => setCopiedKey(false), 2000)
                  }
                }}
              >
                {copiedKey ? <Check className="w-4 h-4 text-emerald-400" /> : <Copy className="w-4 h-4" />}
                {copiedKey ? 'Copied' : 'Copy'}
              </Button>
            </div>

            <div className="text-xs text-slate-500 space-y-1">
              <div>Store: <span className="font-semibold text-slate-800">{newlyGeneratedKey.shopName}</span></div>
              <div>Masked Format: <span className="font-mono">{newlyGeneratedKey.keyMask}</span></div>
              <div>Activation Deadline: <span className="text-amber-700 font-medium">{new Date(newlyGeneratedKey.expiresAt).toLocaleDateString()}</span></div>
            </div>

            <div className="flex justify-end pt-2">
              <Button size="sm" className="bg-slate-900 hover:bg-slate-800 text-white" onClick={() => setNewlyGeneratedKey(null)}>
                I have copied the key securely
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* DIALOG 3: Verification Modal */}
      {verifyingRequest && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4">
            <h3 className="font-bold text-base text-slate-900">Verify Bank/UPI Credit</h3>
            <p className="text-xs text-slate-500">
              Ensure you have checked the actual platform bank/UPI statement before approving.
            </p>
            <div className="space-y-3 text-xs">
              <div className="space-y-1">
                <label className="font-semibold text-slate-700">Actual Credited Amount (₹)</label>
                <input
                  type="number"
                  value={actualAmount}
                  onChange={(e) => setActualAmount(parseFloat(e.target.value) || 0)}
                  className="w-full px-3 py-2 border rounded-lg font-bold text-emerald-700 bg-white"
                />
              </div>
              <div className="space-y-1">
                <label className="font-semibold text-slate-700">Actual Transaction Reference / UTR</label>
                <input
                  type="text"
                  value={actualTransactionReference}
                  onChange={(e) => setActualTransactionReference(e.target.value)}
                  className="w-full font-mono px-3 py-2 border rounded-lg bg-white"
                />
              </div>
              <div className="space-y-1">
                <label className="font-semibold text-slate-700">Actual Payment Date</label>
                <input
                  type="date"
                  value={actualPaymentDate}
                  onChange={(e) => setActualPaymentDate(e.target.value)}
                  className="w-full px-3 py-2 border rounded-lg bg-white"
                />
              </div>
              <div className="space-y-1">
                <label className="font-semibold text-slate-700">Internal Audit Notes (Optional)</label>
                <input
                  type="text"
                  value={verifyNotes}
                  onChange={(e) => setVerifyNotes(e.target.value)}
                  placeholder="e.g. Verified in SBI Current A/c"
                  className="w-full px-3 py-2 border rounded-lg bg-white"
                />
              </div>
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setVerifyingRequest(null)}>
                Cancel
              </Button>
              <Button size="sm" className="bg-emerald-600 hover:bg-emerald-700 text-white" disabled={actionLoading} onClick={handleVerifySubmit}>
                {actionLoading ? 'Verifying...' : 'Approve Payment'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* DIALOG 4: Rejection Modal */}
      {rejectingRequest && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4">
            <h3 className="font-bold text-base text-rose-700">Reject Payment Request</h3>
            <div className="space-y-2">
              <label className="text-xs font-semibold text-slate-700">Mandatory Rejection Reason</label>
              <textarea
                rows={3}
                required
                value={rejectReason}
                onChange={(e) => setRejectReason(e.target.value)}
                placeholder="e.g. UTR not found on statement or amount discrepancy"
                className="w-full px-3 py-2 text-xs border rounded-lg bg-white"
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setRejectingRequest(null)}>
                Cancel
              </Button>
              <Button
                size="sm"
                className="bg-rose-600 hover:bg-rose-700 text-white"
                disabled={actionLoading || !rejectReason.trim()}
                onClick={handleRejectSubmit}
              >
                {actionLoading ? 'Rejecting...' : 'Confirm Rejection'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* DIALOG 5: Regenerate Key Modal */}
      {regeneratingKeyId && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4">
            <h3 className="font-bold text-base text-slate-900">Regenerate License Key</h3>
            <p className="text-xs text-slate-500">
              The old pending key will be permanently invalidated. A mandatory reason is recorded for audit.
            </p>
            <div className="space-y-2">
              <label className="text-xs font-semibold text-slate-700">Mandatory Reason</label>
              <textarea
                rows={3}
                required
                value={regenerateReason}
                onChange={(e) => setRegenerateReason(e.target.value)}
                placeholder="e.g. Shop owner lost key or key expired prior to activation"
                className="w-full px-3 py-2 text-xs border rounded-lg bg-white"
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setRegeneratingKeyId(null)}>
                Cancel
              </Button>
              <Button
                size="sm"
                className="bg-amber-600 hover:bg-amber-700 text-white"
                disabled={actionLoading || !regenerateReason.trim()}
                onClick={handleRegenerateKeySubmit}
              >
                {actionLoading ? 'Regenerating...' : 'Confirm & Regenerate'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* DIALOG 6: Unlock Modal */}
      {unlockingLockId && (
        <div className="fixed inset-0 bg-black/60 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl max-w-md w-full p-5 space-y-4">
            <h3 className="font-bold text-base text-slate-900">Manual Activation Unlock</h3>
            <div className="space-y-2">
              <label className="text-xs font-semibold text-slate-700">Mandatory Reason</label>
              <textarea
                rows={3}
                required
                value={unlockReason}
                onChange={(e) => setUnlockReason(e.target.value)}
                placeholder="e.g. Verified legitimate shop owner typo via phone call"
                className="w-full px-3 py-2 text-xs border rounded-lg bg-white"
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" size="sm" onClick={() => setUnlockingLockId(null)}>
                Cancel
              </Button>
              <Button
                size="sm"
                className="bg-slate-900 hover:bg-slate-800 text-white"
                disabled={actionLoading || !unlockReason.trim()}
                onClick={handleUnlockSubmit}
              >
                {actionLoading ? 'Unlocking...' : 'Confirm Unlock'}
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
