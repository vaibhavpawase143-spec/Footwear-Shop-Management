import { useState, useEffect } from 'react'
import { Store, Settings, UserPlus, Check, Copy, CheckCircle2, Palette, ShieldCheck } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { BillCustomizationDashboard } from '@/components/billing/BillCustomizationDashboard'
import { ShopOwnerLicensePayment } from '@/components/ShopOwnerLicensePayment'
import { BackupDashboard } from '@/components/backup/BackupDashboard'
import { DataMaintenanceModal } from '@/components/maintenance/DataMaintenanceModal'
import { Database, Sparkles, Receipt } from 'lucide-react'
import { GstManagementTab } from '@/components/gst/GstManagementTab'
import { 
  getShopProfile, 
  updateShopProfile, 
  getShopSettings, 
  updateShopSettings, 
  getStaffList, 
  inviteStaff, 
  getStaffInvitations, 
  revokeInvitation, 
  toggleStaffStatus,
  assignStaffRole 
} from '@/api/tenant'
import type { TenantProfileResponse, TenantSettingsDto, UserSummaryDto, StaffInvitationResponse } from '@/types'

interface ShopOwnerDashboardProps {
  initialTab?: 'profile' | 'settings' | 'staff' | 'billing' | 'license' | 'backup' | 'maintenance' | 'gst'
  onLicenseActivated?: () => void
}

