import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { LocationConsolidationView } from '@/components/reports/LocationConsolidationView'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/reports', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/api/reports')>()
  return {
    ...actual,
    getLocationConsolidation: vi.fn(),
    getStockTransfers: vi.fn(),
    getStockTransferSummary: vi.fn(),
    createLocation: vi.fn(),
    createStockTransfer: vi.fn(),
    dispatchStockTransfer: vi.fn(),
    receiveStockTransfer: vi.fn(),
    cancelStockTransfer: vi.fn(),
    exportLocationConsolidationExcel: vi.fn(),
    exportLocationConsolidationPdf: vi.fn(),
    exportStockTransfersExcel: vi.fn(),
    exportStockTransfersPdf: vi.fn(),
    searchVariantsForTransfer: vi.fn()
  }
})

describe('LocationConsolidationView Component Test Suite (Option B V29)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('1. Renders physical stock conservation KPIs, location table, and transfers', async () => {
    vi.mocked(reportsApi.getLocationConsolidation).mockResolvedValue({
      tenantId: 't1',
      startDate: '2026-11-01T00:00:00Z',
      endDate: '2026-12-06T00:00:00Z',
      totalLocationStockUnits: 18,
      totalInTransitUnits: 7,
      totalConservedTenantStockUnits: 25,
      totalStockRetailValuation: 72000,
      totalInvoices: 4,
      totalUnitsSold: 6,
      totalGrossBilling: 12000,
      totalNetBilling: 12000,
      totalCollections: 12000,
      totalReturnsRefund: 0,
      locations: [
        {
          locationId: 1, code: 'MAIN', name: 'Main Store', locationType: 'STORE', isDefault: true,
          invoiceCount: 4, unitsSold: 6, grossBilling: 12000, netBilling: 12000, collections: 12000,
          returnsRefund: 0, stockUnits: 10, stockRetailValuation: 40000, inTransitOutUnits: 0, inTransitInUnits: 7
        },
        {
          locationId: 2, code: 'WH01', name: 'Central Godown', locationType: 'WAREHOUSE', isDefault: false,
          invoiceCount: 0, unitsSold: 0, grossBilling: 0, netBilling: 0, collections: 0,
          returnsRefund: 0, stockUnits: 8, stockRetailValuation: 32000, inTransitOutUnits: 7, inTransitInUnits: 0
        }
      ]
    })
    vi.mocked(reportsApi.getStockTransfers).mockResolvedValue([
      {
        id: 10, transferNumber: 'TRF-1001',
        sourceLocationId: 2, sourceLocationName: 'Central Godown',
        destinationLocationId: 1, destinationLocationName: 'Main Store',
        status: 'IN_TRANSIT', createdBy: 'owner', createdAt: '2026-12-06T06:00:00Z',
        items: [{ id: 1, variantId: 5, sku: 'SKU-1', quantity: 7 }]
      }
    ])
    vi.mocked(reportsApi.receiveStockTransfer).mockResolvedValue({} as any)
    vi.mocked(reportsApi.getStockTransferSummary).mockResolvedValue({
      tenantId: 't1', totalTransfers: 1, pendingCount: 0, inTransitCount: 1, receivedCount: 0, cancelledCount: 0,
      pendingUnits: 0, inTransitUnits: 7, receivedUnits: 0
    })

    render(<LocationConsolidationView />)

    await waitFor(() => {
      expect(screen.getByText('25 units')).toBeInTheDocument()
      expect(screen.getByText('18 on-hand + 7 in-transit')).toBeInTheDocument()
      expect(screen.getByText('Central Godown')).toBeInTheDocument()
      expect(screen.getByText(/TRF-1001/)).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('Receive'))
    await waitFor(() => {
      expect(reportsApi.receiveStockTransfer).toHaveBeenCalledWith(10)
    })
  })

  it('2. Creates a new location and triggers Excel export', async () => {
    window.URL.createObjectURL = vi.fn(() => 'blob:mock')
    window.URL.revokeObjectURL = vi.fn()
    vi.mocked(reportsApi.getLocationConsolidation).mockResolvedValue({
      tenantId: 't1', startDate: '', endDate: '',
      totalLocationStockUnits: 10, totalInTransitUnits: 0, totalConservedTenantStockUnits: 10,
      totalStockRetailValuation: 40000, totalInvoices: 0, totalUnitsSold: 0,
      totalGrossBilling: 0, totalNetBilling: 0, totalCollections: 0, totalReturnsRefund: 0,
      locations: []
    })
    vi.mocked(reportsApi.getStockTransfers).mockResolvedValue([])
    vi.mocked(reportsApi.createLocation).mockResolvedValue({ id: 3, code: 'WH02', name: 'East Godown', locationType: 'WAREHOUSE' } as any)
    vi.mocked(reportsApi.exportLocationConsolidationExcel).mockResolvedValue(new Blob(['xlsx']))
    vi.mocked(reportsApi.getStockTransferSummary).mockResolvedValue({
      tenantId: 't1', totalTransfers: 2, pendingCount: 1, inTransitCount: 1, receivedCount: 0, cancelledCount: 0,
      pendingUnits: 5, inTransitUnits: 7, receivedUnits: 0
    })
    vi.mocked(reportsApi.exportStockTransfersExcel).mockResolvedValue(new Blob(['xlsx']))

    render(<LocationConsolidationView />)
    await waitFor(() => {
      expect(screen.getByText('New Location')).toBeInTheDocument()
      expect(screen.getByTestId('transfer-summary-kpis')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('New Location'))
    fireEvent.change(screen.getByPlaceholderText('Code (e.g. WH01)'), { target: { value: 'WH02' } })
    fireEvent.change(screen.getByPlaceholderText('Location Name'), { target: { value: 'East Godown' } })
    fireEvent.click(screen.getByText('Save Location'))

    await waitFor(() => {
      expect(reportsApi.createLocation).toHaveBeenCalledWith(expect.objectContaining({ code: 'WH02', name: 'East Godown' }))
    })

    fireEvent.click(screen.getByText('Excel'))
    fireEvent.click(screen.getByText('Transfers Excel'))
    await waitFor(() => {
      expect(reportsApi.exportLocationConsolidationExcel).toHaveBeenCalledTimes(1)
      expect(reportsApi.exportStockTransfersExcel).toHaveBeenCalledTimes(1)
    })
  })
})
