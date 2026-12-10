import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { PurchaseDashboard } from '@/components/purchase/PurchaseDashboard'
import * as purchaseApi from '@/api/purchase'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/purchase', () => ({
  getSuppliers: vi.fn(),
  createSupplier: vi.fn(),
  updateSupplier: vi.fn(),
  deactivateSupplier: vi.fn(),
  getPurchaseOrders: vi.fn(),
  createPurchaseOrder: vi.fn(),
  submitPurchaseOrder: vi.fn(),
  cancelPurchaseOrder: vi.fn(),
  getGrns: vi.fn(),
  receiveGrn: vi.fn(),
  downloadPurchaseOrderPdf: vi.fn(),
  downloadGrnPdf: vi.fn(),
  downloadGrnLabelsPdf: vi.fn(),
  downloadGrnLabelsZpl: vi.fn(),
  getSupplierLedger: vi.fn(),
  recordSupplierPayment: vi.fn(),
  getPurchaseReturns: vi.fn(),
  createPurchaseReturn: vi.fn()
}))

vi.mock('@/api/reports', () => ({
  getLocations: vi.fn(),
  searchVariantsForTransfer: vi.fn()
}))

describe('PurchaseDashboard Component Test Suite', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(purchaseApi.getSuppliers).mockResolvedValue([
      { id: 1, code: 'SUP-01', name: 'Metro Footwear', phone: '9999999999', isActive: true }
    ])
    vi.mocked(purchaseApi.getPurchaseOrders).mockResolvedValue([
      {
        id: 10,
        poNumber: 'PO-20261207-0001',
        supplierId: 1,
        supplierName: 'Metro Footwear',
        locationId: 1,
        locationName: 'Main Store',
        status: 'ORDERED',
        orderDate: '2026-12-07',
        subtotalAmount: 5000,
        taxAmount: 0,
        totalAmount: 5000,
        createdBy: 'owner',
        items: [
          {
            id: 100,
            variantId: 50,
            sku: 'SKU-50',
            productName: 'Campus Runner',
            orderedQty: 10,
            receivedQty: 0,
            unitCost: 500,
            gstRate: 0,
            lineTotal: 5000
          }
        ]
      }
    ])
    vi.mocked(purchaseApi.getGrns).mockResolvedValue([])
    vi.mocked(purchaseApi.getPurchaseReturns).mockResolvedValue([
      {
        id: 30,
        returnNumber: 'PRET-20261208-0001',
        supplierId: 1,
        supplierName: 'Metro Footwear',
        locationId: 1,
        locationName: 'Main Store',
        returnDate: '2026-12-08',
        totalAmount: 1000,
        reason: 'Damaged pair',
        createdAt: '2026-12-08T00:00:00Z',
        items: []
      }
    ])
    vi.mocked(reportsApi.getLocations).mockResolvedValue([
      { id: 1, code: 'MAIN', name: 'Main Store', locationType: 'STORE', isDefault: true, isActive: true }
    ])
  })

  it('renders Purchase Orders, Suppliers, and GRN tabs and allows receiving GRN', async () => {
    vi.mocked(purchaseApi.receiveGrn).mockResolvedValueOnce({
      id: 20,
      grnNumber: 'GRN-20261207-0001',
      purchaseOrderId: 10,
      poNumber: 'PO-20261207-0001',
      supplierId: 1,
      supplierName: 'Metro Footwear',
      locationId: 1,
      locationName: 'Main Store',
      receivedDate: '2026-12-07',
      totalAmount: 5000,
      receivedBy: 'owner',
      items: []
    })

    render(<PurchaseDashboard />)

    await waitFor(() => {
      expect(screen.getByText('PO-20261207-0001')).toBeInTheDocument()
      expect(screen.getAllByText('Metro Footwear').length).toBeGreaterThan(0)
    })

    // Switch to GRN Receipts tab and receive against PO
    fireEvent.click(screen.getByRole('button', { name: /GRN Receipts/i }))
    const poSelect = screen.getAllByRole('combobox')[1]
    fireEvent.change(poSelect, { target: { value: '10' } })
    fireEvent.click(screen.getByRole('button', { name: /Receive GRN & Update Stock/i }))

    await waitFor(() => {
      expect(purchaseApi.receiveGrn).toHaveBeenCalledWith(
        expect.objectContaining({
          purchaseOrderId: 10,
          locationId: 1
        })
      )
    })
  })

  it('renders Purchase Returns tab and submits a vendor return', async () => {
    vi.mocked(purchaseApi.createPurchaseReturn).mockResolvedValueOnce({
      id: 31,
      returnNumber: 'PRET-20261208-0002',
      supplierId: 1,
      supplierName: 'Metro Footwear',
      locationId: 1,
      locationName: 'Main Store',
      returnDate: '2026-12-08',
      totalAmount: 500,
      reason: 'Size mismatch',
      createdAt: '2026-12-08T00:00:00Z',
      items: []
    })

    render(<PurchaseDashboard />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Purchase Returns/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /Purchase Returns/i }))
    expect(screen.getByText('PRET-20261208-0001')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: /Submit Purchase Return/i }))
    await waitFor(() => {
      expect(purchaseApi.createPurchaseReturn).toHaveBeenCalledWith(
        expect.objectContaining({
          supplierId: 1,
          locationId: 1
        })
      )
    })
  })

  it('supports supplier edit/deactivate and multi-item PO creation', async () => {
    vi.mocked(purchaseApi.updateSupplier).mockResolvedValueOnce({
      id: 1,
      code: 'SUP-01',
      name: 'Metro Footwear Updated',
      phone: '9999999999',
      isActive: true
    })
    vi.mocked(purchaseApi.deactivateSupplier).mockResolvedValueOnce(undefined)
    vi.mocked(purchaseApi.createPurchaseOrder).mockResolvedValueOnce({
      id: 11,
      poNumber: 'PO-20261209-0001',
      supplierId: 1,
      supplierName: 'Metro Footwear',
      locationId: 1,
      locationName: 'Main Store',
      status: 'ORDERED',
      orderDate: '2026-12-09',
      subtotalAmount: 2000,
      taxAmount: 0,
      totalAmount: 2000,
      createdBy: 'owner',
      items: []
    })

    vi.mocked(reportsApi.searchVariantsForTransfer).mockResolvedValueOnce([
      {
        id: 50,
        productId: 1,
        productName: 'Campus Runner',
        sku: 'SKU-50',
        sizeValue: '42',
        color: 'Black',
        currentStock: 10
      } as any
    ])

    render(<PurchaseDashboard />)

    await waitFor(() => {
      expect(screen.getByText('PO-20261207-0001')).toBeInTheDocument()
    })

    // Search variant so poVariantId is populated, then click Add Item twice
    const searchInput = screen.getByPlaceholderText(/Search SKU or product/i)
    fireEvent.change(searchInput, { target: { value: 'Campus' } })
    const searchBtn = searchInput.parentElement?.querySelector('button')
    if (searchBtn) fireEvent.click(searchBtn)

    const addItemBtn = await screen.findByRole('button', { name: /Add Item/i })
    await waitFor(() => expect(addItemBtn).not.toBeDisabled())
    fireEvent.click(addItemBtn)
    fireEvent.click(addItemBtn)
    expect(screen.getByRole('button', { name: /Create Purchase Order \(2\)/i })).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: /Create Purchase Order \(2\)/i }))
    await waitFor(() => {
      expect(purchaseApi.createPurchaseOrder).toHaveBeenCalledWith(
        expect.objectContaining({
          items: expect.arrayContaining([
            expect.objectContaining({ variantId: 50 }),
            expect.objectContaining({ variantId: 50 })
          ])
        })
      )
    })

    // Switch to Suppliers tab and test Edit & Deactivate
    fireEvent.click(screen.getByRole('button', { name: /Suppliers/i }))
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /^Edit$/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /^Edit$/i }))
    fireEvent.click(screen.getByRole('button', { name: /Update Supplier/i }))
    await waitFor(() => {
      expect(purchaseApi.updateSupplier).toHaveBeenCalledWith(1, expect.objectContaining({ code: 'SUP-01' }))
    })

    fireEvent.click(screen.getByRole('button', { name: /^Deactivate$/i }))
    await waitFor(() => {
      expect(purchaseApi.deactivateSupplier).toHaveBeenCalledWith(1)
    })
  })
})