export function ShopOwnerDashboard({ initialTab = 'profile', onLicenseActivated }: ShopOwnerDashboardProps = {}) {
  const [activeTab, setActiveTab] = useState<'profile' | 'settings' | 'staff' | 'billing' | 'license' | 'backup' | 'maintenance' | 'gst'>(initialTab)

  useEffect(() => {
    setActiveTab(initialTab)
  }, [initialTab])
  const [profile, setProfile] = useState<TenantProfileResponse | null>(null)
  const [staff, setStaff] = useState<UserSummaryDto[]>([])
  const [invitations, setInvitations] = useState<StaffInvitationResponse[]>([])
  
  const [loading, setLoading] = useState(false)
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null)

  // Profile Form state
  const [profileForm, setProfileForm] = useState<Partial<TenantProfileResponse>>({})
  // Settings Form state
  const [settingsForm, setSettingsForm] = useState<Partial<TenantSettingsDto>>({})
  // Staff Invite Form state
  const [inviteEmail, setInviteEmail] = useState('')
  const [inviteRole, setInviteRole] = useState('ROLE_STAFF')
  const [createdInviteToken, setCreatedInviteToken] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  const loadData = async () => {
    setLoading(true)
    setMsg(null)
    try {
      const [p, s, st, inv] = await Promise.all([
        getShopProfile(),
        getShopSettings(),
        getStaffList(),
        getStaffInvitations(),
      ])
      setProfile(p)
      setProfileForm(p)
      setSettingsForm(s)
      setStaff(st)
      setInvitations(inv)
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Failed to load shop data', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadData()
  }, [])

  const handleProfileSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setLoading(true)
    try {
      const updated = await updateShopProfile(profileForm)
      setProfile(updated)
      setMsg({ text: 'Shop profile updated successfully', type: 'success' })
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Profile update failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleSettingsSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setLoading(true)
    try {
      const updated = await updateShopSettings(settingsForm)
      setSettingsForm(updated)
      setMsg({ text: 'Shop settings updated successfully', type: 'success' })
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Settings update failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleInviteStaff = async (e: React.FormEvent) => {
    e.preventDefault()
    setLoading(true)
    setCreatedInviteToken(null)
    try {
      const inv = await inviteStaff({ email: inviteEmail, roleName: inviteRole })
      setCreatedInviteToken(inv.invitationToken || null)
      setInviteEmail('')
      setMsg({ text: 'Staff invitation created successfully', type: 'success' })
      const updatedInv = await getStaffInvitations()
      setInvitations(updatedInv)
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Invitation failed', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  const handleRevokeInvite = async (invitationId: number) => {
    try {
      await revokeInvitation(invitationId)
      setMsg({ text: 'Invitation revoked', type: 'success' })
      const updatedInv = await getStaffInvitations()
      setInvitations(updatedInv)
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Revocation failed', type: 'error' })
    }
  }

  const handleToggleStaffStatus = async (userId: number, currentActive: boolean) => {
    try {
      await toggleStaffStatus(userId, !currentActive)
      setMsg({ text: 'Staff status updated', type: 'success' })
      const updatedStaff = await getStaffList()
      setStaff(updatedStaff)
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Failed to update staff status', type: 'error' })
    }
  }

  const handleAssignRole = async (userId: number, newRole: string) => {
    try {
      await assignStaffRole(userId, newRole)
      setMsg({ text: 'Staff role updated successfully', type: 'success' })
      const updatedStaff = await getStaffList()
      setStaff(updatedStaff)
    } catch (err: any) {
      setMsg({ text: err.response?.data?.message || err.message || 'Failed to update staff role', type: 'error' })
    }
  }

  const copyToClipboard = (text: string) => {
    navigator.clipboard.writeText(text)
    setCopied(true)
    setTimeout(() => setCopied(false), 2000)
  }

  return (
    <div className="space-y-6">
      {/* Standardized Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-slate-900">
            {profile?.name ? `${profile.name} — Store Administration` : 'Store Administration'}
          </h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Configure store profile, staff permissions, GST compliance, subscription license, and backups.
          </p>
        </div>
        <div className="flex items-center gap-2">
          {profile?.status && (
            <Badge variant={profile.status === 'ACTIVE' ? 'success' : 'secondary'} className="text-xs">
              {profile.status}
            </Badge>
          )}
          <Button size="sm" variant="outline" onClick={loadData} disabled={loading} className="text-xs">
            Refresh
          </Button>
        </div>
      </div>

      {/* Navigation Tabs */}
      <div className="flex border-b border-slate-200 bg-white rounded-t-xl px-4 pt-3 gap-2 overflow-x-auto">
        <button
          onClick={() => setActiveTab('profile')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'profile' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Store className="w-4 h-4" />
          Store Profile
        </button>

        <button
          onClick={() => setActiveTab('settings')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'settings' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Settings className="w-4 h-4" />
          Store Settings
        </button>

        <button
          onClick={() => setActiveTab('staff')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'staff' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <UserPlus className="w-4 h-4" />
          Staff &amp; Invitations ({staff.length})
        </button>

        <button
          onClick={() => setActiveTab('billing')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'billing' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Palette className="w-4 h-4" />
          Bill Customization &amp; Print Designer
        </button>

        <button
          onClick={() => setActiveTab('gst')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'gst' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Receipt className="w-4 h-4 text-emerald-600" />
          GST Compliance &amp; Invoices
        </button>

        <button
          onClick={() => setActiveTab('license')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'license' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <ShieldCheck className="w-4 h-4" />
          Subscription &amp; Payments
        </button>

        <button
          onClick={() => setActiveTab('backup')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'backup' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Database className="w-4 h-4 text-indigo-600" />
          Cloud Backup &amp; Restore
        </button>

        <button
          onClick={() => setActiveTab('maintenance')}
          className={`pb-3 px-4 text-xs font-bold transition-all border-b-2 cursor-pointer flex items-center gap-1.5 ${
            activeTab === 'maintenance' ? 'border-indigo-600 text-indigo-600' : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <Sparkles className="w-4 h-4 text-amber-600" />
          Cleanup &amp; Reset
        </button>
      </div>

      {msg && (
        <div className={`p-3 rounded-lg text-xs flex justify-between items-center ${
          msg.type === 'success' ? 'bg-emerald-50 border border-emerald-200 text-emerald-900' : 'bg-red-50 border border-red-200 text-red-900'
        }`}>
          <span>{msg.text}</span>
          <button onClick={() => setMsg(null)} className="font-bold ml-2">×</button>
        </div>
      )}

      {/* Tab 1: Store Profile */}
      {activeTab === 'profile' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg">Footwear Store Profile</CardTitle>
            <CardDescription>Manage shop business address, currency, timezone, and retail store details.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleProfileSubmit} className="space-y-4 text-xs">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Store Name</label>
                  <input
                    type="text"
                    required
                    value={profileForm.name || ''}
                    onChange={(e) => setProfileForm({ ...profileForm, name: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Subdomain Slug (Immutable)</label>
                  <input
                    type="text"
                    disabled
                    value={profile?.subdomain || ''}
                    className="w-full h-9 px-3 rounded-lg border border-slate-200 bg-slate-100 font-mono text-xs text-slate-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Contact Phone</label>
                  <input
                    type="text"
                    value={profileForm.phone || ''}
                    onChange={(e) => setProfileForm({ ...profileForm, phone: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                    placeholder="+1 555 123 4567"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Store Email</label>
                  <input
                    type="email"
                    value={profileForm.email || ''}
                    onChange={(e) => setProfileForm({ ...profileForm, email: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                    placeholder="store@shoes.com"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Physical Store Address</label>
                  <input
                    type="text"
                    value={profileForm.address || ''}
                    onChange={(e) => setProfileForm({ ...profileForm, address: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                    placeholder="123 Retail Ave, Suite 4B"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">City</label>
                  <input
                    type="text"
                    value={profileForm.city || ''}
                    onChange={(e) => setProfileForm({ ...profileForm, city: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Country</label>
                  <input
                    type="text"
                    value={profileForm.country || ''}
                    onChange={(e) => setProfileForm({ ...profileForm, country: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Base Currency</label>
                  <select
                    value={profileForm.currency || 'USD'}
                    onChange={(e) => setProfileForm({ ...profileForm, currency: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs bg-white focus:ring-2 focus:ring-indigo-500"
                  >
                    <option value="USD">USD ($)</option>
                    <option value="EUR">EUR (€)</option>
                    <option value="GBP">GBP (£)</option>
                    <option value="INR">INR (₹)</option>
                    <option value="CAD">CAD ($)</option>
                  </select>
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Timezone</label>
                  <input
                    type="text"
                    value={profileForm.timezone || 'UTC'}
                    onChange={(e) => setProfileForm({ ...profileForm, timezone: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                  />
                </div>
              </div>

              <div className="pt-3 flex justify-end">
                <Button type="submit" disabled={loading}>Save Profile</Button>
              </div>
            </form>
          </CardContent>
        </Card>
      )}

      {/* Tab 2: Store Settings */}
      {activeTab === 'settings' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-lg">POS &amp; Inventory Settings</CardTitle>
            <CardDescription>Configure footwear discounting rules, low stock inventory thresholds, and receipt formatting.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSettingsSubmit} className="space-y-4 text-xs">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="flex items-center gap-2 p-3 rounded-lg border border-slate-200">
                  <input
                    type="checkbox"
                    id="staff-discount"
                    checked={settingsForm.allowStaffDiscount ?? false}
                    onChange={(e) => setSettingsForm({ ...settingsForm, allowStaffDiscount: e.target.checked })}
                    className="h-4 w-4 text-indigo-600 rounded"
                  />
                  <label htmlFor="staff-discount" className="font-semibold text-slate-700">
                    Allow Staff Manual POS Discounts
                  </label>
                </div>

                <div className="flex items-center gap-2 p-3 rounded-lg border border-slate-200">
                  <input
                    type="checkbox"
                    id="loyalty"
                    checked={settingsForm.enableLoyaltyPoints ?? true}
                    onChange={(e) => setSettingsForm({ ...settingsForm, enableLoyaltyPoints: e.target.checked })}
                    className="h-4 w-4 text-indigo-600 rounded"
                  />
                  <label htmlFor="loyalty" className="font-semibold text-slate-700">
                    Enable Customer Loyalty Point Accrual
                  </label>
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Max Discount Percentage (%)</label>
                  <input
                    type="number"
                    min="0"
                    max="100"
                    step="0.5"
                    value={settingsForm.maxDiscountPercentage ?? 15}
                    onChange={(e) => setSettingsForm({ ...settingsForm, maxDiscountPercentage: parseFloat(e.target.value) })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Low Footwear Stock Threshold</label>
                  <input
                    type="number"
                    min="1"
                    max="100"
                    value={settingsForm.lowStockAlertThreshold ?? 5}
                    onChange={(e) => setSettingsForm({ ...settingsForm, lowStockAlertThreshold: parseInt(e.target.value, 10) })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs"
                  />
                  <span className="text-3xs text-slate-400">Triggers re-order alert when size SKU drops below this amount.</span>
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Default Sales Tax Rate (%)</label>
                  <input
                    type="number"
                    min="0"
                    max="50"
                    step="0.01"
                    value={settingsForm.defaultTaxRate ?? 0}
                    onChange={(e) => setSettingsForm({ ...settingsForm, defaultTaxRate: parseFloat(e.target.value) })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Receipt Footer Message</label>
                  <input
                    type="text"
                    value={settingsForm.receiptFooterMessage || ''}
                    onChange={(e) => setSettingsForm({ ...settingsForm, receiptFooterMessage: e.target.value })}
                    placeholder="Thank you for shopping!"
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs"
                  />
                </div>
              </div>

              <div className="pt-3 flex justify-end">
                <Button type="submit" disabled={loading}>Save Settings</Button>
              </div>
            </form>
          </CardContent>
        </Card>
      )}

      {/* Tab 3: Staff & Invitations */}
      {activeTab === 'staff' && (
        <div className="space-y-6">
          {/* Invite Form */}
          <Card>
            <CardHeader>
              <CardTitle className="text-lg">Invite New Staff Member</CardTitle>
              <CardDescription>Issue a secure invitation token for store associates or co-owners.</CardDescription>
            </CardHeader>
            <CardContent>
              <form onSubmit={handleInviteStaff} className="space-y-3">
                <div className="flex flex-col sm:flex-row gap-3">
                  <div className="flex-1">
                    <input
                      type="email"
                      required
                      placeholder="employee@footwear.com"
                      value={inviteEmail}
                      onChange={(e) => setInviteEmail(e.target.value)}
                      className="w-full h-10 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                    />
                  </div>

                  <div className="w-48">
                    <select
                      value={inviteRole}
                      onChange={(e) => setInviteRole(e.target.value)}
                      className="w-full h-10 px-3 rounded-lg border border-slate-300 text-xs bg-white"
                    >
                      <option value="ROLE_STAFF">Staff / Cashier</option>
                      <option value="ROLE_SHOP_OWNER">Store Co-Owner</option>
                    </select>
                  </div>

                  <Button type="submit" disabled={loading} className="gap-1">
                    <UserPlus className="w-3.5 h-3.5" />
                    Send Invite
                  </Button>
                </div>
              </form>

              {createdInviteToken && (
                <div className="mt-4 p-4 rounded-xl bg-indigo-50 border border-indigo-200 space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-indigo-950 flex items-center gap-1.5">
                      <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                      Invitation Token Generated
                    </span>
                    <Button 
                      size="sm" 
                      variant="outline" 
                      onClick={() => copyToClipboard(createdInviteToken)}
                      className="h-7 text-xs gap-1"
                    >
                      {copied ? <Check className="w-3 h-3 text-emerald-600" /> : <Copy className="w-3 h-3" />}
                      {copied ? 'Copied' : 'Copy Token'}
                    </Button>
                  </div>
                  <p className="text-3xs text-slate-500">
                    Share this one-time token with the invitee to complete account setup:
                  </p>
                  <pre className="p-2 rounded bg-white border border-indigo-100 font-mono text-2xs text-slate-800 break-all select-all">
                    {createdInviteToken}
                  </pre>
                </div>
              )}
            </CardContent>
          </Card>

          {/* Active Staff List */}
          <Card>
            <CardHeader>
              <CardTitle className="text-lg">Active Store Personnel</CardTitle>
              <CardDescription>Users authorized to access POS terminal and inventory for this shop.</CardDescription>
            </CardHeader>
            <CardContent>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="bg-slate-100 text-slate-600 uppercase font-semibold border-b border-slate-200">
                    <tr>
                      <th className="px-4 py-3">Username</th>
                      <th className="px-4 py-3">Email</th>
                      <th className="px-4 py-3">Role</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200">
                    {staff.map((s) => (
                      <tr key={s.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 font-semibold text-slate-900">{s.username}</td>
                        <td className="px-4 py-3 font-mono text-slate-600">{s.email}</td>
                        <td className="px-4 py-3">
                          <select
                            value={s.roles.includes('ROLE_SHOP_OWNER') ? 'ROLE_SHOP_OWNER' : 'ROLE_STAFF'}
                            onChange={(e) => handleAssignRole(s.id, e.target.value)}
                            className="px-2 py-0.5 rounded text-2xs font-semibold bg-indigo-50 text-indigo-800 border border-indigo-200 cursor-pointer focus:ring-1 focus:ring-indigo-500"
                          >
                            <option value="ROLE_STAFF">Staff / Cashier</option>
                            <option value="ROLE_SHOP_OWNER">Store Co-Owner</option>
                          </select>
                        </td>
                        <td className="px-4 py-3">
                          {s.isActive !== false ? (
                            <Badge variant="success">Active</Badge>
                          ) : (
                            <Badge variant="destructive">Disabled</Badge>
                          )}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Button
                            size="sm"
                            variant={s.isActive !== false ? 'destructive' : 'default'}
                            onClick={() => handleToggleStaffStatus(s.id, s.isActive !== false)}
                            className="h-7 text-xs"
                          >
                            {s.isActive !== false ? 'Deactivate' : 'Reactivate'}
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>

          {/* Pending Invitations List */}
          {invitations.length > 0 && (
            <Card>
              <CardHeader>
                <CardTitle className="text-lg">Invitation History</CardTitle>
                <CardDescription>Pending and historic invitations sent to prospective staff.</CardDescription>
              </CardHeader>
              <CardContent>
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-slate-100 text-slate-600 uppercase font-semibold border-b border-slate-200">
                      <tr>
                        <th className="px-4 py-3">Invited Email</th>
                        <th className="px-4 py-3">Assigned Role</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-4 py-3">Expires At</th>
                        <th className="px-4 py-3 text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-200">
                      {invitations.map((i) => (
                        <tr key={i.id}>
                          <td className="px-4 py-3 font-medium text-slate-900">{i.email}</td>
                          <td className="px-4 py-3 font-mono">{i.roleName}</td>
                          <td className="px-4 py-3">
                            <span className={`px-2 py-0.5 rounded text-3xs font-semibold ${
                              i.status === 'ACCEPTED' ? 'bg-emerald-100 text-emerald-800' :
                              i.status === 'PENDING' ? 'bg-amber-100 text-amber-800' : 'bg-slate-100 text-slate-600'
                            }`}>
                              {i.status}
                            </span>
                          </td>
                          <td className="px-4 py-3 text-slate-500">
                            {new Date(i.expiresAt).toLocaleDateString()}
                          </td>
                          <td className="px-4 py-3 text-right">
                            {i.status === 'PENDING' && (
                              <Button
                                size="sm"
                                variant="outline"
                                onClick={() => handleRevokeInvite(i.id)}
                                className="h-7 text-xs text-red-600 hover:bg-red-50"
                              >
                                Revoke
                              </Button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </CardContent>
            </Card>
          )}
        </div>
      )}

      {activeTab === 'billing' && (
        <BillCustomizationDashboard />
      )}

      {activeTab === 'gst' && (
        <GstManagementTab />
      )}

      {activeTab === 'license' && (
        <ShopOwnerLicensePayment onLicenseActivated={onLicenseActivated} />
      )}

      {activeTab === 'backup' && (
        <BackupDashboard />
      )}

      {activeTab === 'maintenance' && (
        <DataMaintenanceModal />
      )}
    </div>
  )
}
