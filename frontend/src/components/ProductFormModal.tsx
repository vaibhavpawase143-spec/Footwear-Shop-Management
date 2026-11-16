import { useState, useEffect } from 'react'
import { X } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import {
  createProduct,
  updateProduct,
  fetchActiveBrands,
  fetchCategoryTree
} from '@/api/catalog'
import type {
  ProductDto,
  CreateProductRequest,
  UpdateProductRequest,
  BrandDto,
  CategoryDto
} from '@/types/catalog'

interface Props {
  product?: ProductDto | null
  onClose: () => void
  onSuccess: () => void
}

export function ProductFormModal({ product, onClose, onSuccess }: Props) {
  const isEditing = Boolean(product)

  const [brands, setBrands] = useState<BrandDto[]>([])
  const [categories, setCategories] = useState<CategoryDto[]>([])

  // Form Fields
  const [name, setName] = useState<string>(product?.name || '')
  const [articleNumber, setArticleNumber] = useState<string>(product?.articleNumber || '')
  const [brandId, setBrandId] = useState<number>(product?.brandId || 0)
  const [categoryId, setCategoryId] = useState<number>(product?.categoryId || 0)
  const [subcategoryId, setSubcategoryId] = useState<number | undefined>(product?.subcategoryId)
  const [gender, setGender] = useState<string>(product?.gender || 'UNISEX')
  const [description, setDescription] = useState<string>(product?.description || '')
  const [status, setStatus] = useState<string>(product?.status || 'ACTIVE')

  const [saving, setSaving] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    Promise.all([fetchActiveBrands(), fetchCategoryTree()]).then(([bData, cData]) => {
      setBrands(bData)
      setCategories(cData)
      if (!isEditing) {
        if (bData.length > 0) setBrandId(bData[0].id)
        if (cData.length > 0) setCategoryId(cData[0].id)
      }
    })
  }, [isEditing])

  // Get available subcategories for current category
  const selectedCat = categories.find((c) => c.id === categoryId)
  const subcategories = selectedCat?.subcategories || []

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!name.trim() || !articleNumber.trim()) {
      setError('Product name and article number are required')
      return
    }
    if (!brandId || !categoryId) {
      setError('Please select a valid Brand and Category')
      return
    }

    setSaving(true)
    setError(null)
    try {
      if (isEditing && product) {
        const payload: UpdateProductRequest = {
          name: name.trim(),
          articleNumber: articleNumber.trim().toUpperCase(),
          brandId,
          categoryId,
          subcategoryId: subcategoryId || undefined,
          gender,
          description: description.trim() || undefined,
          status,
        }
        await updateProduct(product.id, payload)
      } else {
        const payload: CreateProductRequest = {
          name: name.trim(),
          articleNumber: articleNumber.trim().toUpperCase(),
          brandId,
          categoryId,
          subcategoryId: subcategoryId || undefined,
          gender,
          description: description.trim() || undefined,
          status,
        }
        await createProduct(payload)
      }
      onSuccess()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save product')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
      <Card className="w-full max-w-xl bg-white shadow-2xl">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div>
            <CardTitle className="text-lg">
              {isEditing ? 'Edit Footwear Article' : 'Create Footwear Article'}
            </CardTitle>
            <CardDescription className="text-xs">
              Define footwear product details, brand, category hierarchy, and target audience
            </CardDescription>
          </div>
          <Button variant="ghost" size="sm" onClick={onClose} className="h-8 w-8 p-0">
            <X className="w-4 h-4" />
          </Button>
        </CardHeader>

        <form onSubmit={handleSubmit}>
          <CardContent className="p-4 space-y-4 max-h-[75vh] overflow-y-auto">
            {error && (
              <div className="p-3 bg-red-50 text-red-700 border border-red-200 rounded-md text-xs">
                {error}
              </div>
            )}

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="text-xs font-semibold text-slate-700">Product Name *</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Air Max 90, Ultraboost"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Article Number (Model Code) *</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. NK-AM90-2026"
                  value={articleNumber}
                  onChange={(e) => setArticleNumber(e.target.value.toUpperCase())}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm font-mono uppercase outline-none focus:ring-2 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Brand *</label>
                <select
                  value={brandId}
                  onChange={(e) => setBrandId(Number(e.target.value))}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm bg-white outline-none focus:ring-2 focus:ring-primary"
                >
                  {brands.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.name} ({b.code})
                    </option>
                  ))}
                  {brands.length === 0 && <option value={0}>No brands registered</option>}
                </select>
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Target Audience / Gender *</label>
                <select
                  value={gender}
                  onChange={(e) => setGender(e.target.value)}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm bg-white outline-none focus:ring-2 focus:ring-primary"
                >
                  <option value="UNISEX">Unisex</option>
                  <option value="MEN">Men</option>
                  <option value="WOMEN">Women</option>
                  <option value="KIDS">Kids</option>
                </select>
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Primary Category *</label>
                <select
                  value={categoryId}
                  onChange={(e) => {
                    const cid = Number(e.target.value)
                    setCategoryId(cid)
                    setSubcategoryId(undefined)
                  }}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm bg-white outline-none focus:ring-2 focus:ring-primary"
                >
                  {categories.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name} ({c.code})
                    </option>
                  ))}
                  {categories.length === 0 && <option value={0}>No categories created</option>}
                </select>
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Subcategory (Optional)</label>
                <select
                  value={subcategoryId || ''}
                  onChange={(e) => setSubcategoryId(e.target.value ? Number(e.target.value) : undefined)}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm bg-white outline-none focus:ring-2 focus:ring-primary"
                >
                  <option value="">-- None --</option>
                  {subcategories.map((sub) => (
                    <option key={sub.id} value={sub.id}>
                      {sub.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Status</label>
                <select
                  value={status}
                  onChange={(e) => setStatus(e.target.value)}
                  className="w-full mt-1 px-3 py-2 border rounded-md text-sm bg-white outline-none focus:ring-2 focus:ring-primary"
                >
                  <option value="ACTIVE">Active</option>
                  <option value="DRAFT">Draft</option>
                  <option value="ARCHIVED">Archived</option>
                </select>
              </div>
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">Description</label>
              <textarea
                rows={3}
                placeholder="Product design details, material composition, technology (e.g. cushioning, leather)..."
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                className="w-full mt-1 px-3 py-2 border rounded-md text-sm outline-none focus:ring-2 focus:ring-primary"
              />
            </div>
          </CardContent>

          <div className="p-4 bg-slate-50 border-t flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? 'Saving...' : isEditing ? 'Update Product' : 'Create Product'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}

