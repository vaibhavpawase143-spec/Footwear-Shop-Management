import { useState } from 'react'
import { X, SlidersHorizontal, Plus, Trash2 } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { adjustStock } from '@/api/inventory'
import type { StockAdjustmentRequest, InventoryDto } from '@/types/inventory'

interface AdjustmentRow {
  variantId: number
  productName: string
  articleNumber: string
  sizeValue: string
  color: string
  sku: string
  systemQuantity: number
  physicalQuantity: string
  notes?: string
}

interface Props {
  item?: InventoryDto | null
  availableInventory?: InventoryDto[]
  onClose: () => void
  onSuccess: () => void
}

export function StockAdjustmentModal({ item, availableInventory = [], onClose, onSuccess }: Props) {
  const [adjustmentType, setAdjustmentType] = useState<string>('PHYSICAL_COUNT')
  const [reason, setReason] = useState<string>('Periodic physical stock count')
  const [generalNotes, setGeneralNotes] = useState<string>('')
  const [selectedVariantId, setSelectedVariantId] = useState<string>('')

  const [rows, setRows] = useState<AdjustmentRow[]>(() => {
    if (item) {
      return [
        {
          variantId: item.variantId,
          productName: item.productName,
          articleNumber: item.articleNumber,
          sizeValue: `${item.sizeSystemCode} ${item.sizeValue}`,
          color: item.color,
          sku: item.sku,
          systemQuantity: item.quantity,
          physicalQuantity: item.quantity.toString(),
          notes: '',
        },
      ]
    }
    return []
  })

  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleAddVariant = () => {
    if (!selectedVariantId) return

    const varId = parseInt(selectedVariantId, 10)
    if (rows.some((r) => r.variantId === varId)) {
      setError('This footwear variant is already added to the adjustment batch.')
      return
    }

    const inv = availableInventory.find((i) => i.variantId === varId)
    if (!inv) return

    setError(null)
    setRows((prev) => [
      ...prev,
      {
        variantId: inv.variantId,
        productName: inv.productName,
        articleNumber: inv.articleNumber,
        sizeValue: `${inv.sizeSystemCode} ${inv.sizeValue}`,
        color: inv.color,
        sku: inv.sku,
        systemQuantity: inv.quantity,
        physicalQuantity: inv.quantity.toString(),
        notes: '',
      },
    ])
    setSelectedVariantId('')
  }

  const handleRemoveRow = (variantId: number) => {
    setRows((prev) => prev.filter((r) => r.variantId !== variantId))
  }

  const handleUpdateRowQuantity = (variantId: number, val: string) => {
    setRows((prev) =>
      prev.map((r) => (r.variantId === variantId ? { ...r, physicalQuantity: val } : r))
    )
  }

  const handleUpdateRowNotes = (variantId: number, val: string) => {
    setRows((prev) =>
      prev.map((r) => (r.variantId === variantId ? { ...r, notes: val } : r))
    )
  }

  const totalVariance = rows.reduce((acc, row) => {
    const parsed = parseInt(row.physicalQuantity, 10)
    return acc + (isNaN(parsed) ? 0 : parsed - row.systemQuantity)
  }, 0)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    if (rows.length === 0) {
      setError('Please add at least one footwear variant to the adjustment batch.')
      return
    }

    if (!reason.trim()) {
      setError('Adjustment reason is required.')
      return
    }

    // Check duplicate variants
    const idSet = new Set<number>()
    for (const r of rows) {
      if (idSet.has(r.variantId)) {
        setError(`Duplicate variant detected: ${r.sku}`)
        return
      }
      idSet.add(r.variantId)

      const parsed = parseInt(r.physicalQuantity, 10)
      if (isNaN(parsed) || parsed < 0) {
        setError(`Physical counted quantity for ${r.sku} must be a non-negative number.`)
        return
      }
    }

    setSaving(true)
    setError(null)
    try {
      const payload: StockAdjustmentRequest = {
        adjustmentType,
        reason: reason.trim(),
        notes: generalNotes.trim() || undefined,
        items: rows.map((r) => ({
          variantId: r.variantId,
          physicalQuantity: parseInt(r.physicalQuantity, 10),
          notes: r.notes?.trim() || undefined,
        })),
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
      <Card className="w-full max-w-3xl bg-white shadow-2xl max-h-[90vh] flex flex-col">
        <CardHeader className="flex flex-row items-center justify-between pb-3 border-b">
          <div className="flex items-center gap-2">
            <SlidersHorizontal className="w-5 h-5 text-indigo-600" />
            <div>
              <CardTitle className="text-base">Batch Stock Adjustment &amp; Audit Count</CardTitle>
              <CardDescription className="text-xs">
                Reconcile physical stock counts, log damaged pairs, or write off missing inventory
              </CardDescription>
            </div>
          </div>
          <Button variant="ghost" size="sm" onClick={onClose} className="h-8 w-8 p-0">
            <X className="w-4 h-4" />
          </Button>
        </CardHeader>

        <form onSubmit={handleSubmit} className="flex flex-col flex-1 overflow-hidden">
          <CardContent className="p-4 space-y-4 overflow-y-auto flex-1">
            {error && (
              <div className="p-3 bg-red-50 text-red-700 border border-red-200 rounded-md text-xs">
                {error}
              </div>
            )}

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-semibold text-slate-700">Adjustment Type *</label>
                <select
                  value={adjustmentType}
                  onChange={(e) => {
                    setAdjustmentType(e.target.value)
                    if (e.target.value === 'DAMAGED') {
                      setReason('Damaged footwear stock write-off')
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
                <label className="text-xs font-semibold text-slate-700">Adjustment Reason *</label>
                <input
                  type="text"
                  required
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  className="w-full mt-1 px-3 py-1.5 text-xs border rounded-md outline-none focus:ring-1 focus:ring-primary"
                />
              </div>
            </div>

            {/* Variant selector for batch */}
            {availableInventory.length > 0 && (
              <div className="p-3 bg-slate-50 border rounded-lg space-y-2">
                <label className="text-xs font-semibold text-slate-700">Add Footwear Variant to Batch</label>
                <div className="flex gap-2">
                  <select
                    value={selectedVariantId}
                    onChange={(e) => setSelectedVariantId(e.target.value)}
                    className="flex-1 px-3 py-1.5 text-xs border rounded-md bg-white outline-none focus:ring-1 focus:ring-primary"
                  >
                    <option value="">-- Select a footwear variant from inventory --</option>
                    {availableInventory
                      .filter((inv) => !rows.some((r) => r.variantId === inv.variantId))
                      .map((inv) => (
                        <option key={inv.variantId} value={inv.variantId}>
                          {inv.productName} ({inv.sku}) - {inv.sizeSystemCode} {inv.sizeValue} - Stock: {inv.quantity}
                        </option>
                      ))}
                  </select>
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={handleAddVariant}
                    disabled={!selectedVariantId}
                    className="flex items-center gap-1 text-xs"
                  >
                    <Plus className="w-3.5 h-3.5" /> Add
                  </Button>
                </div>
              </div>
            )}

            {/* Line items table */}
            <div className="border rounded-lg overflow-hidden">
              <div className="bg-slate-50 px-3 py-2 border-b flex justify-between items-center text-xs font-bold text-slate-700">
                <span>Adjustment Line Items ({rows.length})</span>
                <span className="font-mono">
                  Batch Net Variance:{' '}
                  <b className={totalVariance > 0 ? 'text-emerald-600' : totalVariance < 0 ? 'text-red-600' : 'text-slate-600'}>
                    {totalVariance > 0 ? `+${totalVariance}` : totalVariance}
                  </b>
                </span>
              </div>
              <div className="overflow-x-auto max-h-60">
                <table className="w-full text-left text-xs border-collapse">
                  <thead>
                    <tr className="bg-slate-100/70 border-b text-slate-600">
                      <th className="py-2 px-3">Variant / SKU</th>
                      <th className="py-2 px-3 text-center">System Stock</th>
                      <th className="py-2 px-3 text-center w-28">Physical Count</th>
                      <th className="py-2 px-3 text-center">Variance</th>
                      <th className="py-2 px-3">Item Note</th>
                      <th className="py-2 px-2 text-center w-10"></th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {rows.map((row) => {
                      const parsed = parseInt(row.physicalQuantity, 10)
                      const diff = isNaN(parsed) ? 0 : parsed - row.systemQuantity
                      return (
                        <tr key={row.variantId} className="hover:bg-slate-50">
                          <td className="py-2 px-3 font-sans">
                            <div className="font-semibold text-slate-800">{row.productName}</div>
                            <div className="text-[11px] text-slate-500 font-mono">
                              {row.sku} | {row.sizeValue} | {row.color}
                            </div>
                          </td>
                          <td className="py-2 px-3 text-center font-bold text-slate-700">
                            {row.systemQuantity}
                          </td>
                          <td className="py-2 px-3 text-center">
                            <input
                              type="number"
                              min="0"
                              required
                              value={row.physicalQuantity}
                              onChange={(e) => handleUpdateRowQuantity(row.variantId, e.target.value)}
                              className="w-20 px-2 py-1 text-xs font-mono font-bold text-center border rounded outline-none focus:ring-1 focus:ring-primary"
                            />
                          </td>
                          <td className="py-2 px-3 text-center font-mono font-bold">
                            <span
                              className={
                                diff > 0 ? 'text-emerald-600' : diff < 0 ? 'text-red-600' : 'text-slate-500'
                              }
                            >
                              {diff > 0 ? `+${diff}` : diff}
                            </span>
                          </td>
                          <td className="py-2 px-3">
                            <input
                              type="text"
                              placeholder="Reason / audit note"
                              value={row.notes || ''}
                              onChange={(e) => handleUpdateRowNotes(row.variantId, e.target.value)}
                              className="w-full px-2 py-1 text-[11px] border rounded outline-none focus:ring-1 focus:ring-primary"
                            />
                          </td>
                          <td className="py-2 px-2 text-center">
                            <Button
                              type="button"
                              variant="ghost"
                              size="sm"
                              onClick={() => handleRemoveRow(row.variantId)}
                              className="h-6 w-6 p-0 text-slate-400 hover:text-red-600"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </Button>
                          </td>
                        </tr>
                      )
                    })}
                    {rows.length === 0 && (
                      <tr>
                        <td colSpan={6} className="py-6 text-center text-slate-400 text-xs">
                          No footwear variants added to batch yet. Use selector above.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">General Batch Notes / Audit Reference</label>
              <textarea
                rows={2}
                placeholder="Optional notes or audit context..."
                value={generalNotes}
                onChange={(e) => setGeneralNotes(e.target.value)}
                className="w-full mt-1 px-3 py-1.5 text-xs border rounded-md outline-none focus:ring-1 focus:ring-primary"
              />
            </div>
          </CardContent>

          <div className="p-3 bg-slate-50 border-t flex justify-end gap-2">
            <Button type="button" variant="outline" size="sm" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" size="sm" disabled={saving || rows.length === 0}>
              {saving ? 'Processing...' : `Apply Batch Adjustment (${rows.length} items)`}
            </Button>
          </div>
        </form>
      </Card>
    </div>
  )
}
