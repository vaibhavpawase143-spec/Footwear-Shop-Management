import { useState } from 'react'
import { X, ArrowDownRight } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { stockIn } from '@/api/inventory'
import { lookupVariant } from '@/api/catalog'
import type { StockInRequest, InventoryDto } from '@/types/inventory'
import type { ProductVariantDto } from '@/types/catalog'

interface Props {
  initialItem?: InventoryDto | null
  onClose: () => void
  onSuccess: () => void
}

export function StockInModal({ initialItem, onClose, onSuccess }: Props) {
  const [skuQuery, setSkuQuery] = useState(initialItem?.sku || '')
  const [variant, setVariant] = useState<ProductVariantDto | null>(null)
  const [lookupError, setLookupError] = useState<string | null>(null)

  const [quantity, setQuantity] = useState<string>('12')
  const [reason, setReason] = useState<string>('Vendor Delivery / Purchase Order')
  const [referenceNumber, setReferenceNumber] = useState<string>('PO-' + new Date().toISOString().slice(0, 10).replace(/-/g, ''))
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
    const targetVariantId = initialItem?.variantId || variant?.id
    if (!targetVariantId) {
      setError('Please search and select a variant by SKU first')
      return
    }

    const qty = parseInt(quantity, 10)
    if (isNaN(qty) || qty <= 0) {
      setError('Stock in quantity must be at least 1')
      return
    }

    setSaving(true)
    setError(null)
    try {
      const payload: StockInRequest = {
        variantId: targetVariantId,
        quantity: qty,
        reason: reason.trim(),
        referenceNumber: referenceNumber.trim() || undefined,
      }
      await stockIn(payload)
      onSuccess()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to process stock in')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
      <Card className="w-full max-w-lg bg-white shadow-2xl">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div className="flex items-center gap-2">
            <ArrowDownRight className="w-5 h-5 text-emerald-600" />
            <div>
              <CardTitle className="text-base">Stock In (Receive Inventory)</CardTitle>
              <CardDescription className="text-xs">
                Increment physical shoe inventory and create an audit movement record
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

            {/* Target Variant details */}
            {initialItem ? (
              <div className="p-3 bg-slate-50 border rounded-lg text-xs space-y-1">
                <div className="font-bold text-slate-900">{initialItem.productName}</div>
                <div className="text-slate-600 flex flex-wrap gap-x-4 gap-y-1">
                  <span>Article: <b>{initialItem.articleNumber}</b></span>
                  <span>Size: <b>{initialItem.sizeSystemCode} {initialItem.sizeValue}</b></span>
                  <span>Color: <b>{initialItem.color}</b></span>
                  <span>Current Stock: <b className="text-emerald-700">{initialItem.quantity} units</b></span>
                </div>
              </div>
            ) : (
              <div className="space-y-1.5">
                <label className="text-xs font-semibold text-slate-700">Find Footwear Variant by SKU *</label>
                <div className="flex gap-2">
                  <input
                    type="text"
                    placeholder="Enter SKU (e.g. NK-AIR90-BLK-42)"
                    value={skuQuery}
                    onChange={(e) => setSkuQuery(e.target.value)}
                    className="flex-1 px-3 py-1.5 text-xs font-mono uppercase border rounded-md outline-none focus:ring-1 focus:ring-primary"
                  />
                  <Button type="button" size="sm" onClick={() => handleLookup()} className="text-xs">
                    Lookup
                  </Button>
                </div>
                {lookupError && <p className="text-xs text-red-600 mt-1">{lookupError}</p>}
                {variant && (
                  <div className="p-3 bg-slate-50 border rounded-lg text-xs mt-2 space-y-1">
                    <div className="font-bold text-slate-900">{variant.productName}</div>
                    <div className="text-slate-600 flex flex-wrap gap-x-3">
                      <span>Size: <b>{variant.sizeSystemCode} {variant.sizeValue}</b></span>
                      <span>Color: <b>{variant.color}</b></span>
                      <span>SKU: <b className="font-mono">{variant.sku}</b></span>
                    </div>
                  </div>
                )}
              </div>
            )}

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-semibold text-slate-700">Units Received *</label>
                <input
                  type="number"
                  min="1"
                  required
                  value={quantity}
                  onChange={(e) => setQuantity(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">PO / Reference #</label>
                <input
                  type="text"
                  placeholder="e.g. PO-2026-001"
                  value={referenceNumber}
                  onChange={(e) => setReferenceNumber(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">Reason / Shipment Source *</label>
              <input
                type="text"
                required
                placeholder="e.g. Vendor delivery, Warehouse shipment, Supplier PO"
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                className="w-full mt-1 px-3 py-1.5 text-xs border rounded-md outline-none focus:ring-1 focus:ring-primary"
              />
            </div>
          </CardContent>

          <div className="p-3 bg-slate-50 border-t flex justify-end gap-2">
            <Button type="button" variant="outline" size="sm" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" size="sm" disabled={saving || (!initialItem && !variant)}>
              {saving ? 'Processing...' : 'Confirm Stock In'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}

