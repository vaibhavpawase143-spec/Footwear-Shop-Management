import { useState, useEffect } from 'react'
import { 
  Trash2, 
  Sparkles, 
  AlertTriangle, 
  ShieldAlert, 
  CheckCircle2, 
  AlertCircle, 
  CloudUpload
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { triggerSmartCleanup, triggerHardReset, getCleanupLogs, getHardResetLogs } from '@/api/maintenance'
import type { SmartCleanupResultDto, HardResetResultDto } from '@/types/enterprise'

export function DataMaintenanceModal() {
  const [cleanupLogs, setCleanupLogs] = useState<any[]>([])
  const [resetLogs, setResetLogs] = useState<any[]>([])
  const [loading, setLoading] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)

  // Hard Reset Form State
  const [confirmationPhrase, setConfirmationPhrase] = useState('')
  const [ownerPassword, setOwnerPassword] = useState('')
  const [showConfirmModal, setShowConfirmModal] = useState(false)

  const REQUIRED_PHRASE = 'DELETE MY SHOP DATA'

  useEffect(() => {
    loadLogs()
  }, [])

  const loadLogs = async () => {
    try {
      const [cLogs, rLogs] = await Promise.all([
        getCleanupLogs(),
        getHardResetLogs()
      ])
      setCleanupLogs(cLogs)
      setResetLogs(rLogs)
    } catch {}
  }

  const handleRunCleanup = async () => {
    setLoading(true)
    setMsg(null)
    try {
      const res: SmartCleanupResultDto = await triggerSmartCleanup()
      setMsg({ 
        text: `Smart cleanup finished! Cleaned ${res.recordsCleaned} records, freeing ${(res.storageFreedBytes / 1024).toFixed(1)} KB.`, 
        type: 'success' 
      })
      loadLogs()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Smart cleanup failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleHardReset = async (e: React.FormEvent) => {
    e.preventDefault()
    if (confirmationPhrase !== REQUIRED_PHRASE) {
      setMsg({ text: `Confirmation phrase must match exactly '${REQUIRED_PHRASE}'`, type: 'error' })
      return
    }
    if (!ownerPassword) {
      setMsg({ text: 'Please enter your password for security authorization', type: 'error' })
      return
    }

    setLoading(true)
    setMsg(null)
    try {
      const res: HardResetResultDto = await triggerHardReset({
        confirmationPhrase: confirmationPhrase,
        password: ownerPassword
      })
      setMsg({ 
        text: `Hard Reset completed! Pre-reset cloud backup: ${res.preResetBackupNumber}. Business data purged. Post-reset Shop Setup Wizard is now ready.`, 
        type: 'success' 
      })
      setShowConfirmModal(false)
      setConfirmationPhrase('')
      setOwnerPassword('')
      loadLogs()
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Hard reset authorization failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-white p-5 rounded-xl border shadow-sm">
        <h2 className="text-2xl font-bold flex items-center gap-2 text-slate-900">
          <Sparkles className="w-6 h-6 text-indigo-600" />
          Smart Data Cleanup & Maintenance
        </h2>
        <p className="text-sm text-slate-500 mt-1">
          Automated hygiene cleanup for expired drafts and storage, plus authorized full data reset with mandatory pre-reset cloud backup.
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

      {/* Section 1: Smart Daily Cleanup */}
      <Card>
        <CardHeader>
          <div className="flex justify-between items-center">
            <div>
              <CardTitle className="text-lg flex items-center gap-2">
                <Sparkles className="w-5 h-5 text-blue-600" />
                Smart Data Cleanup
              </CardTitle>
              <CardDescription>
                Automatically runs daily at 12:00 AM Asia/Kolkata. Safely removes expired product import drafts (older than 30 days + 7-day recovery) and temporary download files.
              </CardDescription>
            </div>
            <Button onClick={handleRunCleanup} disabled={loading} variant="outline" className="flex items-center gap-2">
              <Sparkles className="w-4 h-4 text-blue-600" />
              {loading ? 'Cleaning...' : 'Run Smart Cleanup Now'}
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          <h4 className="text-xs font-bold uppercase text-slate-400 mb-2">Recent Cleanup Logs</h4>
          {cleanupLogs.length === 0 ? (
            <div className="text-xs text-slate-400 py-3">No cleanup executions recorded yet.</div>
          ) : (
            <div className="border rounded-lg overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead className="bg-slate-100 text-slate-700 font-semibold uppercase">
                  <tr>
                    <th className="px-3 py-2">Timestamp</th>
                    <th className="px-3 py-2">Type</th>
                    <th className="px-3 py-2">Records Cleaned</th>
                    <th className="px-3 py-2">Storage Freed</th>
                    <th className="px-3 py-2">Initiated By</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {cleanupLogs.slice(0, 5).map(l => (
                    <tr key={l.id}>
                      <td className="px-3 py-2 text-slate-500">{l.createdAt ? l.createdAt.substring(0, 16).replace('T', ' ') : '-'}</td>
                      <td className="px-3 py-2 font-semibold">{l.cleanupType}</td>
                      <td className="px-3 py-2">{l.recordsCleaned}</td>
                      <td className="px-3 py-2">{(l.storageFreedBytes / 1024).toFixed(1)} KB</td>
                      <td className="px-3 py-2">{l.initiatedBy}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </CardContent>
      </Card>

      {/* Section 2: Danger Zone - Hard Reset */}
      <Card className="border-red-300 bg-red-50/20">
        <CardHeader>
          <div className="flex items-center gap-2 text-red-700">
            <ShieldAlert className="w-6 h-6" />
            <CardTitle className="text-lg">Danger Zone: Full Shop Data Reset (Hard Reset)</CardTitle>
          </div>
          <CardDescription className="text-red-950 font-medium">
            Wipes all tenant business data (Products, Variants, Inventory, Sales, Returns) while strictly preserving owner/staff logins, software license, payment history, and audit logs.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="bg-white p-4 rounded-xl border border-red-200 space-y-3">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
              <div className="p-3 bg-red-50 rounded-lg border border-red-200">
                <span className="font-bold text-red-900 block mb-1">DATA DELETED:</span>
                <ul className="list-disc list-inside space-y-0.5 text-red-800">
                  <li>Sales, Sale Items, Sale Payments</li>
                  <li>Returns, Return Items, Exchange Items</li>
                  <li>Inventory Stocks & Stock Movements</li>
                  <li>Product Variants & Product Catalog</li>
                  <li>Import Drafts & Import History</li>
                  <li>Saved & Scheduled Reports</li>
                </ul>
              </div>

              <div className="p-3 bg-emerald-50 rounded-lg border border-emerald-200">
                <span className="font-bold text-emerald-900 block mb-1">STRICTLY PRESERVED:</span>
                <ul className="list-disc list-inside space-y-0.5 text-emerald-800">
                  <li>Shop Owner & Staff User Logins (Users table)</li>
                  <li>Tenant Account & Domain Configuration</li>
                  <li>Paid Software License Keys & Expiry</li>
                  <li>License & Backup UPI Payment Receipts</li>
                  <li>System & Security Audit Logs</li>
                  <li>Mandatory Pre-Reset Cloud Backup Record</li>
                </ul>
              </div>
            </div>

            <div className="p-3 bg-amber-50 border border-amber-200 rounded-lg flex items-center gap-3 text-xs text-amber-900">
              <CloudUpload className="w-5 h-5 text-amber-700 shrink-0" />
              <div>
                <b>Safety Guarantee:</b> An automated cloud backup (<code>PRE_RESET</code>) is taken FIRST before deleting any row. A notification is also logged for the Super Admin.
              </div>
            </div>

            <Button 
              variant="destructive" 
              onClick={() => setShowConfirmModal(true)} 
              className="bg-red-600 hover:bg-red-700 text-white font-bold flex items-center gap-2"
            >
              <Trash2 className="w-4 h-4" />
              Initiate Hard Reset Protocol
            </Button>
          </div>

          {/* Hard Reset History */}
          {resetLogs.length > 0 && (
            <div className="pt-2">
              <h4 className="text-xs font-bold uppercase text-slate-500 mb-2">Hard Reset Logs</h4>
              <div className="border rounded-lg bg-white overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-100 text-slate-700 uppercase">
                    <tr>
                      <th className="px-3 py-2">Timestamp</th>
                      <th className="px-3 py-2">Initiated By</th>
                      <th className="px-3 py-2">Summary</th>
                      <th className="px-3 py-2">Admin Notified?</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {resetLogs.map(rl => (
                      <tr key={rl.id}>
                        <td className="px-3 py-2 text-slate-500">{rl.createdAt ? rl.createdAt.substring(0, 16).replace('T', ' ') : '-'}</td>
                        <td className="px-3 py-2 font-bold">{rl.initiatedBy}</td>
                        <td className="px-3 py-2">{rl.recordsDeletedSummary}</td>
                        <td className="px-3 py-2">
                          <Badge className="bg-emerald-600">YES</Badge>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </CardContent>
      </Card>

      {/* Confirmation Modal */}
      {showConfirmModal && (
        <div className="fixed inset-0 bg-black/60 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <Card className="max-w-md w-full bg-white border-red-500 shadow-2xl">
            <CardHeader className="bg-red-50 border-b border-red-100">
              <CardTitle className="text-lg text-red-900 flex items-center gap-2">
                <AlertTriangle className="w-5 h-5 text-red-600" />
                Confirm Shop Hard Reset
              </CardTitle>
              <CardDescription className="text-red-700 text-xs">
                This action purges all business data. An automated pre-reset backup will be stored first.
              </CardDescription>
            </CardHeader>
            <CardContent className="p-5 space-y-4">
              <form onSubmit={handleHardReset} className="space-y-4">
                <div>
                  <label className="text-xs font-bold text-slate-700 block mb-1">
                    Type exact confirmation phrase: <span className="font-mono text-red-600 font-extrabold">{REQUIRED_PHRASE}</span>
                  </label>
                  <input 
                    type="text" 
                    placeholder={REQUIRED_PHRASE}
                    value={confirmationPhrase}
                    onChange={e => setConfirmationPhrase(e.target.value)}
                    required
                    className="w-full p-2.5 border-2 rounded-md text-sm font-mono tracking-wide"
                  />
                </div>

                <div>
                  <label className="text-xs font-bold text-slate-700 block mb-1">
                    Enter Shop Owner Password *
                  </label>
                  <input 
                    type="password" 
                    placeholder="Your account password"
                    value={ownerPassword}
                    onChange={e => setOwnerPassword(e.target.value)}
                    required
                    className="w-full p-2.5 border rounded-md text-sm"
                  />
                </div>

                <div className="flex justify-end gap-2 pt-2">
                  <Button 
                    type="button" 
                    variant="outline" 
                    onClick={() => setShowConfirmModal(false)}
                    disabled={loading}
                  >
                    Cancel
                  </Button>
                  <Button 
                    type="submit" 
                    disabled={loading || confirmationPhrase !== REQUIRED_PHRASE || !ownerPassword}
                    className="bg-red-600 hover:bg-red-700 text-white font-bold"
                  >
                    {loading ? 'Creating Backup & Purging...' : 'Confirm & Wipe Business Data'}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  )
}
