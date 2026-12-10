import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import { PlatformConsolidationView } from '@/components/reports/PlatformConsolidationView'
import * as reportsApi from '@/api/reports'
import type { PlatformConsolidationDto } from '@/types/enterprise'

vi.mock('@/api/reports', () => ({
  getPlatformConsolidation: vi.fn()
}))

describe('PlatformConsolidationView Component Test Suite (Phase 5.7 Option A)', () => {
  const mockData: PlatformConsolidationDto = {
    startDate: '2026-11-06T18:30:00Z',
    endDate: '2026-12-06T18:30:00Z',
    totalActiveTenants: 2,
    matchedTenants: 2,
    totalInvoices: 15,
    totalUnitsSold: 22,
    totalGrossBilling: 45000,
    totalDiscounts: 2000,
    totalNetBilling: 43000,
    totalCollections: 40000,
    totalReturnsRefund: 500,
    totalOutstandingUdhari: 3000,
    totalStockUnits: 120,
    totalStockRetailValuation: 150000,
    tenants: [
      {
        tenantId: 'shop-1',
        tenantName: 'Metro Footwear',
        subdomain: 'metro',
        currency: 'INR',
        invoiceCount: 10,
        unitsSold: 15,
        grossBilling: 30000,
        discounts: 1500,
        netBilling: 28500,
        collections: 27000,
        returnsRefund: 500,
        outstandingUdhari: 1500,
        stockUnits: 80,
        stockRetailValuation: 100000
      },
      {
        tenantId: 'shop-2',
        tenantName: 'City Shoes',
        subdomain: 'city',
        currency: 'INR',
        invoiceCount: 5,
        unitsSold: 7,
        grossBilling: 15000,
        discounts: 500,
        netBilling: 14500,
        collections: 13000,
        returnsRefund: 0,
        outstandingUdhari: 1500,
        stockUnits: 40,
        stockRetailValuation: 50000
      }
    ],
    page: 0,
    size: 20,
    totalElements: 2,
    totalPages: 1,
    unsupportedDataGaps: [
      'INTRA_TENANT_BRANCHES_NOT_MODELED_IN_V28',
      'WAREHOUSE_TRANSFERS_NOT_MODELED_IN_V28'
    ],
    generatedAt: '2026-12-06T06:30:00Z'
  }

  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(reportsApi.getPlatformConsolidation).mockResolvedValue(mockData)
  })

  it('1. Renders consolidated KPIs, tenant table, and V28 UNSUPPORTED_DATA_GAP markers', async () => {
    render(<PlatformConsolidationView lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Metro Footwear')).toBeInTheDocument()
      expect(screen.getByText('City Shoes')).toBeInTheDocument()
    })

    expect(screen.getByText('INTRA_TENANT_BRANCHES_NOT_MODELED_IN_V28')).toBeInTheDocument()
    expect(screen.getByText('WAREHOUSE_TRANSFERS_NOT_MODELED_IN_V28')).toBeInTheDocument()
    expect(screen.getByText('2 / 2')).toBeInTheDocument()
  })

  it('2. Applies comma-separated tenantIds filter when Apply is clicked', async () => {
    render(<PlatformConsolidationView lang="en" />)

    await waitFor(() => {
      expect(reportsApi.getPlatformConsolidation).toHaveBeenCalledTimes(1)
    })

    const input = screen.getByPlaceholderText(/Filter tenant IDs/i)
    fireEvent.change(input, { target: { value: 'shop-1, shop-2' } })
    fireEvent.click(screen.getByRole('button', { name: 'Apply' }))

    await waitFor(() => {
      expect(reportsApi.getPlatformConsolidation).toHaveBeenLastCalledWith(
        expect.objectContaining({ tenantIds: ['shop-1', 'shop-2'], page: 0 })
      )
    })
  })

  it('3. Renders Marathi localization properly', async () => {
    render(<PlatformConsolidationView lang="mr" />)

    await waitFor(() => {
      expect(screen.getByText(/प्लॅटफॉर्म बहु-दुकान एकत्रित अहवाल/i)).toBeInTheDocument()
    })
  })
})
