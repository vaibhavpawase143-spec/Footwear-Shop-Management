import { useState, useEffect, useCallback } from 'react'
import {
  Plus,
  Search,
  Layers,
  Edit2,
  Trash2,
  RefreshCw,
  Archive,
  RotateCcw
} from 'lucide-react'
import { Card, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  searchProducts,
  deleteProduct,
  archiveProduct,
  reactivateProduct,
  fetchActiveBrands,
  fetchCategoryTree
} from '@/api/catalog'
import { ProductFormModal } from './ProductFormModal'
import { VariantManagementModal } from './VariantManagementModal'
import type {
  ProductDto,
  ProductFilterCriteria,
  BrandDto,
  CategoryDto
} from '@/types/catalog'

export function ProductList() {
  const [products, setProducts] = useState<ProductDto[]>([])
  const [totalElements, setTotalElements] = useState<number>(0)
  const [page, setPage] = useState<number>(0)
  const [totalPages, setTotalPages] = useState<number>(0)
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)

  // Filters
  const [keyword, setKeyword] = useState<string>('')
  const [brandId, setBrandId] = useState<number | undefined>(undefined)
  const [categoryId, setCategoryId] = useState<number | undefined>(undefined)
  const [gender, setGender] = useState<string>('')
  const [status, setStatus] = useState<string>('')

  // Filter options
  const [brands, setBrands] = useState<BrandDto[]>([])
  const [categories, setCategories] = useState<CategoryDto[]>([])

  // Modals
  const [showProductModal, setShowProductModal] = useState<boolean>(false)
  const [editingProduct, setEditingProduct] = useState<ProductDto | null>(null)
  const [variantProduct, setVariantProduct] = useState<ProductDto | null>(null)

  const loadProducts = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const criteria: ProductFilterCriteria = {
        keyword: keyword.trim() || undefined,
        brandId: brandId || undefined,
        categoryId: categoryId || undefined,
        gender: gender || undefined,
        status: status || undefined,
      }
      const data = await searchProducts(criteria, page, 15)
      setProducts(data.content)
      setTotalElements(data.totalElements)
      setTotalPages(data.totalPages)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to search footwear products')
    } finally {
      setLoading(false)
    }
  }, [keyword, brandId, categoryId, gender, status, page])

  useEffect(() => {
    loadProducts()
  }, [loadProducts])

  useEffect(() => {
    Promise.all([fetchActiveBrands(), fetchCategoryTree()]).then(([bData, cData]) => {
      setBrands(bData)
      setCategories(cData)
    })
  }, [])

  const handleDelete = async (id: number) => {
    if (!confirm('Are you sure you want to delete this product and all its variants?')) return
    try {
      await deleteProduct(id)
      await loadProducts()
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Failed to delete product'
      if (msg.includes('historical business records') || msg.includes('archive')) {
        if (confirm(`${msg}\n\nWould you like to archive this product instead?`)) {
          try {
            await archiveProduct(id)
            await loadProducts()
            return
          } catch (archiveErr) {
            setError(archiveErr instanceof Error ? archiveErr.message : 'Failed to archive product')
          }
        }
      }
      setError(msg)
    }
  }

  const handleArchive = async (id: number) => {
    if (!confirm('Are you sure you want to archive this product? Archived products will no longer be available for new sales.')) return
    try {
      await archiveProduct(id)
      await loadProducts()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to archive product')
    }
  }

  const handleReactivate = async (id: number) => {
    try {
      await reactivateProduct(id)
      await loadProducts()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to reactivate product')
    }
  }

  const renderStatusBadge = (s: string) => {
    switch (s) {
      case 'ACTIVE':
        return <Badge className="bg-emerald-600">Active</Badge>
      case 'DRAFT':
        return <Badge variant="secondary" className="bg-amber-100 text-amber-800">Draft</Badge>
      case 'ARCHIVED':
        return <Badge variant="outline" className="text-slate-400">Archived</Badge>
      default:
        return <Badge variant="secondary">{s}</Badge>
    }
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-slate-900">Footwear Products &amp; Articles</h2>
          <p className="text-sm text-slate-500">
            Total of {totalElements} footwear models registered across brands and categories
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={() => loadProducts()}
            disabled={loading}
            className="flex items-center gap-1"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </Button>
          <Button
            onClick={() => {
              setEditingProduct(null)
              setShowProductModal(true)
            }}
            className="flex items-center gap-2"
          >
            <Plus className="w-4 h-4" /> Add Footwear Article
          </Button>
        </div>
      </div>

      {error && (
        <div className="p-3 bg-red-50 text-red-700 border border-red-200 rounded-md text-sm">
          {error}
        </div>
      )}

      {/* Filter Bar */}
      <Card className="bg-slate-50 border-slate-200">
        <CardContent className="p-3">
          <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-5 gap-2.5">
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-2.5 top-2.5" />
              <input
                type="text"
                placeholder="Search name, article #, brand..."
                value={keyword}
                onChange={(e) => {
                  setKeyword(e.target.value)
                  setPage(0)
                }}
                className="w-full pl-8 pr-3 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
              />
            </div>

            <div>
              <select
                value={brandId || ''}
                onChange={(e) => {
                  setBrandId(e.target.value ? Number(e.target.value) : undefined)
                  setPage(0)
                }}
                className="w-full px-2.5 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
              >
                <option value="">All Brands</option>
                {brands.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <select
                value={categoryId || ''}
                onChange={(e) => {
                  setCategoryId(e.target.value ? Number(e.target.value) : undefined)
                  setPage(0)
                }}
                className="w-full px-2.5 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
              >
                <option value="">All Categories</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <select
                value={gender}
                onChange={(e) => {
                  setGender(e.target.value)
                  setPage(0)
                }}
                className="w-full px-2.5 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
              >
                <option value="">All Genders</option>
                <option value="MEN">Men</option>
                <option value="WOMEN">Women</option>
                <option value="UNISEX">Unisex</option>
                <option value="KIDS">Kids</option>
              </select>
            </div>

            <div>
              <select
                value={status}
                onChange={(e) => {
                  setStatus(e.target.value)
                  setPage(0)
                }}
                className="w-full px-2.5 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
              >
                <option value="">All Statuses</option>
                <option value="ACTIVE">Active</option>
                <option value="DRAFT">Draft</option>
                <option value="ARCHIVED">Archived</option>
              </select>
            </div>
          </div>
        </CardContent>
      </Card>

      {/* Products Table */}
      <Card className="border-slate-200">
        <CardContent className="p-0">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs border-collapse">
              <thead>
                <tr className="bg-slate-50 border-b font-semibold text-slate-600 uppercase tracking-wider">
                  <th className="py-3 px-4">Article #</th>
                  <th className="py-3 px-4">Footwear Name</th>
                  <th className="py-3 px-4">Brand</th>
                  <th className="py-3 px-4">Category</th>
                  <th className="py-3 px-4">Gender</th>
                  <th className="py-3 px-4 text-center">Variants</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {products.map((p) => (
                  <tr key={p.id} className="hover:bg-slate-50/70 transition-colors">
                    <td className="py-3 px-4 font-mono font-bold text-slate-900">
                      {p.articleNumber}
                    </td>
                    <td className="py-3 px-4">
                      <div className="font-semibold text-slate-900 text-sm">{p.name}</div>
                      {p.description && (
                        <div className="text-[11px] text-slate-400 line-clamp-1">{p.description}</div>
                      )}
                    </td>
                    <td className="py-3 px-4">
                      <Badge variant="secondary" className="text-xs">
                        {p.brandName || '—'}
                      </Badge>
                    </td>
                    <td className="py-3 px-4 text-slate-600">
                      <span>{p.categoryName}</span>
                      {p.subcategoryName && (
                        <span className="text-slate-400"> &gt; {p.subcategoryName}</span>
                      )}
                    </td>
                    <td className="py-3 px-4">
                      <span className="text-[11px] font-medium text-slate-700 bg-slate-100 px-2 py-0.5 rounded">
                        {p.gender}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-center">
                      <button
                        onClick={() => setVariantProduct(p)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[11px] font-bold bg-primary/10 text-primary hover:bg-primary/20 transition-colors"
                      >
                        <Layers className="w-3 h-3" /> {p.variantCount} {p.variantCount === 1 ? 'Variant' : 'Variants'}
                      </button>
                    </td>
                    <td className="py-3 px-4">{renderStatusBadge(p.status)}</td>
                    <td className="py-3 px-4 text-right space-x-1">
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => setVariantProduct(p)}
                        className="h-7 text-xs px-2"
                        title="Manage variants"
                      >
                        Variants
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => {
                          setEditingProduct(p)
                          setShowProductModal(true)
                        }}
                        className="h-7 w-7 p-0"
                      >
                        <Edit2 className="w-3.5 h-3.5 text-slate-600" />
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => handleDelete(p.id)}
                        className="h-7 w-7 p-0 text-red-500 hover:text-red-700 hover:bg-red-50"
                        title="Delete product"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </Button>
                      {p.status === 'ARCHIVED' ? (
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleReactivate(p.id)}
                          className="h-7 w-7 p-0 text-emerald-600 hover:text-emerald-800 hover:bg-emerald-50"
                          title="Reactivate product"
                        >
                          <RotateCcw className="w-3.5 h-3.5" />
                        </Button>
                      ) : (
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleArchive(p.id)}
                          className="h-7 w-7 p-0 text-amber-600 hover:text-amber-800 hover:bg-amber-50"
                          title="Archive product"
                        >
                          <Archive className="w-3.5 h-3.5" />
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}

                {!loading && products.length === 0 && (
                  <tr>
                    <td colSpan={8} className="py-12 text-center text-slate-400">
                      No footwear products match the selected criteria.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          {/* Pagination */}
          {totalPages > 1 && (
            <div className="p-3 border-t bg-slate-50 flex items-center justify-between text-xs text-slate-600">
              <div>
                Page {page + 1} of {totalPages}
              </div>
              <div className="flex items-center gap-1">
                <Button
                  size="sm"
                  variant="outline"
                  disabled={page === 0}
                  onClick={() => setPage((prev) => Math.max(prev - 1, 0))}
                  className="h-7 text-xs"
                >
                  Previous
                </Button>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={page >= totalPages - 1}
                  onClick={() => setPage((prev) => prev + 1)}
                  className="h-7 text-xs"
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </CardContent>
      </Card>

      {/* Add / Edit Product Modal */}
      {showProductModal && (
        <ProductFormModal
          product={editingProduct}
          onClose={() => setShowProductModal(false)}
          onSuccess={() => {
            setShowProductModal(false)
            loadProducts()
          }}
        />
      )}

      {/* Variant Management Modal */}
      {variantProduct && (
        <VariantManagementModal
          product={variantProduct}
          onClose={() => setVariantProduct(null)}
          onVariantsUpdated={loadProducts}
        />
      )}
    </div>
  )
}
