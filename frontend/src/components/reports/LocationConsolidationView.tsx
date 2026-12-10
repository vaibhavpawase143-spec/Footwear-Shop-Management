import { useState, useEffect } from 'react'
import { Warehouse, ArrowRightLeft, RefreshCw, Loader2, CheckCircle2, Truck, XCircle, Plus, FileSpreadsheet, FileText } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  getLocationConsolidation,
  getStockTransfers,
  getStockTransferSummary,
  createLocation,
  createStockTransfer,
  dispatchStockTransfer,
  receiveStockTransfer,
  cancelStockTransfer,
  exportLocationConsolidationExcel,
  exportLocationConsolidationPdf,
  exportStockTransfersExcel,
  exportStockTransfersPdf,
  searchVariantsForTransfer
} from '@/api/reports'
import type { LocationConsolidationDto, StockTransferDto, StockTransferSummaryDto } from '@/types/enterprise'
import { formatCurrency, downloadReportBlob } from './reportDateUtils'

interface LocationConsolidationViewProps {
  startDate?: string
  endDate?: string
  lang?: 'en' | 'mr'
}

export function LocationConsolidationView({ startDate, endDate, lang = 'en' }: LocationConsolidationViewProps) {
  const [selectedLocationId, setSelectedLocationId] = useState<number | undefined>(undefined)
  const [data, setData] = useState<LocationConsolidationDto | null>(null)
  const [transfers, setTransfers] = useState<StockTransferDto[]>([])
  const [transferSummary, setTransferSummary] = useState<StockTransferSummaryDto | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  // New Location form state
  const [showNewLoc, setShowNewLoc] = useState(false)
  const [locCode, setLocCode] = useState('')
  const [locName, setLocName] = useState('')
  const [locType, setLocType] = useState<'STORE' | 'WAREHOUSE'>('STORE')
  const [locCity, setLocCity] = useState('')

  // New Stock Transfer form state
  const [showNewTransfer, setShowNewTransfer] = useState(false)
  const [srcLocId, setSrcLocId] = useState<number | ''>('')
  const [dstLocId, setDstLocId] = useState<number | ''>('')
  const [trfVariantId, setTrfVariantId] = useState('')
  const [variantQuery, setVariantQuery] = useState('')
  const [variantOptions, setVariantOptions] = useState<{ id: number; sku: string; productName: string; sizeValue: string; color: string }[]>([])
  const [trfQty, setTrfQty] = useState('1')
  const [trfNotes, setTrfNotes] = useState('')

  const loadAll = async (locId: number | undefined = selectedLocationId) => {
    setLoading(true)
    setError(null)
    try {
      const [consolidation, transferList, trfSummary] = await Promise.all([
        getLocationConsolidation({ startDate, endDate, locationId: locId }),
        getStockTransfers().catch(() => []),
        typeof getStockTransferSummary === 'function'
          ? Promise.resolve(getStockTransferSummary(locId)).catch(() => null)
          : Promise.resolve(null)
      ])
      setData(consolidation)
      setTransfers(transferList || [])
      setTransferSummary(trfSummary)
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load store & warehouse consolidation')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadAll(selectedLocationId)
  }, [startDate, endDate, selectedLocationId])

  const handleVariantSearch = async (query: string) => {
    setVariantQuery(query)
    if (!query.trim()) {
      setVariantOptions([])
      return
    }
    try {
      if (typeof searchVariantsForTransfer === 'function') {
        const res = await searchVariantsForTransfer(query.trim())
        setVariantOptions(res || [])
      }
    } catch {
      setVariantOptions([])
    }
  }

  const handleAction = async (id: number, action: 'dispatch' | 'receive' | 'cancel') => {
    try {
      if (action === 'dispatch') await dispatchStockTransfer(id)
      else if (action === 'receive') await receiveStockTransfer(id)
      else await cancelStockTransfer(id)
      await loadAll(selectedLocationId)
    } catch (err: any) {
      setError(err?.response?.data?.message || `Failed to ${action} transfer`)
    }
  }

  const handleCreateLocation = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!locCode.trim() || !locName.trim()) return
    try {
      await createLocation({
        code: locCode.trim(),
        name: locName.trim(),
        locationType: locType,
        city: locCity.trim() || undefined
      })
      setLocCode('')
      setLocName('')
      setLocCity('')
      setShowNewLoc(false)
      await loadAll(selectedLocationId)
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to create location')
    }
  }

  const handleCreateTransfer = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!srcLocId || !dstLocId || !trfVariantId) return
    try {
      await createStockTransfer({
        sourceLocationId: Number(srcLocId),
        destinationLocationId: Number(dstLocId),
        notes: trfNotes.trim() || undefined,
        items: [{ variantId: Number(trfVariantId), quantity: Math.max(1, Number(trfQty) || 1) }]
      })
      setTrfVariantId('')
      setVariantQuery('')
      setVariantOptions([])
      setTrfQty('1')
      setTrfNotes('')
      setShowNewTransfer(false)
      await loadAll(selectedLocationId)
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to create stock transfer')
    }
  }

  const handleExport = async (format: 'excel' | 'pdf') => {
    try {
      const blob = format === 'excel'
        ? await exportLocationConsolidationExcel({ startDate, endDate, locationId: selectedLocationId })
        : await exportLocationConsolidationPdf({ startDate, endDate, locationId: selectedLocationId })
      downloadReportBlob(blob, `location_consolidation.${format === 'excel' ? 'xlsx' : 'pdf'}`)
    } catch (err: any) {
      setError(err?.response?.data?.message || `Failed to export ${format.toUpperCase()}`)
    }
  }

  const handleExportTransfers = async (format: 'excel' | 'pdf') => {
    try {
      const blob = format === 'excel'
        ? await exportStockTransfersExcel(selectedLocationId)
        : await exportStockTransfersPdf(selectedLocationId)
      downloadReportBlob(blob, `stock_transfers.${format === 'excel' ? 'xlsx' : 'pdf'}`)
    } catch (err: any) {
      setError(err?.response?.data?.message || `Failed to export transfers ${format.toUpperCase()}`)
    }
  }

  return (
    <div className="space-y-6">
      <Card className="border-indigo-200 shadow-xs">
        <CardHeader className="pb-3">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <CardTitle className="text-lg font-bold flex items-center gap-2 text-slate-900">
                <Warehouse className="w-5 h-5 text-indigo-600" />
                {lang === 'en'
                  ? 'Multi-Store & Warehouse Consolidation (Option B — V29)'
                  : 'बहु-शाखा व गोदाम एकत्रित विश्लेषण (V29)'}
              </CardTitle>
              <CardDescription className="text-xs mt-1">
                {lang === 'en'
                  ? 'Physical Stock Conservation = Location Stock + In-Transit Transfers (Zero Revenue Inflation).'
                  : 'भौतिक साठा संवर्धन = शाखा साठा + ट्रान्सफरमधील साठा.'}
              </CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <select
                aria-label="Filter location"
                value={selectedLocationId ?? ''}
                onChange={e => setSelectedLocationId(e.target.value ? Number(e.target.value) : undefined)}
                className="h-8 rounded-md border border-slate-300 bg-white px-2.5 text-xs"
              >
                <option value="">{lang === 'en' ? 'All Locations' : 'सर्व शाखा'}</option>
                {(data?.locations || []).map(loc => (
                  <option key={loc.locationId} value={loc.locationId}>
                    {loc.name} ({loc.locationType})
                  </option>
                ))}
              </select>
              <Button size="sm" variant="outline" onClick={() => setShowNewLoc(v => !v)} className="gap-1">
                <Plus className="w-3.5 h-3.5" />
                {lang === 'en' ? 'New Location' : 'नवीन शाखा'}
              </Button>
              <Button size="sm" variant="outline" onClick={() => handleExport('excel')} disabled={loading} className="gap-1">
                <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-600" />
                Excel
              </Button>
              <Button size="sm" variant="outline" onClick={() => handleExport('pdf')} disabled={loading} className="gap-1">
                <FileText className="w-3.5 h-3.5 text-rose-600" />
                PDF
              </Button>
              <Button size="sm" variant="outline" onClick={() => loadAll(selectedLocationId)} disabled={loading} className="gap-1.5">
                {loading ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
                {lang === 'en' ? 'Refresh' : 'रीफ्रेश'}
              </Button>
            </div>
          </div>
        </CardHeader>

        <CardContent className="space-y-4">
          {showNewLoc && (
            <form onSubmit={handleCreateLocation} className="p-3 rounded-lg border bg-slate-50 grid grid-cols-1 sm:grid-cols-5 gap-2 text-xs">
              <input
                placeholder="Code (e.g. WH01)"
                value={locCode}
                onChange={e => setLocCode(e.target.value)}
                required
                className="h-8 rounded border px-2 bg-white"
              />
              <input
                placeholder="Location Name"
                value={locName}
                onChange={e => setLocName(e.target.value)}
                required
                className="h-8 rounded border px-2 bg-white"
              />
              <select value={locType} onChange={e => setLocType(e.target.value as any)} className="h-8 rounded border px-2 bg-white">
                <option value="STORE">STORE</option>
                <option value="WAREHOUSE">WAREHOUSE</option>
              </select>
              <input
                placeholder="City (optional)"
                value={locCity}
                onChange={e => setLocCity(e.target.value)}
                className="h-8 rounded border px-2 bg-white"
              />
              <Button type="submit" size="sm" className="h-8">Save Location</Button>
            </form>
          )}

          {error && (
            <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800">{error}</div>
          )}

          {data && (
            <>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <div className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Conserved Tenant Stock' : 'एकूण सुरक्षित साठा'}
                  </div>
                  <div className="text-xl font-bold text-slate-900 mt-1">
                    {data.totalConservedTenantStockUnits} units
                  </div>
                  <div className="text-[11px] text-slate-500">
                    {data.totalLocationStockUnits} on-hand + {data.totalInTransitUnits} in-transit
                  </div>
                </div>
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <div className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Net Billing' : 'निव्वळ विक्री'}
                  </div>
                  <div className="text-xl font-bold text-emerald-700 mt-1">{formatCurrency(data.totalNetBilling)}</div>
                  <div className="text-[11px] text-slate-500">{data.totalInvoices} invoices</div>
                </div>
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <div className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Returns Refunded' : 'परतावा रक्कम'}
                  </div>
                  <div className="text-xl font-bold text-amber-700 mt-1">{formatCurrency(data.totalReturnsRefund)}</div>
                </div>
                <div className="p-3.5 rounded-xl border bg-slate-50">
                  <div className="text-[11px] font-semibold text-slate-500 uppercase">
                    {lang === 'en' ? 'Stock Retail Valuation' : 'साठा मूल्य'}
                  </div>
                  <div className="text-xl font-bold text-indigo-700 mt-1">{formatCurrency(data.totalStockRetailValuation)}</div>
                </div>
              </div>

              <div className="overflow-x-auto border rounded-xl">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-100 text-slate-700 uppercase text-[11px]">
                    <tr>
                      <th className="p-3">Location</th>
                      <th className="p-3">Type</th>
                      <th className="p-3 text-right">Invoices</th>
                      <th className="p-3 text-right">Net Billing</th>
                      <th className="p-3 text-right">Returns</th>
                      <th className="p-3 text-right">On-Hand</th>
                      <th className="p-3 text-right">In-Transit Out</th>
                      <th className="p-3 text-right">In-Transit In</th>
                      <th className="p-3 text-right">Valuation</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y">
                    {data.locations.map(loc => (
                      <tr key={loc.locationId} className="hover:bg-slate-50">
                        <td className="p-3 font-semibold text-slate-900">
                          {loc.name} <span className="text-slate-400 font-mono">({loc.code})</span>
                        </td>
                        <td className="p-3">
                          <Badge variant="outline" className="text-[10px]">{loc.locationType}</Badge>
                        </td>
                        <td className="p-3 text-right">{loc.invoiceCount}</td>
                        <td className="p-3 text-right font-medium">{formatCurrency(loc.netBilling)}</td>
                        <td className="p-3 text-right text-amber-700">{formatCurrency(loc.returnsRefund)}</td>
                        <td className="p-3 text-right font-bold">{loc.stockUnits}</td>
                        <td className="p-3 text-right text-slate-600">{loc.inTransitOutUnits}</td>
                        <td className="p-3 text-right text-slate-600">{loc.inTransitInUnits}</td>
                        <td className="p-3 text-right">{formatCurrency(loc.stockRetailValuation)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </CardContent>
      </Card>

      {/* Inter-Location Stock Transfers */}
      <Card>
        <CardHeader className="pb-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <CardTitle className="text-sm font-bold flex items-center gap-2 text-slate-800">
              <ArrowRightLeft className="w-4 h-4 text-blue-600" />
              {lang === 'en' ? 'Inter-Location Stock Transfers' : 'शाखा व गोदाम स्टॉक ट्रान्सफर'}
            </CardTitle>
            <div className="flex items-center gap-2">
              <Button size="sm" variant="outline" onClick={() => handleExportTransfers('excel')} className="h-7 text-xs gap-1">
                <FileSpreadsheet className="w-3 h-3 text-emerald-600" />
                Transfers Excel
              </Button>
              <Button size="sm" variant="outline" onClick={() => handleExportTransfers('pdf')} className="h-7 text-xs gap-1">
                <FileText className="w-3 h-3 text-rose-600" />
                Transfers PDF
              </Button>
              <Button size="sm" variant="outline" onClick={() => setShowNewTransfer(v => !v)} className="h-7 text-xs gap-1">
                <Plus className="w-3 h-3" />
                {lang === 'en' ? 'New Transfer' : 'नवीन ट्रान्सफर'}
              </Button>
            </div>
          </div>
        </CardHeader>
        <CardContent className="space-y-3">
          {transferSummary && (
            <div className="grid grid-cols-2 md:grid-cols-4 gap-2 text-xs" data-testid="transfer-summary-kpis">
              <div className="p-2.5 rounded-lg border bg-slate-50">
                <span className="text-slate-500">Pending:</span> <strong>{transferSummary.pendingCount}</strong> ({transferSummary.pendingUnits}u)
              </div>
              <div className="p-2.5 rounded-lg border bg-amber-50">
                <span className="text-amber-800">In-Transit:</span> <strong>{transferSummary.inTransitCount}</strong> ({transferSummary.inTransitUnits}u)
              </div>
              <div className="p-2.5 rounded-lg border bg-emerald-50">
                <span className="text-emerald-800">Received:</span> <strong>{transferSummary.receivedCount}</strong> ({transferSummary.receivedUnits}u)
              </div>
              <div className="p-2.5 rounded-lg border bg-slate-50">
                <span className="text-slate-500">Cancelled:</span> <strong>{transferSummary.cancelledCount}</strong>
              </div>
            </div>
          )}

          {showNewTransfer && (
            <form onSubmit={handleCreateTransfer} className="p-3 rounded-lg border bg-slate-50 space-y-2 text-xs">
              <div className="grid grid-cols-1 sm:grid-cols-6 gap-2">
                <select value={srcLocId} onChange={e => setSrcLocId(Number(e.target.value))} required className="h-8 rounded border px-2 bg-white">
                  <option value="">Source Location</option>
                  {(data?.locations || []).map(l => (
                    <option key={l.locationId} value={l.locationId}>{l.name}</option>
                  ))}
                </select>
                <select value={dstLocId} onChange={e => setDstLocId(Number(e.target.value))} required className="h-8 rounded border px-2 bg-white">
                  <option value="">Destination Location</option>
                  {(data?.locations || []).map(l => (
                    <option key={l.locationId} value={l.locationId}>{l.name}</option>
                  ))}
                </select>
                <input
                  placeholder="Search SKU / Product..."
                  value={variantQuery}
                  onChange={e => handleVariantSearch(e.target.value)}
                  className="h-8 rounded border px-2 bg-white"
                />
                <input
                  type="number"
                  placeholder="Variant ID"
                  value={trfVariantId}
                  onChange={e => setTrfVariantId(e.target.value)}
                  required
                  className="h-8 rounded border px-2 bg-white"
                />
                <input
                  type="number"
                  min={1}
                  placeholder="Qty"
                  value={trfQty}
                  onChange={e => setTrfQty(e.target.value)}
                  required
                  className="h-8 rounded border px-2 bg-white"
                />
                <Button type="submit" size="sm" className="h-8">Create Transfer</Button>
              </div>
              {variantOptions.length > 0 && (
                <div className="flex flex-wrap gap-1.5">
                  {variantOptions.slice(0, 6).map(v => (
                    <button
                      key={v.id}
                      type="button"
                      onClick={() => {
                        setTrfVariantId(String(v.id))
                        setVariantQuery(`${v.sku} - ${v.productName}`)
                        setVariantOptions([])
                      }}
                      className="px-2 py-1 rounded border bg-white hover:bg-blue-50 text-[11px]"
                    >
                      {v.sku} • {v.productName} ({v.sizeValue}, {v.color})
                    </button>
                  ))}
                </div>
              )}
              <input
                placeholder="Notes (optional)"
                value={trfNotes}
                onChange={e => setTrfNotes(e.target.value)}
                className="h-8 w-full rounded border px-2 bg-white"
              />
            </form>
          )}

          {transfers.length === 0 ? (
            <div className="text-xs text-slate-500 py-4 text-center">
              {lang === 'en' ? 'No stock transfers recorded yet.' : 'अद्याप कोणतेही स्टॉक ट्रान्सफर नाहीत.'}
            </div>
          ) : (
            <div className="space-y-2">
              {transfers.map(tr => (
                <div key={tr.id} className="p-3 rounded-lg border flex flex-wrap items-center justify-between gap-3 text-xs">
                  <div>
                    <div className="font-semibold text-slate-900">
                      {tr.transferNumber}: {tr.sourceLocationName} → {tr.destinationLocationName}
                    </div>
                    <div className="text-slate-500">
                      {tr.items.reduce((s, i) => s + i.quantity, 0)} units across {tr.items.length} SKU(s) • Created by {tr.createdBy}
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <Badge variant="outline">{tr.status}</Badge>
                    {tr.status === 'PENDING' && (
                      <Button size="sm" variant="outline" onClick={() => handleAction(tr.id, 'dispatch')} className="h-7 text-xs gap-1">
                        <Truck className="w-3 h-3" /> Dispatch
                      </Button>
                    )}
                    {tr.status === 'IN_TRANSIT' && (
                      <>
                        <Button size="sm" variant="outline" onClick={() => handleAction(tr.id, 'receive')} className="h-7 text-xs gap-1 text-emerald-700">
                          <CheckCircle2 className="w-3 h-3" /> Receive
                        </Button>
                        <Button size="sm" variant="outline" onClick={() => handleAction(tr.id, 'cancel')} className="h-7 text-xs gap-1 text-rose-700">
                          <XCircle className="w-3 h-3" /> Cancel
                        </Button>
                      </>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
