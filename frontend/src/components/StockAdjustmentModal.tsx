import { useState } from 'react'
import { X, SlidersHorizontal } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { adjustStock } from '@/api/inventory'
import type { StockAdjustmentRequest, InventoryDto } from '@/types/inventory'

interface Props {
  item: InventoryDto
  onClose: () => void
  onSuccess: () => void
}

export function StockAdjustmentModal({ item, onClose, onSuccess }: Props) {
  const [adjustmentType, setAdjustmentType] = useState<string>('PHYSICAL_COUNT')
  const [physicalQuantity, setPhysicalQuantity] = useState<string>(item.quantity.toString())
  const [reason, setReason] = useState<string>('Periodic physical stock count')
  const [notes, setNotes] = useState<string>('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const parsedPhysical = parseInt(physicalQuantity, 10)
  const difference = isNaN(parsedPhysical) ? 0 : parsedPhysical - item.quantity

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    if (isNaN(parsedPhysical) || parsedPhysical < 0) {
      setError('Physical counted quantity must be a non-negative number')
      return
    }

    if (!reason.trim()) {
      setError('Adjustment reason is required')
      return
    }

    setSaving(true)
    setError(null)
    try {
      const payload: StockAdjustmentRequest = {
        adjustmentType,
        reason: reason.trim(),
        notes: notes.trim() || undefined,
        items: [
          {
            variantId: item.variantId,
            physicalQuantity: parsedPhysical,
            notes: notes.trim() || undefined,
          },
        ],
      }
      await adjustStock(payload)
      onSuccess()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save stock adjustment')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
      <Card className="w-full max-w-lg bg-white shadow-2xl">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div className="flex items-center gap-2">
            <SlidersHorizontal className="w-5 h-5 text-indigo-600" />
            <div>
              <CardTitle className="text-base">Stock Adjustment &amp; Reconciliation</CardTitle>
              <CardDescription className="text-xs">
                Record physical audit results, damaged stock, or discrepancy adjustments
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
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-semibold text-slate-700">Adjustment Type *</label>
                <select
                  value={adjustmentType}
                  onChange={(e) => {
                    setAdjustmentType(e.target.value)
                    if (e.target.value === 'DAMAGED') {
                      setReason('Damaged stock write-off')
                    } else if (e.target.value === 'MISSING') {
                      setReason('Discrepancy / Missing footwear count')
                    } else {
                      setReason('Periodic physical count audit')
                    }
                  }}
                  className="w-full mt-1 px-3 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
                >
                  <option value="PHYSICAL_COUNT">Physical Count Reconciliation</option>
                  <option value="DAMAGED">Damaged / Defective Stock</option>
                  <option value="MISSING">Missing / Theft Discrepancy</option>
                  <option value="CORRECTION">Manual Correction</option>
                </select>
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700">Physical Counted Stock *</label>
                <input
                  type="number"
                  min="0"
                  required
                  value={physicalQuantity}
                  onChange={(e) => setPhysicalQuantity(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs font-mono border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>
            </div>

            {/* Reconciliation Comparison Box */}
            <div className="p-3 bg-indigo-50/50 border border-indigo-100 rounded-lg grid grid-cols-3 text-center text-xs">
              <div>
                <span className="text-slate-400 block">System Stock</span>
                <span className="text-base font-bold text-slate-800">{item.quantity}</span>
              </div>
              <div>
                <span className="text-slate-400 block">Counted Stock</span>
                <span className="text-base font-bold text-indigo-700">{parsedPhysical || 0}</span>
              </div>
              <div>
                <span className="text-slate-400 block">Variance</span>
                <span
                  className={`text-base font-black ${
                    difference > 0
                      ? 'text-emerald-600'
                      : difference < 0
                      ? 'text-red-600'
                      : 'text-slate-600'
                  }`}
                >
                  {difference > 0 ? `+${difference}` : difference}
                </span>
              </div>
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">Reason for Adjustment *</label>
              <input
                type="text"
                required
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                className="w-full mt-1 px-3 py-1.5 text-xs border rounded-md outline-none focus:ring-1 focus:ring-primary"
              />
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">Notes / Audit Reference</label>
              <textarea
                rows={2}
                placeholder="Optional notes or context..."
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
            <Button type="submit" size="sm" disabled={saving}>
              {saving ? 'Processing...' : 'Apply Stock Adjustment'}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}
