import { useState, useEffect, useCallback } from 'react'
import {
  Boxes,
  PackageCheck,
  AlertTriangle,
  XCircle,
  TrendingUp,
  History,
  ArrowDownRight,
  ArrowUpRight,
  SlidersHorizontal,
  PackagePlus,
  RefreshCw,
  Search
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  fetchInventory,
  fetchLowStock,
  fetchOutOfStock,
  fetchInventorySummary,
  fetchStockMovements
} from '@/api/inventory'
import { OpeningStockModal } from './OpeningStockModal'
import { StockInModal } from './StockInModal'
import { StockOutModal } from './StockOutModal'
import { StockAdjustmentModal } from './StockAdjustmentModal'
import type {
  InventoryDto,
  InventorySummaryDto,
  StockMovementDto
} from '@/types/inventory'

export function InventoryDashboard() {
  const [activeTab, setActiveTab] = useState<'all' | 'low' | 'out' | 'movements'>('all')

  const [summary, setSummary] = useState<InventorySummaryDto | null>(null)
  const [inventoryList, setInventoryList] = useState<InventoryDto[]>([])
  const [lowStockList, setLowStockList] = useState<InventoryDto[]>([])
  const [outOfStockList, setOutOfStockList] = useState<InventoryDto[]>([])
  const [movements, setMovements] = useState<StockMovementDto[]>([])

  const [page, setPage] = useState<number>(0)
  const [totalPages, setTotalPages] = useState<number>(0)
  const [searchQuery, setSearchQuery] = useState<string>('')
  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)

  // Modals
  const [showOpeningModal, setShowOpeningModal] = useState<boolean>(false)
  const [showStockInModal, setShowStockInModal] = useState<boolean>(false)
  const [stockInItem, setStockInItem] = useState<InventoryDto | null>(null)
  const [stockOutItem, setStockOutItem] = useState<InventoryDto | null>(null)
  const [adjustItem, setAdjustItem] = useState<InventoryDto | null>(null)

  const loadData = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const [sum, invData, lowData, outData, movData] = await Promise.all([
        fetchInventorySummary(),
        fetchInventory(page, 20),
        fetchLowStock(),
        fetchOutOfStock(),
        fetchStockMovements(0, 30),
      ])
      setSummary(sum)
      setInventoryList(invData.content)
      setTotalPages(invData.totalPages)
      setLowStockList(lowData)
      setOutOfStockList(outData)
      setMovements(movData.content)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load inventory data')
    } finally {
      setLoading(false)
    }
  }, [page])

  useEffect(() => {
    loadData()
  }, [loadData])

  const filteredInventory = inventoryList.filter((item) => {
    if (!searchQuery.trim()) return true
    const q = searchQuery.toLowerCase()
    return (
      item.productName.toLowerCase().includes(q) ||
      item.articleNumber.toLowerCase().includes(q) ||
      item.sku.toLowerCase().includes(q) ||
      (item.barcode && item.barcode.toLowerCase().includes(q))
    )
  })

  const renderStatusBadge = (status: string) => {
    switch (status) {
      case 'IN_STOCK':
        return <Badge className="bg-emerald-600 text-white">In Stock</Badge>
      case 'LOW_STOCK':
        return <Badge variant="secondary" className="bg-amber-100 text-amber-800">Low Stock</Badge>
      case 'OUT_OF_STOCK':
        return <Badge variant="destructive">Out of Stock</Badge>
      default:
        return <Badge variant="outline">{status}</Badge>
    }
  }

  return (
    <div className="space-y-6">
      {/* Header and Quick Actions */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold tracking-tight text-slate-900">
            Inventory &amp; Stock Management
          </h2>
          <p className="text-sm text-slate-500">
            Size-wise footwear stock balances, receiving, threshold alerts, and audit ledger
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={loadData}
            disabled={loading}
            className="flex items-center gap-1.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </Button>
          <Button
            size="sm"
            variant="outline"
            onClick={() => setShowOpeningModal(true)}
            className="flex items-center gap-1.5"
          >
            <PackagePlus className="w-3.5 h-3.5" /> Opening Stock
          </Button>
          <Button
            size="sm"
            onClick={() => {
              setStockInItem(null)
              setShowStockInModal(true)
            }}
            className="flex items-center gap-1.5 bg-emerald-600 hover:bg-emerald-700"
          >
            <ArrowDownRight className="w-4 h-4" /> Receive Stock In
          </Button>
        </div>
      </div>

      {error && (
        <div className="p-3 bg-red-50 text-red-700 border border-red-200 rounded-md text-sm">
          {error}
        </div>
      )}

      {/* Summary Metrics Cards */}
      {summary && (
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
          <Card className="bg-white border-slate-200">
            <CardContent className="p-3.5">
              <span className="text-xs text-slate-500 font-medium block">Total Stock Units</span>
              <div className="text-2xl font-black text-slate-900 mt-1 flex items-center gap-1.5">
                <Boxes className="w-5 h-5 text-indigo-600" />
                {summary.totalStockUnits.toLocaleString()}
              </div>
            </CardContent>
          </Card>

          <Card className="bg-white border-slate-200">
            <CardContent className="p-3.5">
              <span className="text-xs text-slate-500 font-medium block">Inventory Valuation</span>
              <div className="text-2xl font-black text-emerald-600 mt-1 flex items-center gap-1">
                <TrendingUp className="w-5 h-5 text-emerald-600" />
                ${summary.totalValuation.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
              </div>
            </CardContent>
          </Card>

          <Card className="bg-white border-slate-200">
            <CardContent className="p-3.5">
              <span className="text-xs text-slate-500 font-medium block">Tracked Variants</span>
              <div className="text-2xl font-black text-slate-800 mt-1">
                {summary.totalTrackedVariants}
              </div>
            </CardContent>
          </Card>

          <Card className="bg-white border-slate-200">
            <CardContent className="p-3.5">
              <span className="text-xs text-slate-500 font-medium block">In Stock</span>
              <div className="text-2xl font-black text-emerald-700 mt-1 flex items-center gap-1.5">
                <PackageCheck className="w-5 h-5 text-emerald-600" />
                {summary.inStockCount}
              </div>
            </CardContent>
          </Card>

          <Card className={`border-slate-200 ${summary.lowStockCount > 0 ? 'bg-amber-50/50' : 'bg-white'}`}>
            <CardContent className="p-3.5">
              <span className="text-xs text-slate-500 font-medium block">Low Stock Alerts</span>
              <div className="text-2xl font-black text-amber-600 mt-1 flex items-center gap-1.5">
                <AlertTriangle className="w-5 h-5 text-amber-500" />
                {summary.lowStockCount}
              </div>
            </CardContent>
          </Card>

          <Card className={`border-slate-200 ${summary.outOfStockCount > 0 ? 'bg-red-50/50' : 'bg-white'}`}>
            <CardContent className="p-3.5">
              <span className="text-xs text-slate-500 font-medium block">Out of Stock</span>
              <div className="text-2xl font-black text-red-600 mt-1 flex items-center gap-1.5">
                <XCircle className="w-5 h-5 text-red-500" />
                {summary.outOfStockCount}
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {/* Sub-Tabs Navigation */}
      <div className="flex flex-wrap items-center gap-1.5 p-1 bg-slate-100 rounded-lg border border-slate-200 text-xs font-semibold">
        <button
          onClick={() => setActiveTab('all')}
          className={`px-3 py-1.5 rounded-md transition-all ${
            activeTab === 'all'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          All Footwear Stock ({inventoryList.length})
        </button>

        <button
          onClick={() => setActiveTab('low')}
          className={`flex items-center gap-1 px-3 py-1.5 rounded-md transition-all ${
            activeTab === 'low'
              ? 'bg-white text-amber-700 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          <AlertTriangle className="w-3.5 h-3.5 text-amber-500" />
          Low Stock Alerts ({lowStockList.length})
        </button>

        <button
          onClick={() => setActiveTab('out')}
          className={`flex items-center gap-1 px-3 py-1.5 rounded-md transition-all ${
            activeTab === 'out'
              ? 'bg-white text-red-700 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          <XCircle className="w-3.5 h-3.5 text-red-500" />
          Out of Stock ({outOfStockList.length})
        </button>

        <button
          onClick={() => setActiveTab('movements')}
          className={`flex items-center gap-1 px-3 py-1.5 rounded-md transition-all ${
            activeTab === 'movements'
              ? 'bg-white text-indigo-700 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          <History className="w-3.5 h-3.5 text-indigo-600" />
          Movement Ledger
        </button>
      </div>

      {/* Tab Panel 1: All Footwear Inventory Table */}
      {activeTab === 'all' && (
        <Card className="border-slate-200">
          <CardHeader className="pb-3 border-b flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <CardTitle className="text-base">Size-wise Footwear Inventory</CardTitle>
              <CardDescription className="text-xs">
                Physical quantities tracked by shoe article, size, and color
              </CardDescription>
            </div>
            <div className="relative w-full sm:w-64">
              <Search className="w-4 h-4 text-slate-400 absolute left-2.5 top-2.5" />
              <input
                type="text"
                placeholder="Filter by product, SKU, barcode..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="w-full pl-8 pr-3 py-1.5 text-xs border rounded-md outline-none focus:ring-1 focus:ring-primary"
              />
            </div>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b font-semibold text-slate-600 uppercase tracking-wider">
                    <th className="py-2.5 px-3">SKU</th>
                    <th className="py-2.5 px-3">Product / Article</th>
                    <th className="py-2.5 px-3">Size &amp; Color</th>
                    <th className="py-2.5 px-3">Barcode</th>
                    <th className="py-2.5 px-3 text-right">Selling Price</th>
                    <th className="py-2.5 px-3 text-center">In Stock</th>
                    <th className="py-2.5 px-3 text-center">Status</th>
                    <th className="py-2.5 px-3 text-right">Quick Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 font-mono">
                  {filteredInventory.map((item) => (
                    <tr key={item.id} className="hover:bg-slate-50/70 transition-colors">
                      <td className="py-2.5 px-3 font-bold text-slate-900">{item.sku}</td>
                      <td className="py-2.5 px-3 font-sans">
                        <div className="font-semibold text-slate-800">{item.productName}</div>
                        <div className="text-[11px] text-slate-400 font-mono">{item.articleNumber}</div>
                      </td>
                      <td className="py-2.5 px-3 font-sans">
                        <Badge variant="outline" className="mr-1 text-[10px] font-mono">
                          {item.sizeSystemCode} {item.sizeValue}
                        </Badge>
                        <span className="text-slate-600">{item.color}</span>
                      </td>
                      <td className="py-2.5 px-3 text-slate-500">{item.barcode || '—'}</td>
                      <td className="py-2.5 px-3 text-right font-semibold text-slate-800">
                        ${item.sellingPrice.toFixed(2)}
                      </td>
                      <td className="py-2.5 px-3 text-center">
                        <span className="text-sm font-black text-slate-900">{item.quantity}</span>
                        <span className="text-[10px] text-slate-400 block font-sans">
                          min: {item.lowStockThreshold}
                        </span>
                      </td>
                      <td className="py-2.5 px-3 text-center font-sans">
                        {renderStatusBadge(item.status)}
                      </td>
                      <td className="py-2.5 px-3 text-right font-sans space-x-1">
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => {
                            setStockInItem(item)
                            setShowStockInModal(true)
                          }}
                          className="h-6 text-[10px] px-1.5"
                          title="Stock In"
                        >
                          <ArrowDownRight className="w-3 h-3 text-emerald-600 mr-0.5" /> In
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => setStockOutItem(item)}
                          disabled={item.quantity <= 0}
                          className="h-6 text-[10px] px-1.5"
                          title="Stock Out"
                        >
                          <ArrowUpRight className="w-3 h-3 text-amber-600 mr-0.5" /> Out
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => setAdjustItem(item)}
                          className="h-6 text-[10px] px-1.5"
                          title="Stock Adjustment"
                        >
                          <SlidersHorizontal className="w-3 h-3 text-indigo-600 mr-0.5" /> Adjust
                        </Button>
                      </td>
                    </tr>
                  ))}

                  {filteredInventory.length === 0 && !loading && (
                    <tr>
                      <td colSpan={8} className="py-8 text-center text-slate-400 font-sans">
                        No inventory records established yet. Click &quot;Record Opening Stock&quot; to begin tracking shoe units.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            {totalPages > 1 && (
              <div className="p-2.5 border-t bg-slate-50 flex items-center justify-between text-xs text-slate-600">
                <div>Page {page + 1} of {totalPages}</div>
                <div className="flex gap-1">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(p - 1, 0))}
                    className="h-6 text-xs"
                  >
                    Previous
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={page >= totalPages - 1}
                    onClick={() => setPage((p) => p + 1)}
                    className="h-6 text-xs"
                  >
                    Next
                  </Button>
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}

      {/* Tab Panel 2: Low Stock Alerts */}
      {activeTab === 'low' && (
        <Card className="border-amber-200">
          <CardHeader className="bg-amber-50/50 pb-3 border-b border-amber-100">
            <CardTitle className="text-base text-amber-900 flex items-center gap-2">
              <AlertTriangle className="w-5 h-5 text-amber-600" /> Low Stock Alerts
            </CardTitle>
            <CardDescription className="text-xs text-amber-700">
              Footwear variants whose inventory has fallen below the store threshold
            </CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b font-semibold text-slate-600 uppercase">
                    <th className="py-2.5 px-3">SKU</th>
                    <th className="py-2.5 px-3">Footwear Article</th>
                    <th className="py-2.5 px-3">Size</th>
                    <th className="py-2.5 px-3">Color</th>
                    <th className="py-2.5 px-3 text-center">Remaining Stock</th>
                    <th className="py-2.5 px-3 text-center">Threshold</th>
                    <th className="py-2.5 px-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 font-mono">
                  {lowStockList.map((item) => (
                    <tr key={item.id} className="hover:bg-amber-50/40">
                      <td className="py-2.5 px-3 font-bold text-slate-900">{item.sku}</td>
                      <td className="py-2.5 px-3 font-sans font-semibold text-slate-800">
                        {item.productName}
                      </td>
                      <td className="py-2.5 px-3">
                        {item.sizeSystemCode} {item.sizeValue}
                      </td>
                      <td className="py-2.5 px-3 font-sans">{item.color}</td>
                      <td className="py-2.5 px-3 text-center text-sm font-black text-amber-600">
                        {item.quantity}
                      </td>
                      <td className="py-2.5 px-3 text-center text-slate-500">
                        {item.lowStockThreshold}
                      </td>
                      <td className="py-2.5 px-3 text-right font-sans">
                        <Button
                          size="sm"
                          onClick={() => {
                            setStockInItem(item)
                            setShowStockInModal(true)
                          }}
                          className="h-6 text-[10px] bg-emerald-600 hover:bg-emerald-700"
                        >
                          <ArrowDownRight className="w-3 h-3 mr-1" /> Reorder / Receive
                        </Button>
                      </td>
                    </tr>
                  ))}

                  {lowStockList.length === 0 && (
                    <tr>
                      <td colSpan={7} className="py-8 text-center text-slate-400 font-sans">
                        Great! No footwear items are currently below low stock threshold.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
      )}

      {/* Tab Panel 3: Out of Stock */}
      {activeTab === 'out' && (
        <Card className="border-red-200">
          <CardHeader className="bg-red-50/50 pb-3 border-b border-red-100">
            <CardTitle className="text-base text-red-900 flex items-center gap-2">
              <XCircle className="w-5 h-5 text-red-600" /> Out of Stock Depletions
            </CardTitle>
            <CardDescription className="text-xs text-red-700">
              Footwear sizes with 0 available pairs requiring immediate replenishment
            </CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b font-semibold text-slate-600 uppercase">
                    <th className="py-2.5 px-3">SKU</th>
                    <th className="py-2.5 px-3">Footwear Article</th>
                    <th className="py-2.5 px-3">Size</th>
                    <th className="py-2.5 px-3">Color</th>
                    <th className="py-2.5 px-3 text-right">Selling Price</th>
                    <th className="py-2.5 px-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 font-mono">
                  {outOfStockList.map((item) => (
                    <tr key={item.id} className="hover:bg-red-50/40">
                      <td className="py-2.5 px-3 font-bold text-slate-900">{item.sku}</td>
                      <td className="py-2.5 px-3 font-sans font-semibold text-slate-800">
                        {item.productName}
                      </td>
                      <td className="py-2.5 px-3">
                        {item.sizeSystemCode} {item.sizeValue}
                      </td>
                      <td className="py-2.5 px-3 font-sans">{item.color}</td>
                      <td className="py-2.5 px-3 text-right">${item.sellingPrice.toFixed(2)}</td>
                      <td className="py-2.5 px-3 text-right font-sans">
                        <Button
                          size="sm"
                          onClick={() => {
                            setStockInItem(item)
                            setShowStockInModal(true)
                          }}
                          className="h-6 text-[10px] bg-emerald-600 hover:bg-emerald-700"
                        >
                          <ArrowDownRight className="w-3 h-3 mr-1" /> Restock
                        </Button>
                      </td>
                    </tr>
                  ))}

                  {outOfStockList.length === 0 && (
                    <tr>
                      <td colSpan={6} className="py-8 text-center text-slate-400 font-sans">
                        Excellent! No footwear variants are currently out of stock.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
      )}

      {/* Tab Panel 4: Movement Ledger */}
      {activeTab === 'movements' && (
        <Card className="border-slate-200">
          <CardHeader className="pb-3 border-b">
            <CardTitle className="text-base flex items-center gap-2">
              <History className="w-4 h-4 text-indigo-600" /> Stock Movement Audit Ledger
            </CardTitle>
            <CardDescription className="text-xs">
              Complete chronological audit trail of all inventory increases, transfers, write-offs, and count reconciliations
            </CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b font-semibold text-slate-600 uppercase">
                    <th className="py-2.5 px-3">Date / Time</th>
                    <th className="py-2.5 px-3">Type</th>
                    <th className="py-2.5 px-3">SKU</th>
                    <th className="py-2.5 px-3">Product / Size</th>
                    <th className="py-2.5 px-3 text-center">Change</th>
                    <th className="py-2.5 px-3 text-center">Before / After</th>
                    <th className="py-2.5 px-3">Reason / Ref</th>
                    <th className="py-2.5 px-3 text-right">User</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 font-mono">
                  {movements.map((m) => (
                    <tr key={m.id} className="hover:bg-slate-50/70">
                      <td className="py-2.5 px-3 text-slate-500 font-sans text-[11px]">
                        {new Date(m.createdAt).toLocaleString()}
                      </td>
                      <td className="py-2.5 px-3">
                        <Badge
                          variant="outline"
                          className={`text-[10px] font-mono ${
                            m.movementType.includes('IN') || m.movementType.includes('INCREASE') || m.movementType.includes('OPENING')
                              ? 'border-emerald-300 text-emerald-700 bg-emerald-50'
                              : 'border-amber-300 text-amber-700 bg-amber-50'
                          }`}
                        >
                          {m.movementType}
                        </Badge>
                      </td>
                      <td className="py-2.5 px-3 font-bold text-slate-800">{m.sku}</td>
                      <td className="py-2.5 px-3 font-sans">
                        <span className="font-semibold text-slate-800">{m.productName}</span>{' '}
                        <span className="text-slate-500 font-mono">({m.sizeValue})</span>
                      </td>
                      <td className="py-2.5 px-3 text-center font-bold">
                        {m.balanceAfter >= m.balanceBefore ? (
                          <span className="text-emerald-600">+{m.quantity}</span>
                        ) : (
                          <span className="text-red-600">-{m.quantity}</span>
                        )}
                      </td>
                      <td className="py-2.5 px-3 text-center text-slate-600">
                        {m.balanceBefore} &rarr; <span className="font-bold text-slate-900">{m.balanceAfter}</span>
                      </td>
                      <td className="py-2.5 px-3 font-sans text-slate-600 max-w-xs truncate">
                        <div>{m.reason}</div>
                        {m.referenceNumber && (
                          <div className="text-[10px] text-slate-400 font-mono">{m.referenceNumber}</div>
                        )}
                      </td>
                      <td className="py-2.5 px-3 text-right font-sans text-slate-600 font-medium">
                        {m.performedBy}
                      </td>
                    </tr>
                  ))}

                  {movements.length === 0 && (
                    <tr>
                      <td colSpan={8} className="py-8 text-center text-slate-400 font-sans">
                        No stock movement records logged yet.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
      )}

      {/* Opening Stock Modal */}
      {showOpeningModal && (
        <OpeningStockModal
          onClose={() => setShowOpeningModal(false)}
          onSuccess={() => {
            setShowOpeningModal(false)
            loadData()
          }}
        />
      )}

      {/* Stock In Modal */}
      {showStockInModal && (
        <StockInModal
          initialItem={stockInItem}
          onClose={() => {
            setShowStockInModal(false)
            setStockInItem(null)
          }}
          onSuccess={() => {
            setShowStockInModal(false)
            setStockInItem(null)
            loadData()
          }}
        />
      )}

      {/* Stock Out Modal */}
      {stockOutItem && (
        <StockOutModal
          item={stockOutItem}
          onClose={() => setStockOutItem(null)}
          onSuccess={() => {
            setStockOutItem(null)
            loadData()
          }}
        />
      )}

      {/* Stock Adjustment Modal */}
      {adjustItem && (
        <StockAdjustmentModal
          item={adjustItem}
          onClose={() => setAdjustItem(null)}
          onSuccess={() => {
            setAdjustItem(null)
            loadData()
          }}
        />
      )}
    </div>
  )
}

