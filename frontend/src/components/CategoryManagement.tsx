import { useState, useEffect } from 'react'
import { Plus, FolderTree, ChevronRight, Power } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { fetchCategoryTree, createCategory, toggleCategoryStatus } from '@/api/catalog'
import type { CategoryDto, CreateCategoryRequest } from '@/types/catalog'

export function CategoryManagement() {
  const [categories, setCategories] = useState<CategoryDto[]>([])
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  // Modal State
  const [showModal, setShowModal] = useState<boolean>(false)
  const [name, setName] = useState<string>('')
  const [code, setCode] = useState<string>('')
  const [description, setDescription] = useState<string>('')
  const [parentId, setParentId] = useState<number | undefined>(undefined)
  const [submitting, setSubmitting] = useState<boolean>(false)

  const loadCategories = async () => {
    setLoading(true)
    setError(null)
    try {
      const data = await fetchCategoryTree()
      setCategories(data)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load categories')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadCategories()
  }, [])

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!name.trim() || !code.trim()) {
      setError('Category name and code are required')
      return
    }

    setSubmitting(true)
    setError(null)
    try {
      const payload: CreateCategoryRequest = {
        name: name.trim(),
        code: code.trim().toUpperCase(),
        description: description.trim() || undefined,
        parentId: parentId || undefined,
      }
      await createCategory(payload)
      setSuccess(`Category "${name}" created successfully`)
      setName('')
      setCode('')
      setDescription('')
      setParentId(undefined)
      setShowModal(false)
      await loadCategories()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to create category')
    } finally {
      setSubmitting(false)
    }
  }

  const handleToggle = async (id: number) => {
    try {
      await toggleCategoryStatus(id)
      await loadCategories()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to toggle category status')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-slate-900">Footwear Categories & Subcategories</h2>
          <p className="text-sm text-slate-500">Organize shoes by type (e.g. Sneakers &gt; Running, Boots &gt; Chelsea)</p>
        </div>
        <Button onClick={() => setShowModal(true)} className="flex items-center gap-2">
          <Plus className="w-4 h-4" /> Add Category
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

      {/* Categories Tree View */}
      <div className="space-y-3">
        {categories.map((cat) => (
          <Card key={cat.id} className="border-slate-200 shadow-sm">
            <CardHeader className="py-3 px-4 bg-slate-50/50 flex flex-row items-center justify-between">
              <div className="flex items-center gap-3">
                <FolderTree className="w-5 h-5 text-primary" />
                <div>
                  <span className="font-semibold text-slate-900">{cat.name}</span>
                  <span className="ml-2 font-mono text-xs text-slate-500">({cat.code})</span>
                  {cat.description && (
                    <p className="text-xs text-slate-500 mt-0.5">{cat.description}</p>
                  )}
                </div>
              </div>
              <div className="flex items-center gap-2">
                <Badge variant={cat.isActive ? 'default' : 'secondary'}>
                  {cat.isActive ? 'Active' : 'Inactive'}
                </Badge>
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => {
                    setParentId(cat.id)
                    setShowModal(true)
                  }}
                  className="h-8 text-xs flex items-center gap-1"
                >
                  <Plus className="w-3.5 h-3.5" /> Subcategory
                </Button>
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => handleToggle(cat.id)}
                  className="h-8 text-xs"
                >
                  <Power className="w-3.5 h-3.5 text-slate-500" />
                </Button>
              </div>
            </CardHeader>

            {/* Subcategories */}
            {cat.subcategories && cat.subcategories.length > 0 && (
              <CardContent className="pt-2 pb-3 px-4">
                <div className="pl-6 border-l-2 border-slate-200 space-y-2 mt-1">
                  {cat.subcategories.map((sub) => (
                    <div
                      key={sub.id}
                      className="flex items-center justify-between py-1.5 px-3 bg-slate-50 rounded-md border border-slate-100"
                    >
                      <div className="flex items-center gap-2">
                        <ChevronRight className="w-3.5 h-3.5 text-slate-400" />
                        <span className="text-sm font-medium text-slate-800">{sub.name}</span>
                        <span className="font-mono text-xs text-slate-400">({sub.code})</span>
                      </div>
                      <div className="flex items-center gap-2">
                        <Badge variant={sub.isActive ? 'default' : 'secondary'} className="text-[10px] px-1.5 py-0">
                          {sub.isActive ? 'Active' : 'Inactive'}
                        </Badge>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleToggle(sub.id)}
                          className="h-6 w-6 p-0"
                        >
                          <Power className="w-3 h-3 text-slate-400" />
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              </CardContent>
            )}
          </Card>
        ))}

        {!loading && categories.length === 0 && (
          <div className="text-center py-12 bg-slate-50 border border-dashed rounded-lg text-slate-500">
            No categories created yet. Click &quot;Add Category&quot; to define your footwear catalog tree.
          </div>
        )}
      </div>

      {/* Add Category Modal */}
      {showModal && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
          <Card className="w-full max-w-md bg-white shadow-2xl">
            <CardHeader>
              <CardTitle className="text-lg">
                {parentId ? 'Add Footwear Subcategory' : 'Add Root Category'}
              </CardTitle>
              <CardDescription>
                {parentId
                  ? `Adding a subcategory under: ${categories.find((c) => c.id === parentId)?.name}`
                  : 'Define a primary shoe category'}
              </CardDescription>
            </CardHeader>
            <form onSubmit={handleCreate}>
              <CardContent className="space-y-4">
                <div>
                  <label className="text-xs font-semibold text-slate-700">Category Name *</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. Sneakers, Boots, Running, Loafers"
                    value={name}
                    onChange={(e) => {
                      setName(e.target.value)
                      if (!code) setCode(e.target.value.replace(/\s+/g, '').toUpperCase().slice(0, 10))
                    }}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
                <div>
                  <label className="text-xs font-semibold text-slate-700">Category Code *</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. SNEAKERS, RUNNING"
                    value={code}
                    onChange={(e) => setCode(e.target.value.toUpperCase())}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm font-mono uppercase outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
                {!parentId && (
                  <div>
                    <label className="text-xs font-semibold text-slate-700">Parent Category (Optional)</label>
                    <select
                      value={parentId || ''}
                      onChange={(e) => setParentId(e.target.value ? Number(e.target.value) : undefined)}
                      className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary bg-white"
                    >
                      <option value="">-- None (Root Category) --</option>
                      {categories.map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.name} ({c.code})
                        </option>
                      ))}
                    </select>
                  </div>
                )}
                <div>
                  <label className="text-xs font-semibold text-slate-700">Description</label>
                  <textarea
                    rows={3}
                    placeholder="Brief category details..."
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
                  />
                </div>
              </CardContent>
              <div className="p-4 bg-slate-50 border-t flex justify-end gap-2">
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => {
                    setShowModal(false)
                    setParentId(undefined)
                  }}
                >
                  Cancel
                </Button>
                <Button type="submit" disabled={submitting}>
                  {submitting ? 'Saving...' : 'Save Category'}
                </Button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </div>
  )
}

