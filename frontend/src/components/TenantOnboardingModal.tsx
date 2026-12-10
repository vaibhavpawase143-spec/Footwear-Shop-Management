import { useState, useMemo } from 'react'
import { ShoppingBag, ArrowRight, Store, Check, X, ShieldAlert, Loader2 } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { onboardTenant } from '@/api/tenant'
import type { TenantOnboardingRequest, AuthResponse } from '@/types'

const RESERVED_SLUGS = ['admin', 'api', 'auth', 'platform', 'public', 'www', 'app', 'system', 'support']

interface TenantOnboardingModalProps {
  onSuccess: (res: AuthResponse) => void
  onCancel: () => void
}

export function TenantOnboardingModal({ onSuccess, onCancel }: TenantOnboardingModalProps) {
  const [form, setForm] = useState<TenantOnboardingRequest>({
    shopName: '',
    subdomain: '',
    phone: '',
    email: '',
    address: '',
    city: '',
    state: '',
    postalCode: '',
    country: 'India',
    currency: 'INR',
    timezone: 'Asia/Kolkata',
    ownerUsername: '',
    ownerEmail: '',
    ownerPassword: '',
    ownerFirstName: '',
    ownerLastName: '',
  })

  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  // Password complexity verification
  const passwordRules = useMemo(() => {
    const pwd = form.ownerPassword || ''
    return {
      minLength: pwd.length >= 8,
      hasUpper: /[A-Z]/.test(pwd),
      hasLower: /[a-z]/.test(pwd),
      hasDigit: /[0-9]/.test(pwd),
      hasSpecial: /[!@#$%^&*(),.?":{}|<>]/.test(pwd),
    }
  }, [form.ownerPassword])

  const isPasswordValid = Object.values(passwordRules).every(Boolean)
  const isSlugReserved = RESERVED_SLUGS.includes(form.subdomain.trim().toLowerCase())

  const handleSubdomainAutoFill = (name: string) => {
    const slug = name
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '')
    setForm(prev => ({
      ...prev,
      shopName: name,
      subdomain: prev.subdomain ? prev.subdomain : slug
    }))
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (loading) return

    if (isSlugReserved) {
      setError(`The subdomain "${form.subdomain}" is reserved and cannot be registered. Please choose another slug.`)
      return
    }

    if (!isPasswordValid) {
      setError('Please satisfy all password complexity requirements before continuing.')
      return
    }

    setLoading(true)
    setError(null)
    try {
      const res = await onboardTenant(form)
      onSuccess(res)
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Onboarding failed')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4 overflow-y-auto">
      <Card className="max-w-3xl w-full my-8 shadow-2xl border-slate-300">
        <CardHeader className="pb-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <div className="h-9 w-9 rounded-lg bg-indigo-600 flex items-center justify-center text-white font-bold">
                <ShoppingBag className="w-5 h-5" />
              </div>
              <div>
                <CardTitle className="text-xl">Onboard New Footwear Shop</CardTitle>
                <CardDescription>Register your store and provision your Shop Owner account (7-Day Free Trial included).</CardDescription>
              </div>
            </div>
            <span className="px-2.5 py-1 rounded-full bg-emerald-50 border border-emerald-200 text-emerald-700 text-[11px] font-semibold shrink-0">
              7-Day Free Trial
            </span>
          </div>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4 text-xs">
            {error && (
              <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-700 font-medium flex items-center gap-2">
                <ShieldAlert className="w-4 h-4 shrink-0 text-red-600" />
                <span>{error}</span>
              </div>
            )}

            {/* Section 1: Shop Profile */}
            <div className="space-y-3">
              <h4 className="font-bold text-slate-800 text-xs uppercase tracking-wider flex items-center gap-1.5 border-b border-slate-100 pb-1">
                <Store className="w-3.5 h-3.5 text-indigo-600" />
                1. Footwear Shop Profile
              </h4>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Shop Name *</label>
                  <input
                    type="text"
                    required
                    maxLength={100}
                    placeholder="e.g. Urban Kicks Flagship"
                    value={form.shopName}
                    onChange={(e) => handleSubdomainAutoFill(e.target.value)}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Subdomain Slug *</label>
                  <input
                    type="text"
                    required
                    pattern="^[a-z0-9-]+$"
                    maxLength={64}
                    title="Lowercase letters, numbers, and hyphens only"
                    placeholder="e.g. urban-kicks"
                    value={form.subdomain}
                    onChange={(e) => setForm({ ...form, subdomain: e.target.value.toLowerCase().replace(/[^a-z0-9-]/g, '') })}
                    className={`w-full h-9 px-3 rounded-lg border font-mono focus:ring-2 focus:ring-indigo-500 ${
                      isSlugReserved ? 'border-red-400 text-red-700 bg-red-50' : 'border-slate-300 text-indigo-700'
                    }`}
                  />
                  {isSlugReserved ? (
                    <span className="text-3xs text-red-600 font-medium">⚠️ Reserved system keyword. Choose a different slug.</span>
                  ) : (
                    <span className="text-3xs text-slate-400">Used as unique tenant_id: {form.subdomain || '...'}</span>
                  )}
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Contact Phone</label>
                  <input
                    type="tel"
                    maxLength={50}
                    placeholder="+1 555 0199"
                    value={form.phone || ''}
                    onChange={(e) => setForm({ ...form, phone: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Shop Contact Email</label>
                  <input
                    type="email"
                    maxLength={255}
                    placeholder="contact@urbankicks.com"
                    value={form.email || ''}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Store Address</label>
                  <input
                    type="text"
                    maxLength={255}
                    placeholder="450 Fashion Ave, Suite 100"
                    value={form.address || ''}
                    onChange={(e) => setForm({ ...form, address: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">City</label>
                  <input
                    type="text"
                    maxLength={100}
                    placeholder="New York"
                    value={form.city || ''}
                    onChange={(e) => setForm({ ...form, city: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">State / Province</label>
                  <input
                    type="text"
                    maxLength={100}
                    placeholder="NY"
                    value={form.state || ''}
                    onChange={(e) => setForm({ ...form, state: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Postal Code</label>
                  <input
                    type="text"
                    maxLength={20}
                    placeholder="10001"
                    value={form.postalCode || ''}
                    onChange={(e) => setForm({ ...form, postalCode: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Store Currency</label>
                  <select
                    value={form.currency}
                    onChange={(e) => setForm({ ...form, currency: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 bg-white"
                  >
                    <option value="USD">USD ($)</option>
                    <option value="EUR">EUR (€)</option>
                    <option value="GBP">GBP (£)</option>
                    <option value="INR">INR (₹)</option>
                    <option value="CAD">CAD ($)</option>
                  </select>
                </div>
              </div>
            </div>

            {/* Section 2: Shop Owner Credentials */}
            <div className="space-y-3 pt-2">
              <h4 className="font-bold text-slate-800 text-xs uppercase tracking-wider flex items-center gap-1.5 border-b border-slate-100 pb-1">
                2. Shop Owner Credentials
              </h4>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">First Name</label>
                  <input
                    type="text"
                    maxLength={100}
                    placeholder="Marcus"
                    value={form.ownerFirstName || ''}
                    onChange={(e) => setForm({ ...form, ownerFirstName: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Last Name</label>
                  <input
                    type="text"
                    maxLength={100}
                    placeholder="Vance"
                    value={form.ownerLastName || ''}
                    onChange={(e) => setForm({ ...form, ownerLastName: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Owner Username *</label>
                  <input
                    type="text"
                    required
                    maxLength={50}
                    placeholder="marcus_owner"
                    value={form.ownerUsername}
                    onChange={(e) => setForm({ ...form, ownerUsername: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Owner Email *</label>
                  <input
                    type="email"
                    required
                    maxLength={255}
                    placeholder="marcus@urbankicks.com"
                    value={form.ownerEmail}
                    onChange={(e) => setForm({ ...form, ownerEmail: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Password *</label>
                  <input
                    type="password"
                    required
                    placeholder="••••••••••••"
                    value={form.ownerPassword}
                    onChange={(e) => setForm({ ...form, ownerPassword: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />

                  {/* Password Complexity Checklist matching backend @ValidPassword */}
                  <div className="mt-2 p-2.5 bg-slate-50 rounded-lg border border-slate-200">
                    <span className="text-3xs font-semibold text-slate-600 uppercase tracking-wider block mb-1">
                      Password Policy Requirements:
                    </span>
                    <div className="grid grid-cols-2 sm:grid-cols-3 gap-1.5 text-3xs">
                      <div className={`flex items-center gap-1 ${passwordRules.minLength ? 'text-emerald-700 font-medium' : 'text-slate-500'}`}>
                        {passwordRules.minLength ? <Check className="w-3 h-3 text-emerald-600" /> : <X className="w-3 h-3 text-slate-400" />}
                        At least 8 characters
                      </div>
                      <div className={`flex items-center gap-1 ${passwordRules.hasUpper ? 'text-emerald-700 font-medium' : 'text-slate-500'}`}>
                        {passwordRules.hasUpper ? <Check className="w-3 h-3 text-emerald-600" /> : <X className="w-3 h-3 text-slate-400" />}
                        Uppercase letter (A-Z)
                      </div>
                      <div className={`flex items-center gap-1 ${passwordRules.hasLower ? 'text-emerald-700 font-medium' : 'text-slate-500'}`}>
                        {passwordRules.hasLower ? <Check className="w-3 h-3 text-emerald-600" /> : <X className="w-3 h-3 text-slate-400" />}
                        Lowercase letter (a-z)
                      </div>
                      <div className={`flex items-center gap-1 ${passwordRules.hasDigit ? 'text-emerald-700 font-medium' : 'text-slate-500'}`}>
                        {passwordRules.hasDigit ? <Check className="w-3 h-3 text-emerald-600" /> : <X className="w-3 h-3 text-slate-400" />}
                        Number (0-9)
                      </div>
                      <div className={`flex items-center gap-1 ${passwordRules.hasSpecial ? 'text-emerald-700 font-medium' : 'text-slate-500'}`}>
                        {passwordRules.hasSpecial ? <Check className="w-3 h-3 text-emerald-600" /> : <X className="w-3 h-3 text-slate-400" />}
                        Special character (!@#$%^&*)
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <div className="pt-4 flex justify-end gap-2 border-t border-slate-100">
              <Button type="button" variant="outline" onClick={onCancel} disabled={loading}>
                Cancel
              </Button>
              <Button
                type="submit"
                disabled={loading || isSlugReserved || (form.ownerPassword.length > 0 && !isPasswordValid)}
                className="gap-1.5"
              >
                {loading ? (
                  <>
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                    Provisioning Shop...
                  </>
                ) : (
                  <>
                    Complete Onboarding
                    <ArrowRight className="w-3.5 h-3.5" />
                  </>
                )}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </div>
  )
}
