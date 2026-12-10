import { useState, useEffect } from 'react'
import { Plus, Trash2, X, Sparkles, Archive, RotateCcw } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  fetchVariantsForProduct,
  addVariant,
  deleteVariant,
  archiveVariant,
  reactivateVariant,
  fetchSizeSystems,
  fetchSizesForSystem
} from '@/api/catalog'
import type {
  ProductDto,
  ProductVariantDto,
  CreateVariantRequest,
  FootwearSizeSystemDto,
  FootwearSizeDto
} from '@/types/catalog'

interface Props {
  product: ProductDto
  onClose: () => void
  onVariantsUpdated: () => void
}

export function VariantManagementModal({ product, onClose, onVariantsUpdated }: Props) {
  const [variants, setVariants] = useState<ProductVariantDto[]>([])
  const [sizeSystems, setSizeSystems] = useState<FootwearSizeSystemDto[]>([])
  const [availableSizes, setAvailableSizes] = useState<FootwearSizeDto[]>([])

  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  // Form Fields
  const [selectedSystemId, setSelectedSystemId] = useState<number>(1)
  const [sizeValue, setSizeValue] = useState<string>('42')
  const [color, setColor] = useState<string>('Black')
  const [sku, setSku] = useState<string>('')
  const [barcode, setBarcode] = useState<string>('')
  const [sellingPrice, setSellingPrice] = useState<string>('99.99')
  const [mrp, setMrp] = useState<string>('120.00')
  const [saving, setSaving] = useState<boolean>(false)

  const loadVariants = async () => {
    try {
      const data = await fetchVariantsForProduct(product.id)
      setVariants(data)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load product variants')
    }
  }

  useEffect(() => {
    loadVariants()
    fetchSizeSystems().then((systems) => {
      setSizeSystems(systems)
      if (systems.length > 0) {
        setSelectedSystemId(systems[0].id)
      }
    })
  }, [product.id])

  useEffect(() => {
    const sys = sizeSystems.find((s) => s.id === selectedSystemId)
    if (sys) {
      fetchSizesForSystem(sys.code).then((sizes) => {
        setAvailableSizes(sizes)
        if (sizes.length > 0 && !sizes.some((s) => s.sizeValue === sizeValue)) {
          setSizeValue(sizes[0].sizeValue)
        }
      })
    }
  }, [selectedSystemId, sizeSystems])

  const autoGenerateSku = () => {
    const cleanArt = product.articleNumber.replace(/\s+/g, '').toUpperCase()
    const cleanColor = color.replace(/\s+/g, '').toUpperCase().slice(0, 4)
    const cleanSize = sizeValue.replace('.', '_')
    setSku(`${cleanArt}-${cleanColor}-${cleanSize}`)
  }

  const handleAddVariant = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)

    const sp = parseFloat(sellingPrice)
    const m = parseFloat(mrp)

    if (isNaN(sp) || sp < 0) {
      setError('Selling price must be a valid non-negative number')
      return
    }
    if (isNaN(m) || m < sp) {
      setError(`MRP ($${m}) cannot be less than selling price ($${sp})`)
      return
    }
    if (!sku.trim()) {
      setError('SKU is required')
      return
    }

    setSaving(true)
    try {
      const payload: CreateVariantRequest = {
        sizeSystemId: selectedSystemId,
        sizeValue: sizeValue.trim(),
        color: color.trim(),
        sku: sku.trim().toUpperCase(),
        barcode: barcode.trim() || undefined,
        sellingPrice: sp,
        mrp: m,
        status: 'ACTIVE',
      }

      await addVariant(product.id, payload)
      setSuccess(`Variant SKU ${sku} added successfully`)
      setSku('')
      setBarcode('')
      await loadVariants()
      onVariantsUpdated()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to create variant')
    } finally {
      setSaving(false)
    }
  }

  const handleDeleteVariant = async (id: number) => {
    if (!confirm('Are you sure you want to delete this variant?')) return
    try {
      await deleteVariant(id)
      await loadVariants()
      onVariantsUpdated()
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Failed to delete variant'
      if (msg.includes('historical business records') || msg.includes('archive')) {
        if (confirm(`${msg}\n\nWould you like to archive this variant instead?`)) {
          try {
            await archiveVariant(id)
            await loadVariants()
            onVariantsUpdated()
            return
          } catch (archiveErr) {
            setError(archiveErr instanceof Error ? archiveErr.message : 'Failed to archive variant')
          }
        }
      }
      setError(msg)
    }
  }

  const handleArchiveVariant = async (id: number) => {
    if (!confirm('Are you sure you want to archive this variant? Archived variants will no longer be available for new sales.')) return
    try {
      await archiveVariant(id)
      await loadVariants()
      onVariantsUpdated()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to archive variant')
    }
  }

  const handleReactivateVariant = async (id: number) => {
    try {
      await reactivateVariant(id)
      await loadVariants()
      onVariantsUpdated()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to reactivate variant')
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
      <Card className="w-full max-w-4xl bg-white shadow-2xl max-h-[90vh] flex flex-col">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div>
            <div className="flex items-center gap-2">
              <CardTitle className="text-lg">{product.name}</CardTitle>
              <Badge variant="outline" className="font-mono text-xs">
                {product.articleNumber}
              </Badge>
              {product.brandName && (
                <Badge variant="secondary" className="text-xs">
                  {product.brandName}
                </Badge>
              )}
            </div>
            <CardDescription className="text-xs mt-0.5">
              Manage size scales, colors, tenant-unique SKUs, and barcodes
            </CardDescription>
          </div>
          <Button variant="ghost" size="sm" onClick={onClose} className="h-8 w-8 p-0">
            <X className="w-4 h-4" />
          </Button>
        </CardHeader>

        <div className="p-4 overflow-y-auto space-y-6 flex-1">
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

          {/* Add Variant Form */}
          <form onSubmit={handleAddVariant} className="p-4 bg-slate-50 border rounded-lg space-y-3">
            <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
              <Plus className="w-3.5 h-3.5" /> Add Footwear Variant
            </h4>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div>
                <label className="text-[11px] font-semibold text-slate-600">Size System</label>
                <select
                  value={selectedSystemId}
                  onChange={(e) => setSelectedSystemId(Number(e.target.value))}
                  className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs bg-white outline-none focus:ring-1 focus:ring-primary"
                >
                  {sizeSystems.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.code} ({s.name})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="text-[11px] font-semibold text-slate-600">Size Value *</label>
                {availableSizes.length > 0 ? (
                  <select
                    value={sizeValue}
                    onChange={(e) => setSizeValue(e.target.value)}
                    className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs bg-white font-mono outline-none focus:ring-1 focus:ring-primary"
                  >
                    {availableSizes.map((sz) => (
                      <option key={sz.id} value={sz.sizeValue}>
                        {sz.sizeValue} ({sz.gender})
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    type="text"
                    required
                    placeholder="e.g. 42"
                    value={sizeValue}
                    onChange={(e) => setSizeValue(e.target.value)}
                    className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs bg-white font-mono outline-none focus:ring-1 focus:ring-primary"
                  />
                )}
              </div>

              <div>
                <label className="text-[11px] font-semibold text-slate-600">Color *</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Triple Black, Red/White"
                  value={color}
                  onChange={(e) => setColor(e.target.value)}
                  className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs bg-white outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <div className="flex items-center justify-between">
                  <label className="text-[11px] font-semibold text-slate-600">SKU *</label>
                  <button
                    type="button"
                    onClick={autoGenerateSku}
                    className="text-[10px] text-primary hover:underline flex items-center gap-0.5"
                  >
                    <Sparkles className="w-2.5 h-2.5" /> Auto
                  </button>
                </div>
                <input
                  type="text"
                  required
                  placeholder="e.g. NK-AM90-BLK-42"
                  value={sku}
                  onChange={(e) => setSku(e.target.value.toUpperCase())}
                  className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs font-mono uppercase bg-white outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-[11px] font-semibold text-slate-600">Barcode (EAN/UPC)</label>
                <input
                  type="text"
                  placeholder="Optional barcode..."
                  value={barcode}
                  onChange={(e) => setBarcode(e.target.value)}
                  className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs font-mono bg-white outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-[11px] font-semibold text-slate-600">Selling Price ($) *</label>
                <input
                  type="number"
                  step="0.01"
                  required
                  value={sellingPrice}
                  onChange={(e) => setSellingPrice(e.target.value)}
                  className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs bg-white font-mono outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-[11px] font-semibold text-slate-600">MRP ($) *</label>
                <input
                  type="number"
                  step="0.01"
                  required
                  value={mrp}
                  onChange={(e) => setMrp(e.target.value)}
                  className="w-full mt-1 px-2.5 py-1.5 border rounded-md text-xs bg-white font-mono outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div className="flex items-end">
                <Button type="submit" disabled={saving} className="w-full h-8 text-xs">
                  {saving ? 'Adding...' : 'Save Variant'}
                </Button>
              </div>
            </div>
          </form>

          {/* Variants Table */}
          <div>
            <div className="flex items-center justify-between mb-2">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider">
                Existing Variants ({variants.length})
              </h4>
            </div>

            <div className="border rounded-lg overflow-hidden">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b font-semibold text-slate-600">
                    <th className="py-2 px-3">System / Size</th>
                    <th className="py-2 px-3">Color</th>
                    <th className="py-2 px-3">SKU</th>
                    <th className="py-2 px-3">Barcode</th>
                    <th className="py-2 px-3">Selling Price</th>
                    <th className="py-2 px-3">MRP</th>
                    <th className="py-2 px-3">Status</th>
                    <th className="py-2 px-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 font-mono">
                  {variants.map((v) => (
                    <tr key={v.id} className="hover:bg-slate-50/70">
                      <td className="py-2 px-3 font-semibold text-slate-900">
                        <Badge variant="outline" className="text-[10px] mr-1">
                          {v.sizeSystemCode}
                        </Badge>
                        {v.sizeValue}
                      </td>
                      <td className="py-2 px-3 font-sans text-slate-700">{v.color}</td>
                      <td className="py-2 px-3 font-bold text-slate-900">{v.sku}</td>
                      <td className="py-2 px-3 text-slate-500">{v.barcode || '—'}</td>
                      <td className="py-2 px-3 font-semibold text-emerald-600">
                        ${v.sellingPrice.toFixed(2)}
                      </td>
                      <td className="py-2 px-3 text-slate-400 line-through">
                        ${v.mrp.toFixed(2)}
                      </td>
                      <td className="py-2 px-3">
                        <Badge variant={v.status === 'ACTIVE' ? 'default' : 'secondary'} className="text-[10px]">
                          {v.status}
                        </Badge>
                      </td>
                      <td className="py-2 px-3 text-right font-sans space-x-1">
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleDeleteVariant(v.id)}
                          className="h-6 w-6 p-0 text-red-500 hover:text-red-700 hover:bg-red-50"
                          title="Delete variant"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </Button>
                        {v.status === 'ARCHIVED' ? (
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => handleReactivateVariant(v.id)}
                            className="h-6 w-6 p-0 text-emerald-600 hover:text-emerald-800 hover:bg-emerald-50"
                            title="Reactivate variant"
                          >
                            <RotateCcw className="w-3.5 h-3.5" />
                          </Button>
                        ) : (
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => handleArchiveVariant(v.id)}
                            className="h-6 w-6 p-0 text-amber-600 hover:text-amber-800 hover:bg-amber-50"
                            title="Archive variant"
                          >
                            <Archive className="w-3.5 h-3.5" />
                          </Button>
                        )}
                      </td>
                    </tr>
                  ))}

                  {variants.length === 0 && (
                    <tr>
                      <td colSpan={8} className="py-6 text-center text-slate-400 font-sans">
                        No variants registered yet for this shoe model.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        <div className="p-3 bg-slate-50 border-t flex justify-end">
          <Button variant="outline" onClick={onClose} size="sm">
            Close
          </Button>
        </div>
      </Card>
    </div>
  )
}
