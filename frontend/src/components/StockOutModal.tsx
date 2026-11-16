import { useState } from 'react'
import { X, ArrowUpRight } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { stockOut } from '@/api/inventory'
import type { StockOutRequest, InventoryDto } from '@/types/inventory'

interface Props {
  item: InventoryDto
  onClose: () => void
  onSuccess: () => void
}

export function StockOutModal({ item, onClose, onSuccess }: Props) {
  const [quantity, setQuantity] = useState<string>('1')
  const [reason, setReason] = useState<string>('Transfer to secondary store branch')
  const [referenceNumber, setReferenceNumber] = useState<string>('TR-' + new Date().toISOString().slice(0, 10).replace(/-/g, ''))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    const qty = parseInt(quantity, 10)
    if (isNaN(qty) || qty <= 0) {
      setError('Quantity must be at least 1')
      return
    }

    if (qty > item.quantity) {
      setError(`Cannot stock out ${qty} units. Only ${item.quantity} units are available in stock.`)
      return
    }

    setSaving(true)
    setError(null)
    try {
      const payload: StockOutRequest = {
        variantId: item.variantId,
        quantity: qty,
        reason: reason.trim(),
        referenceNumber: referenceNumber.trim() || undefined,
      }
      await stockOut(payload)
      onSuccess()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to process stock out')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
      <Card className="w-full max-w-lg bg-white shadow-2xl">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div className="flex items-center gap-2">
            <ArrowUpRight className="w-5 h-5 text-amber-600" />
            <div>
              <CardTitle className="text-base">Stock Out / Removal</CardTitle>
              <CardDescription className="text-xs">
                Remove units for branch transfer, display, or return to vendor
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
            <div className="p-3 bg-slate-50 border rounded-lg text-xs space-y-1">
              <div className="font-bold text-slate-900">{item.productName}</div>
              <div className="text-slate-600 flex flex-wrap gap-x-4 gap-y-1">
                <span>Article: <b>{item.articleNumber}</b></span>
                <span>Size: <b>{item.sizeSystemCode} {item.sizeValue}</b></span>
                <span>Color: <b>{item.color}</b></span>
                <span>SKU: <b className="font-mono">{item.sku}</b></span>
              </div>
              <div className="mt-2 pt-2 border-t flex items-center justify-between text-xs">
                <span className="text-slate-500">Currently Available:</span>
                <span className="font-bold text-slate-900 text-sm">{item.quantity} units</span>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-semibold text-slate-700">Units to Remove *</label>
                <input
                  type="number"
                  min="1"
                  max={item.quantity}
                  required
                  value={quantity}
                  onChange={(e) => setQuantity(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Transfer / Doc Ref #</label>
                <input
                  type="text"
                  placeholder="e.g. TR-2026-001"
                  value={referenceNumber}
                  onChange={(e) => setReferenceNumber(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">Reason for Removal *</label>
              <input
                type="text"
                required
                placeholder="e.g. Branch transfer, Supplier return, Display unit"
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
            <Button type="submit" size="sm" disabled={saving || item.quantity <= 0}>
              {saving ? 'Processing...' : 'Confirm Stock Out'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}

