import { useState } from 'react'
import { X, PackagePlus, AlertCircle, Calculator } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { setOpeningStock, fetchProductInventory } from '@/api/inventory'
import { lookupVariant } from '@/api/catalog'
import type { OpeningStockRequest } from '@/types/inventory'
import type { ProductVariantDto } from '@/types/catalog'

interface Props {
  onClose: () => void
  onSuccess: () => void
}

export function OpeningStockModal({ onClose, onSuccess }: Props) {
  const [skuQuery, setSkuQuery] = useState('')
  const [variant, setVariant] = useState<ProductVariantDto | null>(null)
  const [existingStock, setExistingStock] = useState<number>(0)
  const [lookupError, setLookupError] = useState<string | null>(null)

  const [quantity, setQuantity] = useState<string>('10')
  const [threshold, setThreshold] = useState<string>('')
  const [notes, setNotes] = useState<string>('Initial stock opening entry')

  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleLookup = async (e?: React.FormEvent) => {
    if (e) e.preventDefault()
    if (!skuQuery.trim()) return

    setLookupError(null)
    setVariant(null)
    setExistingStock(0)
    try {
      const v = await lookupVariant({ sku: skuQuery.trim() })
      setVariant(v)

      // Query current on-hand inventory for this variant
      try {
        const invList = await fetchProductInventory(v.productId)
        const matched = invList.find((item) => item.variantId === v.id)
        if (matched) {
          setExistingStock(matched.quantity)
        }
      } catch {
        // If no prior inventory exists, default is 0
        setExistingStock(0)
      }
    } catch (err: unknown) {
      setLookupError(err instanceof Error ? err.message : 'Variant not found')
    }
  }

  const parsedQty = parseInt(quantity, 10)
  const isQtyValid = !isNaN(parsedQty) && parsedQty >= 0
  const additionalQty = isQtyValid ? parsedQty : 0
  const expectedFinalStock = existingStock + additionalQty

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!variant) {
      setError('Please search and select a footwear variant by SKU first')
      return
    }

    if (!isQtyValid) {
      setError('Opening quantity must be a non-negative integer')
      return
    }

    setSaving(true)
    setError(null)
    try {
      const payload: OpeningStockRequest = {
        variantId: variant.id,
        quantity: parsedQty,
        lowStockThreshold: threshold ? parseInt(threshold, 10) : undefined,
        notes: notes.trim() || undefined,
      }
      await setOpeningStock(payload)
      onSuccess()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to record opening stock')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
      <Card className="w-full max-w-lg bg-white shadow-2xl">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div className="flex items-center gap-2">
            <PackagePlus className="w-5 h-5 text-primary" />
            <div>
              <CardTitle className="text-base">Record Opening Stock</CardTitle>
              <CardDescription className="text-xs">
                Establish or adjust initial footwear inventory baseline for a variant
              </CardDescription>
            </div>
          </div>
          <Button variant="ghost" size="sm" onClick={onClose} className="h-8 w-8 p-0">
            <X className="w-4 h-4" />
          </Button>
        </CardHeader>

        <form onSubmit={handleSubmit}>
          <CardContent className="p-4 space-y-4">
            {error && (
              <div className="p-3 bg-red-50 text-red-700 border border-red-200 rounded-md text-xs">
                {error}
              </div>
            )}

            {/* Step 1: Lookup Variant by SKU */}
            <div className="space-y-1.5">
              <label className="text-xs font-semibold text-slate-700">Find Footwear Variant by SKU *</label>
              <div className="flex gap-2">
                <input
                  type="text"
                  placeholder="Enter exact SKU (e.g. NK-AIR90-BLK-42)"
                  value={skuQuery}
                  onChange={(e) => setSkuQuery(e.target.value)}
                  className="flex-1 px-3 py-1.5 text-xs font-mono uppercase border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
                <Button type="button" size="sm" onClick={() => handleLookup()} className="text-xs">
                  Lookup
                </Button>
              </div>
              {lookupError && <p className="text-xs text-red-600 mt-1">{lookupError}</p>}
            </div>

            {/* Variant Details & Existing Stock Badge */}
            {variant && (
              <div className="p-3 bg-slate-50 border rounded-lg text-xs space-y-2">
                <div className="flex justify-between items-start">
                  <div>
                    <div className="font-bold text-slate-900">{variant.productName}</div>
                    <div className="text-slate-600 flex flex-wrap gap-x-4 gap-y-1 mt-0.5">
                      <span>Article: <b>{variant.articleNumber}</b></span>
                      <span>Size: <b>{variant.sizeSystemCode} {variant.sizeValue}</b></span>
                      <span>Color: <b>{variant.color}</b></span>
                      <span>SKU: <b className="font-mono text-primary">{variant.sku}</b></span>
                    </div>
                  </div>
                  <div className="text-right">
                    <span className="text-[10px] text-slate-500 uppercase font-semibold block">On-Hand Stock</span>
                    <span className="text-sm font-black text-slate-800 font-mono">{existingStock} units</span>
                  </div>
                </div>
              </div>
            )}

            {/* Step 2: Quantity and Threshold */}
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-semibold text-slate-700">Additional Opening Stock *</label>
                <input
                  type="number"
                  min="0"
                  required
                  value={quantity}
                  onChange={(e) => setQuantity(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Low Stock Alert Threshold</label>
                <input
                  type="number"
                  min="1"
                  placeholder="Default (from shop settings)"
                  value={threshold}
                  onChange={(e) => setThreshold(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>
            </div>

            {/* Calculation Preview & Clear Advisory Box */}
            {variant && (
              <div className="p-3 bg-slate-50 border border-slate-200 rounded-lg space-y-2.5">
                <div className="flex items-center gap-1.5 text-xs font-bold text-slate-800">
                  <Calculator className="w-3.5 h-3.5 text-indigo-600" />
                  <span>Stock Calculation Preview</span>
                </div>

                <div className="grid grid-cols-3 gap-2 text-center text-xs">
                  <div className="bg-white p-2 rounded border border-slate-200">
                    <span className="text-slate-400 block text-[10px] font-sans">Existing Stock</span>
                    <span className="text-sm font-bold text-slate-800 font-mono">{existingStock}</span>
                  </div>
                  <div className="bg-white p-2 rounded border border-indigo-200">
                    <span className="text-slate-400 block text-[10px] font-sans">+ Opening Added</span>
                    <span className="text-sm font-bold text-indigo-700 font-mono">+{additionalQty}</span>
                  </div>
                  <div className="bg-white p-2 rounded border border-emerald-200">
                    <span className="text-slate-400 block text-[10px] font-sans">= Expected Final</span>
                    <span className="text-sm font-black text-emerald-600 font-mono">{expectedFinalStock}</span>
                  </div>
                </div>

                <div className="flex items-start gap-2 p-2 bg-amber-50 border border-amber-200 rounded text-[11px] text-amber-800">
                  <AlertCircle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                  <div>
                    <b>Advisory:</b> The quantity entered here will be added to the existing stock balance. It will not replace the current quantity.
                  </div>
                </div>
              </div>
            )}

            <div>
              <label className="text-xs font-semibold text-slate-700">Opening Notes / Reference</label>
              <input
                type="text"
                placeholder="e.g. Migration from old register, store opening"
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                className="w-full mt-1 px-3 py-1.5 text-xs border rounded-md outline-none focus:ring-1 focus:ring-primary"
              />
            </div>
          </CardContent>

          <div className="p-3 bg-slate-50 border-t flex justify-end gap-2">
            <Button type="button" variant="outline" size="sm" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" size="sm" disabled={saving || !variant || !isQtyValid}>
              {saving ? 'Recording...' : 'Establish Opening Stock'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}
