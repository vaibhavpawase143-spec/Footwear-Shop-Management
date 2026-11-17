import { useState, useEffect } from 'react'
import { 
  Database, 
  CreditCard, 
  CheckCircle2, 
  AlertCircle, 
  HardDrive 
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { 
  getAdminBackupPlans, 
  getAdminPendingBackupPayments, 
  verifyAdminBackupPayment 
} from '@/api/backup'
import type { BackupPricingPlanDto, BackupPaymentRequestDto } from '@/types/enterprise'

export function SuperAdminBackupManagement() {
  const [plans, setPlans] = useState<BackupPricingPlanDto[]>([])
  const [pendingPayments, setPendingPayments] = useState<BackupPaymentRequestDto[]>([])
  const [loading, setLoading] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)

  // Verification Modal State
  const [selectedReq, setSelectedReq] = useState<BackupPaymentRequestDto | null>(null)
  const [verifiedUtr, setVerifiedUtr] = useState('')
  const [rejectionReason, setRejectionReason] = useState('')
  const [verifying, setVerifying] = useState(false)

  useEffect(() => {
    loadAll()
  }, [])

  const loadAll = async () => {
    setLoading(true)
    try {
      const [pl, pay] = await Promise.all([
        getAdminBackupPlans(),
        getAdminPendingBackupPayments()
      ])
      setPlans(pl)
      setPendingPayments(pay)
    } catch {}
    finally {
      setLoading(false)
    }
  }

  const handleVerify = async (status: 'APPROVED' | 'REJECTED') => {
    if (!selectedReq) return
    setVerifying(true)
    setMsg(null)
    try {
      await verifyAdminBackupPayment({
        paymentRequestId: selectedReq.id,
        status: status,
        verifiedTransactionReference: status === 'APPROVED' ? (verifiedUtr || selectedReq.transactionReference) : undefined,
        rejectionReason: status === 'REJECTED' ? rejectionReason : undefined
      })
      setMsg({ 
        text: `Payment request #${selectedReq.id} was successfully ${status.toLowerCase()}!`, 
        type: 'success' 
      })
      setSelectedReq(null)
      setVerifiedUtr('')
      setRejectionReason('')
      loadAll()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Verification failed', type: 'error' })
    } finally {
      setVerifying(false)
    }
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-white p-5 rounded-xl border shadow-sm">
        <h2 className="text-2xl font-bold flex items-center gap-2 text-slate-900">
          <Database className="w-6 h-6 text-indigo-600" />
          Super Admin: Backup Pricing Plans & Manual Payment Verification
        </h2>
        <p className="text-sm text-slate-500 mt-1">
          Manage platform backup subscription plans, pricing, storage limits, and manually verify/reject shop owner UPI payment requests.
        </p>
      </div>

      {msg && (
        <div className={`p-4 rounded-lg flex items-center gap-3 text-sm font-medium ${
          msg.type === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-red-50 text-red-800 border border-red-200'
        }`}>
          {msg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-red-600" />}
          <span>{msg.text}</span>
        </div>
      )}

      {/* Section 1: Pending Backup Payments */}
      <Card>
        <CardHeader>
          <div className="flex justify-between items-center">
            <div>
              <CardTitle className="text-lg flex items-center gap-2">
                <CreditCard className="w-5 h-5 text-indigo-600" />
                Pending Backup UPI / Bank Transfer Requests ({pendingPayments.length})
              </CardTitle>
              <CardDescription>
                Review submitted UTRs against bank statements. Approving automatically updates tenant entitlement to ACTIVE.
              </CardDescription>
            </div>
            <Button size="sm" variant="outline" onClick={loadAll} disabled={loading}>
              Refresh
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          {pendingPayments.length === 0 ? (
            <div className="text-center py-8 text-slate-400">
              No pending backup payment requests awaiting verification.
            </div>
          ) : (
            <div className="border rounded-lg overflow-x-auto">
              <table className="w-full text-sm text-left">
                <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                  <tr>
                    <th className="px-4 py-3">Req ID</th>
                    <th className="px-4 py-3">Plan</th>
                    <th className="px-4 py-3">Amount (₹)</th>
                    <th className="px-4 py-3">Method</th>
                    <th className="px-4 py-3">Submitted UTR</th>
                    <th className="px-4 py-3">Date</th>
                    <th className="px-4 py-3 text-center">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {pendingPayments.map(p => (
                    <tr key={p.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono font-bold">#{p.id}</td>
                      <td className="px-4 py-3 font-semibold text-slate-800">{p.plan?.planName || '-'}</td>
                      <td className="px-4 py-3 font-bold text-indigo-700">₹{p.amount.toLocaleString('en-IN')}</td>
                      <td className="px-4 py-3 text-xs">{p.paymentMethod}</td>
                      <td className="px-4 py-3 font-mono text-xs">{p.transactionReference}</td>
                      <td className="px-4 py-3 text-xs text-slate-500">{p.paymentDate}</td>
                      <td className="px-4 py-3 text-center">
                        <Button 
                          size="sm" 
                          onClick={() => {
                            setSelectedReq(p)
                            setVerifiedUtr(p.transactionReference)
                          }}
                          className="bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-bold"
                        >
                          Verify Payment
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

      {/* Section 2: Platform Backup Pricing Plans */}
      <Card>
        <CardHeader>
          <CardTitle className="text-lg flex items-center gap-2">
            <HardDrive className="w-5 h-5 text-indigo-600" />
            Configured Backup Pricing Plans ({plans.length})
          </CardTitle>
          <CardDescription>
            System plans offered to shop owners for automatic daily backups, storage quotas, and selective restore allowances.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="border rounded-lg overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                <tr>
                  <th className="px-4 py-3">Code</th>
                  <th className="px-4 py-3">Name</th>
                  <th className="px-4 py-3">Cycle</th>
                  <th className="px-4 py-3">Price (₹)</th>
                  <th className="px-4 py-3">Storage Quota</th>
                  <th className="px-4 py-3">Free Restores</th>
                  <th className="px-4 py-3 text-center">Active</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {plans.map(pl => (
                  <tr key={pl.id}>
                    <td className="px-4 py-3 font-mono text-xs font-bold">{pl.planCode}</td>
                    <td className="px-4 py-3 font-semibold">{pl.planName}</td>
                    <td className="px-4 py-3 text-xs">{pl.billingCycle}</td>
                    <td className="px-4 py-3 font-bold text-slate-900">₹{pl.priceInr.toLocaleString('en-IN')}</td>
                    <td className="px-4 py-3 text-xs font-mono">{(pl.storageLimitBytes / (1024 * 1024 * 1024)).toFixed(0)} GB</td>
                    <td className="px-4 py-3 text-xs">{pl.freeRestoresCount}</td>
                    <td className="px-4 py-3 text-center">
                      <Badge className={pl.isActive ? 'bg-emerald-600' : 'bg-slate-400'}>
                        {pl.isActive ? 'ACTIVE' : 'INACTIVE'}
                      </Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      {/* Verification Modal */}
      {selectedReq && (
        <div className="fixed inset-0 bg-black/50 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <Card className="max-w-md w-full bg-white shadow-2xl">
            <CardHeader>
              <CardTitle className="text-lg">Verify Payment Request #{selectedReq.id}</CardTitle>
              <CardDescription>
                Plan: <b>{selectedReq.plan?.planName}</b> | Amount: <b>₹{selectedReq.amount}</b>
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="bg-slate-50 p-3 rounded-lg border text-xs">
                <div>Submitted UTR: <b className="font-mono">{selectedReq.transactionReference}</b></div>
                <div>Method: {selectedReq.paymentMethod} | Date: {selectedReq.paymentDate}</div>
              </div>

              <div>
                <label className="text-xs font-bold text-slate-700 uppercase block mb-1">
                  Confirmed Actual Bank UTR Ref (for Approval)
                </label>
                <input 
                  type="text"
                  value={verifiedUtr}
                  onChange={e => setVerifiedUtr(e.target.value)}
                  className="w-full p-2 border rounded-md text-sm font-mono"
                />
              </div>

              <div>
                <label className="text-xs font-bold text-slate-700 uppercase block mb-1">
                  Rejection Reason (if rejecting)
                </label>
                <input 
                  type="text"
                  placeholder="e.g. Credit not found in platform bank account"
                  value={rejectionReason}
                  onChange={e => setRejectionReason(e.target.value)}
                  className="w-full p-2 border rounded-md text-sm"
                />
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <Button variant="outline" onClick={() => setSelectedReq(null)} disabled={verifying}>
                  Cancel
                </Button>
                <Button 
                  variant="destructive"
                  onClick={() => handleVerify('REJECTED')}
                  disabled={verifying}
                  className="bg-red-600 hover:bg-red-700 text-white font-bold"
                >
                  Reject Payment
                </Button>
                <Button 
                  onClick={() => handleVerify('APPROVED')}
                  disabled={verifying}
                  className="bg-emerald-600 hover:bg-emerald-700 text-white font-bold"
                >
                  {verifying ? 'Approving...' : 'Approve & Activate'}
                </Button>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  )
}
