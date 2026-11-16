import { useState } from 'react'
import { ShoppingBag, ArrowRight, Store } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { onboardTenant } from '@/api/tenant'
import type { TenantOnboardingRequest, AuthResponse } from '@/types'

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
    city: '',
    country: 'USA',
    currency: 'USD',
    ownerUsername: '',
    ownerEmail: '',
    ownerPassword: '',
    ownerFirstName: '',
    ownerLastName: '',
  })

  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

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
      <Card className="max-w-2xl w-full my-8 shadow-2xl border-slate-300">
        <CardHeader>
          <div className="flex items-center gap-2">
            <div className="h-9 w-9 rounded-lg bg-indigo-600 flex items-center justify-center text-white font-bold">
              <ShoppingBag className="w-5 h-5" />
            </div>
            <div>
              <CardTitle className="text-xl">Onboard New Footwear Shop</CardTitle>
              <CardDescription>Register your store and create your Shop Owner root administration account.</CardDescription>
            </div>
          </div>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4 text-xs">
            {error && (
              <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-700 font-medium">
                {error}
              </div>
            )}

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
                    title="Lowercase letters, numbers, and hyphens only"
                    placeholder="e.g. urban-kicks"
                    value={form.subdomain}
                    onChange={(e) => setForm({ ...form, subdomain: e.target.value.toLowerCase().replace(/[^a-z0-9-]/g, '') })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 font-mono text-indigo-700 focus:ring-2 focus:ring-indigo-500"
                  />
                  <span className="text-3xs text-slate-400">Used as unique tenant_id: {form.subdomain || '...'}</span>
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">City</label>
                  <input
                    type="text"
                    placeholder="New York"
                    value={form.city}
                    onChange={(e) => setForm({ ...form, city: e.target.value })}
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

            <div className="space-y-3 pt-2">
              <h4 className="font-bold text-slate-800 text-xs uppercase tracking-wider flex items-center gap-1.5 border-b border-slate-100 pb-1">
                2. Shop Owner Credentials
              </h4>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Owner Username *</label>
                  <input
                    type="text"
                    required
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
                    placeholder="marcus@urbankicks.com"
                    value={form.ownerEmail}
                    onChange={(e) => setForm({ ...form, ownerEmail: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Password * (Min 8 chars)</label>
                  <input
                    type="password"
                    required
                    minLength={8}
                    placeholder="••••••••••••"
                    value={form.ownerPassword}
                    onChange={(e) => setForm({ ...form, ownerPassword: e.target.value })}
                    className="w-full h-9 px-3 rounded-lg border border-slate-300 focus:ring-2 focus:ring-indigo-500"
                  />
                </div>
              </div>
            </div>

            <div className="pt-4 flex justify-end gap-2 border-t border-slate-100">
              <Button type="button" variant="outline" onClick={onCancel} disabled={loading}>
                Cancel
              </Button>
              <Button type="submit" disabled={loading} className="gap-1">
                Complete Onboarding
                <ArrowRight className="w-3.5 h-3.5" />
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </div>
  )
}

