import { useState } from 'react'
import { X, PackagePlus } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { setOpeningStock } from '@/api/inventory'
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
    try {
      const v = await lookupVariant({ sku: skuQuery.trim() })
      setVariant(v)
    } catch (err: unknown) {
      setLookupError(err instanceof Error ? err.message : 'Variant not found')
    }
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!variant) {
      setError('Please search and select a footwear variant by SKU first')
      return
    }

    const qty = parseInt(quantity, 10)
    if (isNaN(qty) || qty < 0) {
      setError('Opening quantity must be a non-negative integer')
      return
    }

    setSaving(true)
    setError(null)
    try {
      const payload: OpeningStockRequest = {
        variantId: variant.id,
        quantity: qty,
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
                Establish the initial footwear inventory balance for a variant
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

            {/* Variant Card */}
            {variant && (
              <div className="p-3 bg-slate-50 border rounded-lg text-xs space-y-1">
                <div className="font-bold text-slate-900">{variant.productName}</div>
                <div className="text-slate-600 flex flex-wrap gap-x-4 gap-y-1">
                  <span>Article: <b>{variant.articleNumber}</b></span>
                  <span>Size: <b>{variant.sizeSystemCode} {variant.sizeValue}</b></span>
                  <span>Color: <b>{variant.color}</b></span>
                  <span>SKU: <b className="font-mono text-primary">{variant.sku}</b></span>
                </div>
              </div>
            )}

            {/* Step 2: Quantity and Threshold */}
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-semibold text-slate-700">Opening Stock Units *</label>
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
            <Button type="submit" size="sm" disabled={saving || !variant}>
              {saving ? 'Recording...' : 'Establish Opening Stock'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}

