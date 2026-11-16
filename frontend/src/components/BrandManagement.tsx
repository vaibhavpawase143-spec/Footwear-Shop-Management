import { useState, useEffect } from 'react'
import { Plus, Tag, ExternalLink, Power } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { fetchBrands, createBrand, toggleBrandStatus } from '@/api/catalog'
import type { BrandDto, CreateBrandRequest } from '@/types/catalog'

export function BrandManagement() {
  const [brands, setBrands] = useState<BrandDto[]>([])
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  // Modal / Form state
  const [showAddModal, setShowAddModal] = useState<boolean>(false)
  const [name, setName] = useState<string>('')
  const [code, setCode] = useState<string>('')
  const [description, setDescription] = useState<string>('')
  const [website, setWebsite] = useState<string>('')
  const [submitting, setSubmitting] = useState<boolean>(false)

  const loadBrands = async () => {
    setLoading(true)
    setError(null)
    try {
      const data = await fetchBrands(0, 50)
      setBrands(data.content)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load footwear brands')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadBrands()
  }, [])

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!name.trim() || !code.trim()) {
      setError('Brand name and code are required')
      return
    }

    setSubmitting(true)
    setError(null)
    try {
      const payload: CreateBrandRequest = {
        name: name.trim(),
        code: code.trim().toUpperCase(),
        description: description.trim() || undefined,
        website: website.trim() || undefined,
      }
      await createBrand(payload)
      setSuccess(`Brand "${name}" registered successfully`)
      setName('')
      setCode('')
      setDescription('')
      setWebsite('')
      setShowAddModal(false)
      await loadBrands()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to register brand')
    } finally {
      setSubmitting(false)
    }
  }

  const handleToggle = async (id: number) => {
    try {
      await toggleBrandStatus(id)
      await loadBrands()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update brand status')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-slate-900">Footwear Brands</h2>
          <p className="text-sm text-slate-500">Manage shoe manufacturers, labels, and supplier brands</p>
        </div>
        <Button onClick={() => setShowAddModal(true)} className="flex items-center gap-2">
          <Plus className="w-4 h-4" /> Add Brand
        </Button>
      </div>

      {error && (
        <div className="p-3 bg-red-50 text-red-700 border border-red-200 rounded-md text-sm">
          {error}
        </div>
      )}

      {success && (
        <div className="p-3 bg-emerald-50 text-emerald-700 border border-emerald-200 rounded-md text-sm">
          {success}
        </div>
      )}

      {/* Brand Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {brands.map((b) => (
          <Card key={b.id} className="relative hover:shadow-md transition-shadow">
            <CardHeader className="pb-2">
              <div className="flex items-start justify-between">
                <div>
                  <CardTitle className="text-base flex items-center gap-2">
                    <Tag className="w-4 h-4 text-primary" /> {b.name}
                  </CardTitle>
                  <CardDescription className="font-mono text-xs text-slate-400 mt-0.5">
                    CODE: {b.code}
                  </CardDescription>
                </div>
                <Badge variant={b.isActive ? 'default' : 'secondary'}>
                  {b.isActive ? 'Active' : 'Inactive'}
                </Badge>
              </div>
            </CardHeader>
            <CardContent className="pt-2 text-sm text-slate-600">
              <p className="line-clamp-2 min-h-[2.5rem] text-xs">
                {b.description || 'No description provided.'}
              </p>
              <div className="mt-4 pt-3 border-t border-slate-100 flex items-center justify-between">
                {b.website ? (
                  <a
                    href={b.website}
                    target="_blank"
                    rel="noreferrer"
                    className="text-xs text-blue-600 hover:underline flex items-center gap-1"
                  >
                    <ExternalLink className="w-3 h-3" /> Website
                  </a>
                ) : (
                  <span className="text-xs text-slate-400">No URL</span>
                )}
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => handleToggle(b.id)}
                  className="h-7 text-xs flex items-center gap-1"
                >
                  <Power className="w-3 h-3" /> {b.isActive ? 'Deactivate' : 'Activate'}
                </Button>
              </div>
            </CardContent>
          </Card>
        ))}

        {!loading && brands.length === 0 && (
          <div className="col-span-full text-center py-12 bg-slate-50 border border-dashed rounded-lg text-slate-500">
            No footwear brands registered yet. Click &quot;Add Brand&quot; to register Nike, Adidas, Puma, etc.
          </div>
        )}
      </div>

      {/* Add Brand Modal */}
      {showAddModal && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
          <Card className="w-full max-w-md bg-white shadow-2xl">
            <CardHeader>
              <CardTitle className="text-lg">Add New Footwear Brand</CardTitle>
              <CardDescription>Enter brand details for inventory and product classification</CardDescription>
            </CardHeader>
            <form onSubmit={handleCreate}>
              <CardContent className="space-y-4">
                <div>
                  <label className="text-xs font-semibold text-slate-700">Brand Name *</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. Nike, Adidas, Puma"
                    value={name}
                    onChange={(e) => {
                      setName(e.target.value)
                      if (!code) setCode(e.target.value.replace(/\s+/g, '').toUpperCase().slice(0, 10))
                    }}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
                <div>
                  <label className="text-xs font-semibold text-slate-700">Brand Code *</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. NIKE, ADIDAS"
                    value={code}
                    onChange={(e) => setCode(e.target.value.toUpperCase())}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm font-mono uppercase outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
                <div>
                  <label className="text-xs font-semibold text-slate-700">Official Website</label>
                  <input
                    type="url"
                    placeholder="https://..."
                    value={website}
                    onChange={(e) => setWebsite(e.target.value)}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
                <div>
                  <label className="text-xs font-semibold text-slate-700">Description</label>
                  <textarea
                    rows={3}
                    placeholder="Brief description or notes..."
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
              </CardContent>
              <div className="p-4 bg-slate-50 border-t flex justify-end gap-2">
                <Button type="button" variant="outline" onClick={() => setShowAddModal(false)}>
                  Cancel
                </Button>
                <Button type="submit" disabled={submitting}>
                  {submitting ? 'Saving...' : 'Register Brand'}
                </Button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </div>
  )
}

