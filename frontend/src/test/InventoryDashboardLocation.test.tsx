import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { InventoryDashboard } from '@/components/InventoryDashboard'
import * as inventoryApi from '@/api/inventory'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/inventory', () => ({
  fetchInventory: vi.fn(),
  fetchLowStock: vi.fn(),
  fetchOutOfStock: vi.fn(),
  fetchInventorySummary: vi.fn(),
  fetchStockMovements: vi.fn(),
  fetchStockAdjustments: vi.fn()
}))

vi.mock('@/api/reports', () => ({
  getLocations: vi.fn()
}))

describe('InventoryDashboard Location Switcher (Phase 5.12)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(inventoryApi.fetchInventorySummary).mockResolvedValue({
      totalTrackedVariants: 1,
      totalStockUnits: 10,
      totalValuation: 5000,
      inStockCount: 1,
      lowStockCount: 0,
      outOfStockCount: 0
    })
    vi.mocked(inventoryApi.fetchInventory).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 1,
      size: 20,
      number: 0
    })
    vi.mocked(inventoryApi.fetchLowStock).mockResolvedValue([])
    vi.mocked(inventoryApi.fetchOutOfStock).mockResolvedValue([])
    vi.mocked(inventoryApi.fetchStockMovements).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 1,
      size: 20,
      number: 0
    })
    vi.mocked(inventoryApi.fetchStockAdjustments).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 1,
      size: 20,
      number: 0
    })
    vi.mocked(reportsApi.getLocations).mockResolvedValue([
      { id: 1, code: 'MAIN', name: 'Main Store', locationType: 'STORE', isDefault: true, isActive: true },
      { id: 2, code: 'WH01', name: 'Central Godown', locationType: 'WAREHOUSE', isDefault: false, isActive: true }
    ])
  })

  it('loads locations and forwards selected locationId to inventory APIs', async () => {
    render(<InventoryDashboard />)

    const select = await screen.findByLabelText('Inventory Location')
    fireEvent.change(select, { target: { value: '2' } })

    await waitFor(() => {
      expect(inventoryApi.fetchInventorySummary).toHaveBeenCalledWith(2)
      expect(inventoryApi.fetchInventory).toHaveBeenCalledWith(0, 20, 2)
      expect(inventoryApi.fetchLowStock).toHaveBeenCalledWith(2)
      expect(inventoryApi.fetchOutOfStock).toHaveBeenCalledWith(2)
    })
  })

  it('switches to Movement History tab and displays movements', async () => {
    vi.mocked(inventoryApi.fetchStockMovements).mockResolvedValueOnce({
      content: [
        {
          id: 10,
          variantId: 50,
          sku: 'SKU-50',
          productName: 'Campus Runner',
          sizeValue: '42',
          color: 'Black',
          movementType: 'PURCHASE_GRN',
          quantityDelta: 12,
          previousQuantity: 0,
          newQuantity: 12,
          referenceNumber: 'GRN-001',
          notes: 'Initial receipt',
          createdBy: 'owner',
          createdAt: '2026-12-09T10:00:00Z'
        }
      ],
      totalElements: 1,
      totalPages: 1,
      size: 20,
      number: 0
    })

    render(<InventoryDashboard />)

    const movTab = await screen.findByRole('button', { name: /Movement Ledger/i })
    fireEvent.click(movTab)

    await waitFor(() => {
      expect(inventoryApi.fetchStockMovements).toHaveBeenCalled()
      expect(screen.getByText('PURCHASE_GRN')).toBeInTheDocument()
      expect(screen.getByText('GRN-001')).toBeInTheDocument()
    })
  })
})
