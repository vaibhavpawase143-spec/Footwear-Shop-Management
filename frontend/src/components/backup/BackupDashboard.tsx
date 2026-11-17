import { useState, useEffect } from 'react'
import { 
  Database, 
  Cloud, 
  Download, 
  RotateCcw, 
  Trash2, 
  CheckCircle2, 
  AlertCircle, 
  Lock, 
  HardDrive
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { 
  getBackupEntitlement, 
  getActiveBackupPlans, 
  submitBackupPayment, 
  getTenantBackupPayments, 
  createManualBackup, 
  getBackupList, 
  restoreBackup, 
  getRestoreLogs, 
  deleteBackupRecord, 
  getStaffBackupPermissions, 
  saveStaffBackupPermission 
} from '@/api/backup'
import type { 
  BackupEntitlementDto, 
  BackupPricingPlanDto, 
  BackupPaymentRequestDto, 
  BackupRecordDto, 
  BackupRestoreLogDto, 
  StaffBackupPermissionDto 
} from '@/types/enterprise'

export function BackupDashboard() {
  const [entitlement, setEntitlement] = useState<BackupEntitlementDto | null>(null)
  const [plans, setPlans] = useState<BackupPricingPlanDto[]>([])
  const [backups, setBackups] = useState<BackupRecordDto[]>([])
  const [restoreLogs, setRestoreLogs] = useState<BackupRestoreLogDto[]>([])
  const [paymentRequests, setPaymentRequests] = useState<BackupPaymentRequestDto[]>([])
  const [staffPerms, setStaffPerms] = useState<StaffBackupPermissionDto[]>([])
  const [loading, setLoading] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)

  // Payment Form
  const [selectedPlanId, setSelectedPlanId] = useState<number | null>(null)
  const [utr, setUtr] = useState('')
  const [paymentDate, setPaymentDate] = useState(() => new Date().toISOString().substring(0, 10))
  const [payMethod, setPayMethod] = useState('UPI')

  // Restore Modal State
  const [showRestoreModal, setShowRestoreModal] = useState(false)
  const [restoreTargetBackup, setRestoreTargetBackup] = useState<BackupRecordDto | null>(null)
  const [restoreMode, setRestoreMode] = useState<'REPLACE' | 'ADD'>('REPLACE')
  const [restoreCats, setRestoreCats] = useState<string[]>(['SETTINGS'])
  const [isTestRestore, setIsTestRestore] = useState(false)

  const [activeTab, setActiveTab] = useState<'backups' | 'plans' | 'restore_logs' | 'staff'>('backups')

  useEffect(() => {
    loadAll()
  }, [])

  const loadAll = async () => {
    setLoading(true)
    try {
      const [ent, pl, bkp, rLogs, pays] = await Promise.all([
        getBackupEntitlement(),
        getActiveBackupPlans(),
        getBackupList(),
        getRestoreLogs(),
        getTenantBackupPayments()
      ])
      setEntitlement(ent)
      setPlans(pl)
      setBackups(bkp)
      setRestoreLogs(rLogs)
      setPaymentRequests(pays)
    } catch {}
    finally {
      setLoading(false)
    }
  }

  const handleCreateBackup = async () => {
    setLoading(true)
    setMsg(null)
    try {
      const bkp = await createManualBackup({
        backupType: 'FULL',
        dataCategories: ['CATALOG', 'INVENTORY', 'SALES', 'RETURNS', 'SETTINGS']
      })
      setMsg({ text: `Backup ${bkp.backupNumber} completed and encrypted via AES-256 GCM!`, type: 'success' })
      loadAll()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Backup failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handlePaymentSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!selectedPlanId || !utr.trim()) {
      setMsg({ text: 'Please select a plan and enter the transaction reference / UTR', type: 'error' })
      return
    }
    const chosen = plans.find(p => p.id === selectedPlanId)
    if (!chosen) return

    setLoading(true)
    setMsg(null)
    try {
      await submitBackupPayment({
        planId: selectedPlanId,
        amount: chosen.priceInr,
        paymentMethod: payMethod,
        transactionReference: utr.trim(),
        paymentDate: paymentDate
      })
      setMsg({ text: 'Payment request submitted! Super Admin will verify credit and activate backup entitlement.', type: 'success' })
      setUtr('')
      setSelectedPlanId(null)
      loadAll()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Payment submission failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleExecuteRestore = async () => {
    if (!restoreTargetBackup) return
    setLoading(true)
    setMsg(null)
    try {
      const log = await restoreBackup({
        backupId: restoreTargetBackup.id,
        restoreMode: restoreMode,
        selectedCategories: restoreCats,
        isTestRestore: isTestRestore
      })
      setMsg({ text: `Restore ${isTestRestore ? 'test verification' : 'operation'} completed successfully! Status: ${log.status}`, type: 'success' })
      setShowRestoreModal(false)
      loadAll()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Restore failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleDeleteBackup = async (id: number) => {
    if (!confirm('Are you sure you want to delete this backup file?')) return
    try {
      await deleteBackupRecord(id)
      loadAll()
    } catch (e: any) {
      alert(e.response?.data?.message || 'Delete failed')
    }
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4 bg-white p-5 rounded-xl border shadow-sm">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-2xl font-bold flex items-center gap-2 text-slate-900">
              <Database className="w-6 h-6 text-indigo-600" />
              Paid Database Backup & Google Drive Cloud Storage
            </h2>
            <Badge className="bg-indigo-600">PAID MODULE</Badge>
          </div>
          <p className="text-sm text-slate-500 mt-1">
            End-to-end encrypted AES-256 GCM cloud backups, SHA-256 integrity, selective restore with rollback, and Google Drive isolation.
          </p>
        </div>
        <div>
          {entitlement?.canBackup && (
            <Button onClick={handleCreateBackup} disabled={loading} className="bg-indigo-600 hover:bg-indigo-700 text-white font-bold flex items-center gap-2">
              <HardDrive className="w-4 h-4" />
              {loading ? 'Creating Encrypted Backup...' : 'Take Manual Backup Now'}
            </Button>
          )}
        </div>
      </div>

      {msg && (
        <div className={`p-4 rounded-lg flex items-center gap-3 text-sm font-medium ${
          msg.type === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-red-50 text-red-800 border border-red-200'
        }`}>
          {msg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-red-600" />}
          <span>{msg.text}</span>
        </div>
      )}

      {/* Entitlement Banner */}
      <Card className={entitlement?.canBackup ? 'border-emerald-200 bg-emerald-50/20' : 'border-amber-200 bg-amber-50/20'}>
        <CardContent className="p-5 flex flex-col md:flex-row justify-between items-start md:items-center gap-4">
          <div className="flex items-center gap-4">
            <div className={`p-3 rounded-full ${entitlement?.canBackup ? 'bg-emerald-100 text-emerald-700' : 'bg-amber-100 text-amber-700'}`}>
              <Cloud className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="text-sm font-bold uppercase text-slate-500">Backup Entitlement Status:</span>
                <Badge className={
                  entitlement?.status === 'ACTIVE' ? 'bg-emerald-600' :
                  entitlement?.status === 'PAYMENT_PENDING' ? 'bg-amber-600' : 'bg-slate-600'
                }>
                  {entitlement?.status || 'NOT_PURCHASED'}
                </Badge>
                {entitlement?.planName && <Badge variant="outline">{entitlement.planName}</Badge>}
              </div>
              <div className="text-xs text-slate-500 mt-1">
                Storage: {((entitlement?.storageUsedBytes || 0) / (1024 * 1024)).toFixed(2)} MB / {((entitlement?.storageLimitBytes || 0) / (1024 * 1024 * 1024)).toFixed(1)} GB
                • Free Restores Remaining: {entitlement?.freeRestoresRemaining ?? 0}
                {entitlement?.expiresAt && ` • Expiry: ${entitlement.expiresAt.substring(0, 10)}`}
              </div>
            </div>
          </div>
          {!entitlement?.canBackup && (
            <Button onClick={() => setActiveTab('plans')} className="bg-indigo-600 hover:bg-indigo-700 text-white text-xs">
              View Plans & Activate Backup
            </Button>
          )}
        </CardContent>
      </Card>

      {/* Tabs */}
      <div className="flex bg-slate-100 p-1 rounded-lg w-fit">
        <button
          onClick={() => setActiveTab('backups')}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'backups' ? 'bg-white shadow-sm text-indigo-700' : 'text-slate-600'
          }`}
        >
          Backup Records ({backups.length})
        </button>
        <button
          onClick={() => setActiveTab('plans')}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'plans' ? 'bg-white shadow-sm text-indigo-700' : 'text-slate-600'
          }`}
        >
          Pricing Plans & Payments
        </button>
        <button
          onClick={() => setActiveTab('restore_logs')}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'restore_logs' ? 'bg-white shadow-sm text-indigo-700' : 'text-slate-600'
          }`}
        >
          Selective Restore Logs ({restoreLogs.length})
        </button>
        <button
          onClick={async () => {
            setActiveTab('staff')
            const p = await getStaffBackupPermissions()
            setStaffPerms(p)
          }}
          className={`px-4 py-2 text-xs font-semibold rounded-md transition-all ${
            activeTab === 'staff' ? 'bg-white shadow-sm text-indigo-700' : 'text-slate-600'
          }`}
        >
          Staff Backup Permissions
        </button>
      </div>

      {/* Tab 1: Backup Records */}
      {activeTab === 'backups' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg">Database Backups Ledger</CardTitle>
            <CardDescription>
              Encrypted files stored in per-tenant isolated storage. Secure download links are temporary (30-minute validity).
            </CardDescription>
          </CardHeader>
          <CardContent>
            {backups.length === 0 ? (
              <div className="text-center py-8 text-slate-400">
                No backup snapshots found. Create one using the manual backup button.
              </div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3">Backup #</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">Date</th>
                      <th className="px-4 py-3">Size</th>
                      <th className="px-4 py-3">Provider</th>
                      <th className="px-4 py-3">SHA-256 Checksum</th>
                      <th className="px-4 py-3 text-center">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {backups.map(b => (
                      <tr key={b.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 font-mono font-bold text-slate-900">{b.backupNumber}</td>
                        <td className="px-4 py-3">
                          <Badge variant="outline">{b.backupType}</Badge>
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-500">{b.createdAt ? b.createdAt.substring(0, 16).replace('T', ' ') : '-'}</td>
                        <td className="px-4 py-3 font-mono text-xs">{(b.fileSizeBytes / 1024).toFixed(1)} KB</td>
                        <td className="px-4 py-3 text-xs font-semibold text-slate-600">{b.storageProvider}</td>
                        <td className="px-4 py-3 text-xs font-mono text-slate-500 truncate max-w-xs">{b.checksumSha256.substring(0, 16)}...</td>
                        <td className="px-4 py-3 text-center">
                          <div className="flex items-center justify-center gap-2">
                            {b.downloadUrl && (
                              <a 
                                href={b.downloadUrl}
                                target="_blank"
                                rel="noreferrer"
                                className="p-1.5 rounded-md border text-slate-600 hover:bg-slate-100"
                                title="Download Encrypted Backup (Valid 30 mins)"
                              >
                                <Download className="w-4 h-4" />
                              </a>
                            )}
                            <Button 
                              size="sm" 
                              variant="outline"
                              onClick={() => {
                                setRestoreTargetBackup(b)
                                setShowRestoreModal(true)
                              }}
                              className="text-xs flex items-center gap-1 text-indigo-700 hover:bg-indigo-50"
                            >
                              <RotateCcw className="w-3.5 h-3.5" />
                              Selective Restore
                            </Button>
                            <Button 
                              size="sm" 
                              variant="ghost"
                              onClick={() => handleDeleteBackup(b.id)}
                              className="text-red-600 hover:bg-red-50 p-1.5"
                            >
                              <Trash2 className="w-4 h-4" />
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
      )}

      {/* Tab 2: Pricing Plans & Payment Submission */}
      {activeTab === 'plans' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
            {plans.map(p => (
              <Card key={p.id} className={`border-2 transition-all ${
                selectedPlanId === p.id ? 'border-indigo-600 bg-indigo-50/20 shadow-md' : 'border-slate-200 hover:border-slate-300'
              }`}>
                <CardHeader>
                  <Badge className="w-fit mb-1 bg-indigo-600">{p.billingCycle}</Badge>
                  <CardTitle className="text-xl font-bold">{p.planName}</CardTitle>
                  <CardDescription>
                    ₹{p.priceInr.toLocaleString('en-IN')} {p.billingCycle === 'MONTHLY' ? '/month' : (p.billingCycle === 'YEARLY' ? '/year' : 'one-time')}
                  </CardDescription>
                </CardHeader>
                <CardContent className="space-y-4">
                  <div className="space-y-2 text-xs text-slate-600">
                    <div>• Storage Limit: <b>{(p.storageLimitBytes / (1024 * 1024 * 1024)).toFixed(0)} GB</b></div>
                    <div>• Free Restores: <b>{p.freeRestoresCount}</b></div>
                    <div>• Extra Restore: ₹{p.extraRestorePriceInr} / restore</div>
                    <div>• Retention: {p.retentionDays} days</div>
                  </div>
                  <Button 
                    onClick={() => setSelectedPlanId(p.id)}
                    variant={selectedPlanId === p.id ? 'default' : 'outline'}
                    className={`w-full ${selectedPlanId === p.id ? 'bg-indigo-600 text-white' : ''}`}
                  >
                    {selectedPlanId === p.id ? 'Selected Plan' : 'Select Plan'}
                  </Button>
                </CardContent>
              </Card>
            ))}
          </div>

          {/* Payment Request Submission Form */}
          {selectedPlanId && (
            <Card className="border-indigo-300 bg-indigo-50/20">
              <CardHeader>
                <CardTitle className="text-lg text-indigo-950">
                  Submit Manual UPI / Bank Transfer Payment
                </CardTitle>
                <CardDescription>
                  Pay the platform UPI ID and submit your UTR / transaction reference for Super Admin manual verification.
                </CardDescription>
              </CardHeader>
              <CardContent>
                <form onSubmit={handlePaymentSubmit} className="space-y-4 max-w-lg">
                  <div>
                    <label className="text-xs font-bold text-slate-700 uppercase">Payment Method</label>
                    <select 
                      value={payMethod} 
                      onChange={e => setPayMethod(e.target.value)}
                      className="w-full mt-1 p-2 border rounded-md text-sm bg-white"
                    >
                      <option value="UPI">Google Pay / PhonePe / Paytm UPI</option>
                      <option value="BANK_TRANSFER">Direct Bank Transfer (NEFT/IMPS)</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-xs font-bold text-slate-700 uppercase">Transaction Reference / UTR Number *</label>
                    <input 
                      type="text" 
                      placeholder="e.g. 412345678901 or UPI-2026-REF"
                      value={utr}
                      onChange={e => setUtr(e.target.value)}
                      required
                      className="w-full mt-1 p-2 border rounded-md text-sm font-mono"
                    />
                  </div>
                  <div>
                    <label className="text-xs font-bold text-slate-700 uppercase">Payment Date</label>
                    <input 
                      type="date" 
                      value={paymentDate}
                      onChange={e => setPaymentDate(e.target.value)}
                      className="w-full mt-1 p-2 border rounded-md text-sm"
                    />
                  </div>
                  <Button type="submit" disabled={loading} className="w-full bg-indigo-600 hover:bg-indigo-700 text-white font-bold">
                    {loading ? 'Submitting Payment Request...' : 'Submit Payment for Verification'}
                  </Button>
                </form>
              </CardContent>
            </Card>
          )}

          {/* Past Payment Requests */}
          <Card>
            <CardHeader>
              <CardTitle className="text-base">Your Backup Payment History</CardTitle>
            </CardHeader>
            <CardContent>
              {paymentRequests.length === 0 ? (
                <div className="text-xs text-slate-400">No payment requests submitted yet.</div>
              ) : (
                <div className="border rounded-lg overflow-x-auto">
                  <table className="w-full text-xs text-left">
                    <thead className="bg-slate-100 text-slate-700 font-semibold uppercase">
                      <tr>
                        <th className="px-3 py-2">Date</th>
                        <th className="px-3 py-2">Plan</th>
                        <th className="px-3 py-2">Amount (₹)</th>
                        <th className="px-3 py-2">Method</th>
                        <th className="px-3 py-2">UTR Ref</th>
                        <th className="px-3 py-2">Status</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {paymentRequests.map(r => (
                        <tr key={r.id}>
                          <td className="px-3 py-2">{r.paymentDate}</td>
                          <td className="px-3 py-2 font-semibold">{r.plan?.planName || '-'}</td>
                          <td className="px-3 py-2 font-bold">₹{r.amount}</td>
                          <td className="px-3 py-2">{r.paymentMethod}</td>
                          <td className="px-3 py-2 font-mono">{r.transactionReference}</td>
                          <td className="px-3 py-2">
                            <Badge className={r.status === 'APPROVED' ? 'bg-emerald-600' : (r.status === 'PENDING' ? 'bg-amber-600' : 'bg-red-600')}>
                              {r.status}
                            </Badge>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      )}

      {/* Tab 3: Selective Restore Logs */}
      {activeTab === 'restore_logs' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg">Selective Restore Operations Log</CardTitle>
            <CardDescription>
              Full database restore is prohibited. Below are logged selective module restorations.
            </CardDescription>
          </CardHeader>
          <CardContent>
            {restoreLogs.length === 0 ? (
              <div className="text-center py-8 text-slate-400">No restore operations executed.</div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3">Initiated At</th>
                      <th className="px-4 py-3">Mode</th>
                      <th className="px-4 py-3">Categories</th>
                      <th className="px-4 py-3 text-center">Test Mode?</th>
                      <th className="px-4 py-3">Initiated By</th>
                      <th className="px-4 py-3 text-center">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {restoreLogs.map(l => (
                      <tr key={l.id} className="hover:bg-slate-50">
                        <td className="px-4 py-2.5 text-xs text-slate-500">{l.createdAt ? l.createdAt.substring(0, 16).replace('T', ' ') : '-'}</td>
                        <td className="px-4 py-2.5 font-bold">{l.restoreMode}</td>
                        <td className="px-4 py-2.5 text-xs font-mono">{l.selectedCategories}</td>
                        <td className="px-4 py-2.5 text-center">
                          <Badge variant="outline">{l.isTestRestore ? 'TEST SIMULATION' : 'LIVE DB'}</Badge>
                        </td>
                        <td className="px-4 py-2.5 text-slate-700">{l.initiatedBy}</td>
                        <td className="px-4 py-2.5 text-center">
                          <Badge className={l.status === 'COMPLETED' ? 'bg-emerald-600' : 'bg-red-600'}>
                            {l.status}
                          </Badge>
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

      {/* Tab 4: Staff Backup Permissions */}
      {activeTab === 'staff' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg flex items-center gap-2">
              <Lock className="w-5 h-5 text-slate-700" />
              Staff Backup Permissions (Default OFF)
            </CardTitle>
            <CardDescription>
              All backup management actions (Manual backup, history viewing, download, restore, deletion) are default OFF for staff.
            </CardDescription>
          </CardHeader>
          <CardContent>
            {staffPerms.length === 0 ? (
              <div className="text-center py-8 text-slate-400">
                No staff members configured in this shop. Permissions default to OFF.
              </div>
            ) : (
              <div className="border rounded-lg overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                    <tr>
                      <th className="px-4 py-3">Staff Username</th>
                      <th className="px-4 py-3 text-center">View History</th>
                      <th className="px-4 py-3 text-center">Manual Backup</th>
                      <th className="px-4 py-3 text-center">Download</th>
                      <th className="px-4 py-3 text-center">Restore</th>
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
                            checked={p.canViewHistory} 
                            onChange={e => {
                              const u = [...staffPerms]
                              u[idx].canViewHistory = e.target.checked
                              setStaffPerms(u)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canManualBackup} 
                            onChange={e => {
                              const u = [...staffPerms]
                              u[idx].canManualBackup = e.target.checked
                              setStaffPerms(u)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canDownload} 
                            onChange={e => {
                              const u = [...staffPerms]
                              u[idx].canDownload = e.target.checked
                              setStaffPerms(u)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <input 
                            type="checkbox" 
                            checked={p.canRestore} 
                            onChange={e => {
                              const u = [...staffPerms]
                              u[idx].canRestore = e.target.checked
                              setStaffPerms(u)
                            }}
                          />
                        </td>
                        <td className="px-4 py-3 text-center">
                          <Button 
                            size="sm" 
                            variant="outline"
                            onClick={async () => {
                              await saveStaffBackupPermission(p)
                              alert('Staff backup permissions saved')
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

      {/* Selective Restore Modal */}
      {showRestoreModal && restoreTargetBackup && (
        <div className="fixed inset-0 bg-black/50 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <Card className="max-w-md w-full bg-white shadow-2xl">
            <CardHeader>
              <CardTitle className="text-lg flex items-center gap-2">
                <RotateCcw className="w-5 h-5 text-indigo-600" />
                Selective Module Restore
              </CardTitle>
              <CardDescription>
                Full database restore is strictly prohibited. Choose restore mode and specific module categories.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="bg-slate-50 p-3 rounded-lg border text-xs">
                <div>Backup: <b>{restoreTargetBackup.backupNumber}</b></div>
                <div>Size: {(restoreTargetBackup.fileSizeBytes / 1024).toFixed(1)} KB</div>
                <div>Free Restores Left: <b>{entitlement?.freeRestoresRemaining ?? 0}</b></div>
              </div>

              <div>
                <label className="text-xs font-bold text-slate-700 uppercase block mb-1">Restore Mode</label>
                <div className="grid grid-cols-2 gap-2">
                  <label className={`p-2.5 rounded-lg border text-xs cursor-pointer flex flex-col gap-1 ${
                    restoreMode === 'REPLACE' ? 'border-indigo-600 bg-indigo-50 font-bold' : ''
                  }`}>
                    <div className="flex items-center gap-1.5">
                      <input type="radio" name="rmode" value="REPLACE" checked={restoreMode === 'REPLACE'} onChange={() => setRestoreMode('REPLACE')} />
                      <span>REPLACE Mode</span>
                    </div>
                    <span className="text-[10px] text-slate-500 font-normal">Overwrites selected category data</span>
                  </label>
                  <label className={`p-2.5 rounded-lg border text-xs cursor-pointer flex flex-col gap-1 ${
                    restoreMode === 'ADD' ? 'border-indigo-600 bg-indigo-50 font-bold' : ''
                  }`}>
                    <div className="flex items-center gap-1.5">
                      <input type="radio" name="rmode" value="ADD" checked={restoreMode === 'ADD'} onChange={() => setRestoreMode('ADD')} />
                      <span>ADD Mode</span>
                    </div>
                    <span className="text-[10px] text-slate-500 font-normal">Appends non-duplicate records</span>
                  </label>
                </div>
              </div>

              <div>
                <label className="text-xs font-bold text-slate-700 uppercase block mb-1">Select Categories to Restore *</label>
                <div className="grid grid-cols-2 gap-2 text-xs">
                  {['SETTINGS', 'CATALOG', 'INVENTORY', 'SALES', 'RETURNS'].map(cat => (
                    <label key={cat} className="flex items-center gap-2 p-2 border rounded-md">
                      <input 
                        type="checkbox"
                        checked={restoreCats.includes(cat)}
                        onChange={e => {
                          if (e.target.checked) setRestoreCats([...restoreCats, cat])
                          else setRestoreCats(restoreCats.filter(c => c !== cat))
                        }}
                      />
                      <span>{cat}</span>
                    </label>
                  ))}
                </div>
              </div>

              <div className="p-2.5 bg-blue-50 border border-blue-200 rounded-lg flex items-center gap-2 text-xs text-blue-900">
                <input 
                  type="checkbox" 
                  id="testRes" 
                  checked={isTestRestore} 
                  onChange={e => setIsTestRestore(e.target.checked)} 
                />
                <label htmlFor="testRes" className="cursor-pointer">
                  <b>Test Restore Simulation:</b> Validates decryption & integrity without altering database.
                </label>
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <Button variant="outline" onClick={() => setShowRestoreModal(false)} disabled={loading}>
                  Cancel
                </Button>
                <Button onClick={handleExecuteRestore} disabled={loading || restoreCats.length === 0} className="bg-indigo-600 hover:bg-indigo-700 text-white font-bold">
                  {loading ? 'Restoring...' : (isTestRestore ? 'Run Test Simulation' : 'Execute Selective Restore')}
                </Button>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  )
}
