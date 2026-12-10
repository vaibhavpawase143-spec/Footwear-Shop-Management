import React, { useState, useEffect, useCallback } from 'react'
import {
  Truck,
  ClipboardCheck,
  PackageCheck,
  Plus,
  RefreshCw,
  CheckCircle2,
  XCircle,
  Search,
  FileDown,
  Printer,
  RotateCcw
} from 'lucide-react'
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  getSuppliers,
  createSupplier,
  updateSupplier,
  deactivateSupplier,
  getPurchaseOrders,
  createPurchaseOrder,
  submitPurchaseOrder,
  cancelPurchaseOrder,
  getGrns,
  receiveGrn,
  downloadPurchaseOrderPdf,
  downloadGrnPdf,
  downloadGrnLabelsPdf,
  downloadGrnLabelsZpl,
  getSupplierLedger,
  recordSupplierPayment,
  getPurchaseReturns,
  createPurchaseReturn
} from '@/api/purchase'
import { getLocations, searchVariantsForTransfer } from '@/api/reports'
import type { SupplierDto, PurchaseOrderDto, GrnDto, SupplierLedgerEntryDto, PurchaseReturnDto } from '@/types/purchase'
import type { LocationDto } from '@/types/enterprise'

export function PurchaseDashboard() {
  const [activeTab, setActiveTab] = useState<'suppliers' | 'orders' | 'grns' | 'returns'>('orders')
  const [suppliers, setSuppliers] = useState<SupplierDto[]>([])
  const [orders, setOrders] = useState<PurchaseOrderDto[]>([])
  const [grns, setGrns] = useState<GrnDto[]>([])
  const [purchaseReturns, setPurchaseReturns] = useState<PurchaseReturnDto[]>([])
  const [locations, setLocations] = useState<LocationDto[]>([])
  const [selectedLocationId, setSelectedLocationId] = useState<number | undefined>(undefined)

  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  // Supplier Form
  const [editingSupplierId, setEditingSupplierId] = useState<number | null>(null)
  const [supCode, setSupCode] = useState('')
  const [supName, setSupName] = useState('')
  const [supPhone, setSupPhone] = useState('')
  const [supGstin, setSupGstin] = useState('')

  // PO Form
  const [poSupplierId, setPoSupplierId] = useState<string>('')
  const [poLocationId, setPoLocationId] = useState<string>('')
  const [poVariantQuery, setPoVariantQuery] = useState('')
  const [variantResults, setVariantResults] = useState<{ id: number; sku: string; productName: string; sizeValue: string; color: string }[]>([])
  const [poVariantId, setPoVariantId] = useState<string>('')
  const [poQty, setPoQty] = useState<number>(10)
  const [poUnitCost, setPoUnitCost] = useState<number>(500)
  const [poItems, setPoItems] = useState<{ variantId: number; label: string; orderedQty: number; unitCost: number }[]>([])

  // GRN Form (from PO or direct)
  const [grnPoId, setGrnPoId] = useState<string>('')
  const [grnInvoiceNo, setGrnInvoiceNo] = useState('')
  const [grnVariantId, setGrnVariantId] = useState<string>('')
  const [grnSupplierId, setGrnSupplierId] = useState<string>('')
  const [grnQty, setGrnQty] = useState<number>(1)
  const [createDraftGstItc, setCreateDraftGstItc] = useState<boolean>(false)

  // Supplier Ledger & Payment Modal
  const [ledgerSupplier, setLedgerSupplier] = useState<SupplierDto | null>(null)
  const [ledgerEntries, setLedgerEntries] = useState<SupplierLedgerEntryDto[]>([])
  const [payAmount, setPayAmount] = useState<number>(0)
  const [payMethod, setPayMethod] = useState<string>('BANK_TRANSFER')
  const [payRef, setPayRef] = useState<string>('')

  // Purchase Return Form
  const [retSupplierId, setRetSupplierId] = useState<string>('')
  const [retLocationId, setRetLocationId] = useState<string>('')
  const [retVariantId, setRetVariantId] = useState<string>('')
  const [retQty, setRetQty] = useState<number>(1)
  const [retUnitCost, setRetUnitCost] = useState<number>(500)
  const [retReason, setRetReason] = useState<string>('')
  const [retItems, setRetItems] = useState<{ variantId: number; label: string; returnQty: number; unitCost: number }[]>([])

  const openSupplierLedger = async (s: SupplierDto) => {
    setLedgerSupplier(s)
    setPayAmount(Number(s.currentPayableBalance || 0) > 0 ? Number(s.currentPayableBalance) : 0)
    try {
      const entries = await getSupplierLedger(s.id)
      setLedgerEntries(entries)
    } catch {
      setLedgerEntries([])
    }
  }

  const handleRecordSupplierPayment = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!ledgerSupplier || payAmount <= 0) return
    setError(null)
    try {
      await recordSupplierPayment({
        supplierId: ledgerSupplier.id,
        locationId: selectedLocationId ?? (poLocationId ? Number(poLocationId) : undefined),
        amount: payAmount,
        paymentMethod: payMethod,
        transactionReference: payRef || undefined
      })
      setPayRef('')
      setSuccess('Supplier payment recorded!')
      await loadAll()
      const entries = await getSupplierLedger(ledgerSupplier.id)
      setLedgerEntries(entries)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to record supplier payment')
    }
  }

  const triggerBlobDownload = (blob: Blob, filename: string) => {
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    a.click()
    URL.revokeObjectURL(url)
  }

  const loadAll = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const [supList, poList, grnList, retList] = await Promise.all([
        getSuppliers(),
        getPurchaseOrders(selectedLocationId),
        getGrns(selectedLocationId),
        typeof getPurchaseReturns === 'function' ? getPurchaseReturns(selectedLocationId) : Promise.resolve([])
      ])
      setSuppliers(supList)
      setOrders(poList)
      setGrns(grnList)
      setPurchaseReturns(Array.isArray(retList) ? retList : [])
      if (supList.length > 0 && !poSupplierId) {
        setPoSupplierId(String(supList[0].id))
        setGrnSupplierId(String(supList[0].id))
        setRetSupplierId(String(supList[0].id))
      }
    } catch (e: any) {
      setError(e.response?.data?.message || e.message || 'Failed to load purchase data')
    } finally {
      setLoading(false)
    }
  }, [selectedLocationId, poSupplierId])

  useEffect(() => {
    loadAll()
  }, [loadAll])

  useEffect(() => {
    try {
      if (typeof getLocations === 'function') {
        getLocations()
          .then(list => {
            if (Array.isArray(list)) {
              setLocations(list)
              if (list.length > 0) setPoLocationId(String(list[0].id))
            }
          })
          .catch(() => {})
      }
    } catch {
      // Partial mock environment
    }
  }, [])

  const handleVariantSearch = async () => {
    if (!poVariantQuery.trim()) return
    try {
      const res = await searchVariantsForTransfer(poVariantQuery.trim())
      setVariantResults(res || [])
      if (res && res.length > 0) {
        setPoVariantId(String(res[0].id))
        setGrnVariantId(String(res[0].id))
      }
    } catch {
      setVariantResults([])
    }
  }

  const handleCreateSupplier = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setSuccess(null)
    try {
      const payload = {
        code: supCode,
        name: supName,
        phone: supPhone || undefined,
        gstin: supGstin || undefined
      }
      if (editingSupplierId) {
        await updateSupplier(editingSupplierId, payload)
        setSuccess('Supplier updated successfully')
      } else {
        await createSupplier(payload)
        setSuccess('Supplier created successfully')
      }
      setEditingSupplierId(null)
      setSupCode('')
      setSupName('')
      setSupPhone('')
      setSupGstin('')
      await loadAll()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to save supplier')
    }
  }

  const handleEditSupplier = (s: SupplierDto) => {
    setEditingSupplierId(s.id)
    setSupCode(s.code)
    setSupName(s.name)
    setSupPhone(s.phone || '')
    setSupGstin(s.gstin || '')
  }

  const handleDeactivateSupplier = async (id: number) => {
    setError(null)
    setSuccess(null)
    try {
      await deactivateSupplier(id)
      setSuccess('Supplier deactivated')
      await loadAll()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to deactivate supplier')
    }
  }

  const handleAddPoLine = () => {
    if (!poVariantId) return
    const v = variantResults.find(item => String(item.id) === poVariantId)
    const label = v ? `${v.productName} (${v.sku})` : `Variant #${poVariantId}`
    setPoItems(prev => [...prev, { variantId: Number(poVariantId), label, orderedQty: poQty, unitCost: poUnitCost }])
  }

  const handleCreateOrder = async (e: React.FormEvent) => {
    e.preventDefault()
    const lineItems = poItems.length > 0
      ? poItems.map(i => ({ variantId: i.variantId, orderedQty: i.orderedQty, unitCost: i.unitCost }))
      : (poVariantId ? [{ variantId: Number(poVariantId), orderedQty: poQty, unitCost: poUnitCost }] : [])
    if (!poSupplierId || lineItems.length === 0) {
      setError('Select a supplier and add/select at least one product variant')
      return
    }
    setError(null)
    setSuccess(null)
    try {
      await createPurchaseOrder({
        supplierId: Number(poSupplierId),
        locationId: poLocationId ? Number(poLocationId) : undefined,
        status: 'ORDERED',
        items: lineItems
      })
      setPoItems([])
      setSuccess('Purchase order created')
      await loadAll()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to create purchase order')
    }
  }

  const handleReceiveGrn = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setSuccess(null)
    try {
      if (grnPoId) {
        const po = orders.find(o => String(o.id) === grnPoId)
        if (!po) return
        const pendingItems = po.items
          .filter(i => i.orderedQty - i.receivedQty > 0)
          .map(i => ({
            poItemId: i.id,
            variantId: i.variantId,
            receivedQty: i.orderedQty - i.receivedQty,
            unitCost: i.unitCost
          }))
        if (pendingItems.length === 0) {
          setError('Selected PO has no remaining quantities to receive')
          return
        }
        await receiveGrn({
          purchaseOrderId: po.id,
          locationId: po.locationId,
          supplierInvoiceNumber: grnInvoiceNo || undefined,
          createDraftGstItc,
          items: pendingItems
        })
      } else {
        if (!grnSupplierId || !grnVariantId) {
          setError('Select supplier and variant for direct GRN')
          return
        }
        await receiveGrn({
          supplierId: Number(grnSupplierId),
          locationId: selectedLocationId ?? (poLocationId ? Number(poLocationId) : undefined),
          supplierInvoiceNumber: grnInvoiceNo || undefined,
          createDraftGstItc,
          items: [{ variantId: Number(grnVariantId), receivedQty: grnQty, unitCost: poUnitCost }]
        })
      }
      setGrnInvoiceNo('')
      setSuccess('GRN received and inventory updated!')
      await loadAll()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to receive GRN')
    }
  }

  const receivableOrders = orders.filter(o => o.status === 'ORDERED' || o.status === 'PARTIALLY_RECEIVED')

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white p-5 rounded-xl border border-slate-200 shadow-xs">
        <div>
          <h2 className="text-xl font-bold text-slate-900 flex items-center gap-2">
            <Truck className="w-5 h-5 text-indigo-600" />
            Purchases, Suppliers &amp; GRN Receiving
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Manage vendor master, raise store/warehouse purchase orders, and receive stock via GRN
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {locations.length > 0 && (
            <select
              aria-label="Purchase Location"
              value={selectedLocationId ?? ''}
              onChange={e => setSelectedLocationId(e.target.value ? Number(e.target.value) : undefined)}
              className="h-8 px-2.5 border border-slate-200 rounded-md text-xs bg-white text-slate-800"
            >
              <option value="">All Locations</option>
              {locations.map(l => (
                <option key={l.id} value={l.id}>
                  {l.name} ({l.locationType})
                </option>
              ))}
            </select>
          )}
          <Button size="sm" variant="outline" onClick={loadAll} disabled={loading} className="gap-1.5">
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </Button>
        </div>
      </div>

      {error && (
        <div className="bg-red-50 border border-red-200 text-red-700 px-4 py-2.5 rounded-lg text-xs">{error}</div>
      )}
      {success && (
        <div className="bg-emerald-50 border border-emerald-200 text-emerald-700 px-4 py-2.5 rounded-lg text-xs">{success}</div>
      )}

      {/* Sub-navigation tabs */}
      <div className="flex gap-2 border-b border-slate-200 text-xs font-semibold">
        <button
          onClick={() => setActiveTab('orders')}
          className={`px-4 py-2 border-b-2 flex items-center gap-1.5 cursor-pointer ${
            activeTab === 'orders' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500'
          }`}
        >
          <ClipboardCheck className="w-3.5 h-3.5" /> Purchase Orders ({orders.length})
        </button>
        <button
          onClick={() => setActiveTab('grns')}
          className={`px-4 py-2 border-b-2 flex items-center gap-1.5 cursor-pointer ${
            activeTab === 'grns' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500'
          }`}
        >
          <PackageCheck className="w-3.5 h-3.5" /> GRN Receipts ({grns.length})
        </button>
        <button
          onClick={() => setActiveTab('suppliers')}
          className={`px-4 py-2 border-b-2 flex items-center gap-1.5 cursor-pointer ${
            activeTab === 'suppliers' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500'
          }`}
        >
          <Truck className="w-3.5 h-3.5" /> Suppliers ({suppliers.length})
        </button>
        <button
          onClick={() => setActiveTab('returns')}
          className={`px-4 py-2 border-b-2 flex items-center gap-1.5 cursor-pointer ${
            activeTab === 'returns' ? 'border-indigo-600 text-indigo-700' : 'border-transparent text-slate-500'
          }`}
        >
          <RotateCcw className="w-3.5 h-3.5" /> Purchase Returns ({purchaseReturns.length})
        </button>
      </div>

      {activeTab === 'suppliers' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader>
              <CardTitle className="text-sm">Add Supplier</CardTitle>
              <CardDescription className="text-xs">Register footwear vendor or distributor</CardDescription>
            </CardHeader>
            <CardContent>
              <form onSubmit={handleCreateSupplier} className="space-y-3 text-xs">
                <input
                  required
                  placeholder="Code (e.g. SUP-01)"
                  value={supCode}
                  onChange={e => setSupCode(e.target.value)}
                  className="w-full border rounded-md px-3 py-2"
                />
                <input
                  required
                  placeholder="Supplier Name"
                  value={supName}
                  onChange={e => setSupName(e.target.value)}
                  className="w-full border rounded-md px-3 py-2"
                />
                <input
                  placeholder="Phone"
                  value={supPhone}
                  onChange={e => setSupPhone(e.target.value)}
                  className="w-full border rounded-md px-3 py-2"
                />
                <input
                  placeholder="GSTIN (optional)"
                  value={supGstin}
                  onChange={e => setSupGstin(e.target.value)}
                  className="w-full border rounded-md px-3 py-2"
                />
                <div className="flex gap-2">
                  <Button type="submit" size="sm" className="flex-1 bg-indigo-600 hover:bg-indigo-700 text-white gap-1.5">
                    <Plus className="w-3.5 h-3.5" /> {editingSupplierId ? 'Update Supplier' : 'Save Supplier'}
                  </Button>
                  {editingSupplierId && (
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setEditingSupplierId(null)
                        setSupCode('')
                        setSupName('')
                        setSupPhone('')
                        setSupGstin('')
                      }}
                    >
                      Cancel
                    </Button>
                  )}
                </div>
              </form>
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle className="text-sm">Registered Suppliers</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-50 text-slate-600 uppercase">
                    <tr>
                      <th className="p-2.5">Code</th>
                      <th className="p-2.5">Name</th>
                      <th className="p-2.5">Phone</th>
                      <th className="p-2.5">GSTIN</th>
                      <th className="p-2.5 text-right">Payable</th>
                      <th className="p-2.5">Status</th>
                      <th className="p-2.5 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y">
                    {suppliers.map(s => (
                      <tr key={s.id}>
                        <td className="p-2.5 font-mono">{s.code}</td>
                        <td className="p-2.5 font-semibold">{s.name}</td>
                        <td className="p-2.5">{s.phone || '-'}</td>
                        <td className="p-2.5 font-mono">{s.gstin || '-'}</td>
                        <td className="p-2.5 text-right font-semibold text-amber-700">
                          ₹{Number(s.currentPayableBalance || 0).toFixed(2)}
                        </td>
                        <td className="p-2.5">
                          <Badge variant={s.isActive ? 'default' : 'outline'}>
                            {s.isActive ? 'ACTIVE' : 'INACTIVE'}
                          </Badge>
                        </td>
                        <td className="p-2.5 text-right flex items-center justify-end gap-1.5">
                          <Button size="sm" variant="outline" onClick={() => openSupplierLedger(s)}>
                            Pay / Ledger
                          </Button>
                          <Button size="sm" variant="outline" onClick={() => handleEditSupplier(s)}>
                            Edit
                          </Button>
                          {s.isActive && (
                            <Button size="sm" variant="outline" onClick={() => handleDeactivateSupplier(s.id)}>
                              Deactivate
                            </Button>
                          )}
                        </td>
                      </tr>
                    ))}
                    {suppliers.length === 0 && (
                      <tr>
                        <td colSpan={7} className="p-4 text-center text-slate-400">No suppliers registered yet</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {activeTab === 'orders' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader>
              <CardTitle className="text-sm">New Purchase Order</CardTitle>
              <CardDescription className="text-xs">Raise PO for a store or warehouse</CardDescription>
            </CardHeader>
            <CardContent>
              <form onSubmit={handleCreateOrder} className="space-y-3 text-xs">
                <div>
                  <label className="block font-semibold mb-1">Supplier</label>
                  <select
                    value={poSupplierId}
                    onChange={e => setPoSupplierId(e.target.value)}
                    className="w-full border rounded-md px-2.5 py-2 bg-white"
                  >
                    {suppliers.map(s => (
                      <option key={s.id} value={s.id}>{s.name}</option>
                    ))}
                  </select>
                </div>
                {locations.length > 0 && (
                  <div>
                    <label className="block font-semibold mb-1">Target Location</label>
                    <select
                      value={poLocationId}
                      onChange={e => setPoLocationId(e.target.value)}
                      className="w-full border rounded-md px-2.5 py-2 bg-white"
                    >
                      {locations.map(l => (
                        <option key={l.id} value={l.id}>{l.name}</option>
                      ))}
                    </select>
                  </div>
                )}
                <div className="flex gap-1.5">
                  <input
                    placeholder="Search SKU or product..."
                    value={poVariantQuery}
                    onChange={e => setPoVariantQuery(e.target.value)}
                    className="flex-1 border rounded-md px-2.5 py-1.5"
                  />
                  <Button type="button" size="sm" variant="outline" onClick={handleVariantSearch}>
                    <Search className="w-3.5 h-3.5" />
                  </Button>
                </div>
                {variantResults.length > 0 && (
                  <select
                    value={poVariantId}
                    onChange={e => setPoVariantId(e.target.value)}
                    className="w-full border rounded-md px-2.5 py-2 bg-white"
                  >
                    {variantResults.map(v => (
                      <option key={v.id} value={v.id}>
                        {v.productName} ({v.sku} · Size {v.sizeValue})
                      </option>
                    ))}
                  </select>
                )}
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="block font-semibold mb-1">Order Qty</label>
                    <input
                      type="number"
                      min={1}
                      value={poQty}
                      onChange={e => setPoQty(Number(e.target.value))}
                      className="w-full border rounded-md px-2.5 py-1.5"
                    />
                  </div>
                  <div>
                    <label className="block font-semibold mb-1">Unit Cost</label>
                    <input
                      type="number"
                      min={0}
                      value={poUnitCost}
                      onChange={e => setPoUnitCost(Number(e.target.value))}
                      className="w-full border rounded-md px-2.5 py-1.5"
                    />
                  </div>
                </div>
                <div className="flex gap-2">
                  <Button type="button" size="sm" variant="outline" onClick={handleAddPoLine} disabled={!poVariantId} className="gap-1">
                    <Plus className="w-3.5 h-3.5" /> Add Item
                  </Button>
                  <Button type="submit" size="sm" className="flex-1 bg-indigo-600 hover:bg-indigo-700 text-white">
                    Create Purchase Order {poItems.length > 0 ? `(${poItems.length})` : ''}
                  </Button>
                </div>
                {poItems.length > 0 && (
                  <div className="border rounded-md p-2 space-y-1 bg-slate-50">
                    {poItems.map((item, idx) => (
                      <div key={idx} className="flex items-center justify-between text-[11px]">
                        <span className="truncate">{item.label} × {item.orderedQty} @ ₹{item.unitCost}</span>
                        <button
                          type="button"
                          onClick={() => setPoItems(prev => prev.filter((_, i) => i !== idx))}
                          className="text-rose-600 font-bold ml-2"
                        >
                          ✕
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </form>
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle className="text-sm">Purchase Orders</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-50 text-slate-600 uppercase">
                    <tr>
                      <th className="p-2.5">PO #</th>
                      <th className="p-2.5">Supplier</th>
                      <th className="p-2.5">Location</th>
                      <th className="p-2.5">Total</th>
                      <th className="p-2.5">Status</th>
                      <th className="p-2.5 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y">
                    {orders.map(po => (
                      <tr key={po.id}>
                        <td className="p-2.5 font-mono font-semibold">{po.poNumber}</td>
                        <td className="p-2.5">{po.supplierName}</td>
                        <td className="p-2.5">{po.locationName}</td>
                        <td className="p-2.5 font-semibold">₹{Number(po.totalAmount || 0).toFixed(2)}</td>
                        <td className="p-2.5">
                          <Badge variant="outline">{po.status}</Badge>
                        </td>
                        <td className="p-2.5 text-right space-x-1">
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => downloadPurchaseOrderPdf(po.id).then(b => triggerBlobDownload(b, `${po.poNumber}.pdf`))}
                            title="Download PO PDF"
                          >
                            <FileDown className="w-3 h-3 mr-1" /> Download PO PDF
                          </Button>
                          {po.status === 'DRAFT' && (
                            <Button size="sm" variant="outline" onClick={() => submitPurchaseOrder(po.id).then(loadAll)}>
                              <CheckCircle2 className="w-3 h-3 mr-1" /> Submit
                            </Button>
                          )}
                          {(po.status === 'DRAFT' || po.status === 'ORDERED') && (
                            <Button size="sm" variant="outline" onClick={() => cancelPurchaseOrder(po.id).then(loadAll)}>
                              <XCircle className="w-3 h-3 mr-1" /> Cancel
                            </Button>
                          )}
                        </td>
                      </tr>
                    ))}
                    {orders.length === 0 && (
                      <tr>
                        <td colSpan={6} className="p-4 text-center text-slate-400">No purchase orders found</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {activeTab === 'grns' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader>
              <CardTitle className="text-sm">Receive GRN / Stock-In</CardTitle>
              <CardDescription className="text-xs">Receive against an open PO or direct supplier invoice</CardDescription>
            </CardHeader>
            <CardContent>
              <form onSubmit={handleReceiveGrn} className="space-y-3 text-xs">
                <div>
                  <label className="block font-semibold mb-1">Linked Purchase Order (Optional)</label>
                  <select
                    value={grnPoId}
                    onChange={e => setGrnPoId(e.target.value)}
                    className="w-full border rounded-md px-2.5 py-2 bg-white"
                  >
                    <option value="">Direct GRN (No PO)</option>
                    {receivableOrders.map(po => (
                      <option key={po.id} value={po.id}>
                        {po.poNumber} — {po.supplierName} ({po.locationName})
                      </option>
                    ))}
                  </select>
                </div>
                {!grnPoId && (
                  <>
                    <div>
                      <label className="block font-semibold mb-1">Supplier</label>
                      <select
                        value={grnSupplierId}
                        onChange={e => setGrnSupplierId(e.target.value)}
                        className="w-full border rounded-md px-2.5 py-2 bg-white"
                      >
                        {suppliers.map(s => (
                          <option key={s.id} value={s.id}>{s.name}</option>
                        ))}
                      </select>
                    </div>
                    <div>
                      <label className="block font-semibold mb-1">Received Qty</label>
                      <input
                        type="number"
                        min={1}
                        value={grnQty}
                        onChange={e => setGrnQty(Number(e.target.value))}
                        className="w-full border rounded-md px-2.5 py-1.5"
                      />
                    </div>
                  </>
                )}
                <input
                  placeholder="Supplier Invoice # (optional)"
                  value={grnInvoiceNo}
                  onChange={e => setGrnInvoiceNo(e.target.value)}
                  className="w-full border rounded-md px-2.5 py-2"
                />
                <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={createDraftGstItc}
                    onChange={e => setCreateDraftGstItc(e.target.checked)}
                  />
                  <span>Create Draft GST ITC Entry (requires Supplier Invoice #)</span>
                </label>
                <Button type="submit" size="sm" className="w-full bg-emerald-600 hover:bg-emerald-700 text-white">
                  Receive GRN &amp; Update Stock
                </Button>
              </form>
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle className="text-sm">Goods Receipt Notes (GRN)</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="overflow-x-auto">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-50 text-slate-600 uppercase">
                    <tr>
                      <th className="p-2.5">GRN #</th>
                      <th className="p-2.5">PO #</th>
                      <th className="p-2.5">Supplier</th>
                      <th className="p-2.5">Location</th>
                      <th className="p-2.5">Date</th>
                      <th className="p-2.5">Total</th>
                      <th className="p-2.5 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y">
                    {grns.map(g => (
                      <tr key={g.id}>
                        <td className="p-2.5 font-mono font-semibold">{g.grnNumber}</td>
                        <td className="p-2.5 font-mono">{g.poNumber || 'DIRECT'}</td>
                        <td className="p-2.5">{g.supplierName}</td>
                        <td className="p-2.5">{g.locationName}</td>
                        <td className="p-2.5">{g.receivedDate}</td>
                        <td className="p-2.5 font-semibold">₹{Number(g.totalAmount || 0).toFixed(2)}</td>
                        <td className="p-2.5 text-right space-x-1">
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => downloadGrnPdf(g.id).then(b => triggerBlobDownload(b, `${g.grnNumber}.pdf`))}
                          >
                            <FileDown className="w-3 h-3 mr-1" /> Download GRN PDF
                          </Button>
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => downloadGrnLabelsPdf(g.id).then(b => triggerBlobDownload(b, `${g.grnNumber}_labels.pdf`))}
                          >
                            <Printer className="w-3 h-3 mr-1" /> Print Barcode Labels
                          </Button>
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => downloadGrnLabelsZpl(g.id).then(b => triggerBlobDownload(b, `${g.grnNumber}_labels.zpl`))}
                          >
                            <Printer className="w-3 h-3 mr-1" /> Download ZPL Labels
                          </Button>
                        </td>
                      </tr>
                    ))}
                    {grns.length === 0 && (
                      <tr>
                        <td colSpan={7} className="p-4 text-center text-slate-400">No GRNs recorded yet</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {ledgerSupplier && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
          <div className="bg-white rounded-xl border shadow-xl max-w-2xl w-full p-5 space-y-4 text-xs">
            <div className="flex items-center justify-between border-b pb-3">
              <div>
                <h3 className="text-sm font-bold text-slate-900">
                  Supplier Ledger &amp; Payment — {ledgerSupplier.name}
                </h3>
                <p className="text-slate-500">Current Payable: ₹{Number(ledgerSupplier.currentPayableBalance || 0).toFixed(2)}</p>
              </div>
              <Button size="sm" variant="outline" onClick={() => setLedgerSupplier(null)}>Close</Button>
            </div>

            <form onSubmit={handleRecordSupplierPayment} className="grid grid-cols-1 sm:grid-cols-4 gap-2">
              <input
                type="number"
                min={0.01}
                step="0.01"
                required
                placeholder="Amount"
                value={payAmount}
                onChange={e => setPayAmount(Number(e.target.value))}
                className="border rounded-md px-2.5 py-1.5"
              />
              <select
                value={payMethod}
                onChange={e => setPayMethod(e.target.value)}
                className="border rounded-md px-2.5 py-1.5 bg-white"
              >
                <option value="BANK_TRANSFER">BANK_TRANSFER</option>
                <option value="UPI">UPI</option>
                <option value="CASH">CASH</option>
                <option value="CHEQUE">CHEQUE</option>
              </select>
              <input
                placeholder="UTR / Ref #"
                value={payRef}
                onChange={e => setPayRef(e.target.value)}
                className="border rounded-md px-2.5 py-1.5"
              />
              <Button type="submit" size="sm" className="bg-emerald-600 hover:bg-emerald-700 text-white">
                Record Payment
              </Button>
            </form>

            <div className="max-h-60 overflow-y-auto border rounded-lg">
              <table className="w-full text-left">
                <thead className="bg-slate-50 text-slate-600 uppercase">
                  <tr>
                    <th className="p-2">Type</th>
                    <th className="p-2">Ref #</th>
                    <th className="p-2 text-right">Amount</th>
                    <th className="p-2 text-right">Balance After</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {ledgerEntries.map(le => (
                    <tr key={le.id}>
                      <td className="p-2 font-semibold">{le.entryType}</td>
                      <td className="p-2 font-mono">{le.referenceNumber}</td>
                      <td className="p-2 text-right">₹{Number(le.amount).toFixed(2)}</td>
                      <td className="p-2 text-right font-semibold">₹{Number(le.balanceAfter).toFixed(2)}</td>
                    </tr>
                  ))}
                  {ledgerEntries.length === 0 && (
                    <tr>
                      <td colSpan={4} className="p-3 text-center text-slate-400">No ledger entries yet</td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {activeTab === 'returns' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader>
              <CardTitle className="text-sm">Record Purchase Return</CardTitle>
              <CardDescription className="text-xs">Return damaged/unsold stock to vendor and reduce payable</CardDescription>
            </CardHeader>
            <CardContent>
              <form
                onSubmit={async e => {
                  e.preventDefault()
                  const supId = Number(retSupplierId || suppliers[0]?.id)
                  const locId = Number(retLocationId || selectedLocationId || locations[0]?.id || poLocationId)
                  const varId = Number(retVariantId || variantResults[0]?.id || 1)
                  if (!supId || !locId || (!varId && retItems.length === 0)) return
                  setError(null)
                  setSuccess(null)
                  try {
                    const itemsPayload =
                      retItems.length > 0
                        ? retItems.map(i => ({ variantId: i.variantId, returnQty: i.returnQty, unitCost: i.unitCost }))
                        : [{ variantId: varId, returnQty: retQty, unitCost: retUnitCost }]
                    await createPurchaseReturn({
                      supplierId: supId,
                      locationId: locId,
                      reason: retReason || undefined,
                      items: itemsPayload
                    })
                    setRetReason('')
                    setRetItems([])
                    setSuccess('Purchase return recorded and stock/payable updated!')
                    await loadAll()
                  } catch (err: any) {
                    setError(err.response?.data?.message || err.message || 'Failed to record purchase return')
                  }
                }}
                className="space-y-3 text-xs"
              >
                <select
                  value={retSupplierId}
                  onChange={e => setRetSupplierId(e.target.value)}
                  className="w-full border rounded-md px-3 py-2 bg-white"
                  required
                >
                  <option value="">Select Supplier</option>
                  {suppliers.map(s => (
                    <option key={s.id} value={s.id}>{s.name} ({s.code})</option>
                  ))}
                </select>
                {locations.length > 0 && (
                  <select
                    value={retLocationId || String(selectedLocationId || locations[0]?.id || '')}
                    onChange={e => setRetLocationId(e.target.value)}
                    className="w-full border rounded-md px-3 py-2 bg-white"
                    required
                  >
                    {locations.map(l => (
                      <option key={l.id} value={l.id}>{l.name} ({l.locationType})</option>
                    ))}
                  </select>
                )}
                <div className="flex gap-2">
                  <input
                    placeholder="Search SKU/Product..."
                    value={poVariantQuery}
                    onChange={e => setPoVariantQuery(e.target.value)}
                    className="flex-1 border rounded-md px-3 py-2"
                  />
                  <Button type="button" size="sm" variant="outline" onClick={handleVariantSearch}>
                    <Search className="w-3.5 h-3.5" />
                  </Button>
                </div>
                {variantResults.length > 0 ? (
                  <select
                    value={retVariantId}
                    onChange={e => setRetVariantId(e.target.value)}
                    className="w-full border rounded-md px-3 py-2 bg-white"
                  >
                    {variantResults.map(v => (
                      <option key={v.id} value={v.id}>{v.sku} — {v.productName} ({v.sizeValue})</option>
                    ))}
                  </select>
                ) : (
                  <input
                    type="number"
                    min={1}
                    placeholder="Variant ID"
                    value={retVariantId}
                    onChange={e => setRetVariantId(e.target.value)}
                    className="w-full border rounded-md px-3 py-2"
                  />
                )}
                <div className="grid grid-cols-2 gap-2">
                  <input
                    type="number"
                    min={1}
                    required
                    placeholder="Return Qty"
                    value={retQty}
                    onChange={e => setRetQty(Number(e.target.value))}
                    className="border rounded-md px-3 py-2"
                  />
                  <input
                    type="number"
                    min={0}
                    step="0.01"
                    required
                    placeholder="Unit Cost (₹)"
                    value={retUnitCost}
                    onChange={e => setRetUnitCost(Number(e.target.value))}
                    className="border rounded-md px-3 py-2"
                  />
                </div>
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  className="w-full"
                  onClick={() => {
                    const varId = Number(retVariantId || variantResults[0]?.id || 1)
                    if (!varId) return
                    const matched = variantResults.find(v => v.id === varId)
                    const label = matched ? `${matched.sku} - ${matched.productName}` : `Variant #${varId}`
                    setRetItems(prev => [...prev, { variantId: varId, label, returnQty: retQty, unitCost: retUnitCost }])
                  }}
                >
                  + Add Return Item
                </Button>
                {retItems.length > 0 && (
                  <div className="border rounded-md p-2 bg-slate-50 space-y-1">
                    <div className="font-semibold text-[11px] text-slate-600">Return Items ({retItems.length})</div>
                    {retItems.map((it, idx) => (
                      <div key={idx} className="flex items-center justify-between text-[11px] bg-white px-2 py-1 rounded border">
                        <span className="truncate max-w-[140px]">{it.label}</span>
                        <span>{it.returnQty} × ₹{it.unitCost}</span>
                        <button
                          type="button"
                          onClick={() => setRetItems(prev => prev.filter((_, i) => i !== idx))}
                          className="text-red-500 hover:text-red-700 font-bold ml-1"
                          aria-label={`Remove return item ${idx + 1}`}
                        >
                          ×
                        </button>
                      </div>
                    ))}
                  </div>
                )}
                <input
                  placeholder="Reason (e.g. Damaged pair, size mismatch)"
                  value={retReason}
                  onChange={e => setRetReason(e.target.value)}
                  className="w-full border rounded-md px-3 py-2"
                />
                <Button type="submit" size="sm" className="w-full bg-indigo-600 hover:bg-indigo-700 text-white">
                  Submit Purchase Return
                </Button>
              </form>
            </CardContent>
          </Card>

          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle className="text-sm">Purchase Return History</CardTitle>
            </CardHeader>
            <CardContent className="p-0 overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead className="bg-slate-50 border-b text-slate-600 uppercase">
                  <tr>
                    <th className="p-3">Return #</th>
                    <th className="p-3">Supplier</th>
                    <th className="p-3">Location</th>
                    <th className="p-3">Reason</th>
                    <th className="p-3 text-right">Amount</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {purchaseReturns.map(pr => (
                    <tr key={pr.id} className="hover:bg-slate-50">
                      <td className="p-3 font-mono font-semibold">{pr.returnNumber}</td>
                      <td className="p-3">{pr.supplierName}</td>
                      <td className="p-3">{pr.locationName || '-'}</td>
                      <td className="p-3 text-slate-600">{pr.reason || '-'}</td>
                      <td className="p-3 text-right font-semibold">₹{Number(pr.totalAmount).toFixed(2)}</td>
                    </tr>
                  ))}
                  {purchaseReturns.length === 0 && (
                    <tr>
                      <td colSpan={5} className="p-6 text-center text-slate-400">No purchase returns recorded</td>
                    </tr>
                  )}
                </tbody>
              </table>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  )
}
