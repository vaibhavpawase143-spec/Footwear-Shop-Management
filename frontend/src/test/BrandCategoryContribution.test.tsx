import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import { ProductCatalogAnalyticsView } from '../components/reports/ProductCatalogAnalyticsView'
import * as reportsApi from '../api/reports'
import type { BrandCategoryContributionDto } from '../types/reports'

vi.mock('../api/reports', () => ({
  getProductVelocity: vi.fn(),
  getProductSales: vi.fn(),
  getCatalogContribution: vi.fn()
}))

const mockContributionData: BrandCategoryContributionDto = {
  startDate: '2026-11-01T00:00:00Z',
  endDate: '2026-12-01T00:00:00Z',
  totalGrossSales: 150000,
  totalDiscountAmount: 10000,
  totalNetSales: 140000,
  totalUnitsSold: 120,
  totalInvoices: 45,
  metricSemantics: 'ITEM_LEVEL_NET_SALES_AND_PERIOD_COUNTER_RETURNS',
  revenueShareStatus: 'AVAILABLE',
  unitShareStatus: 'AVAILABLE',
  brands: [
    {
      brandId: 1,
      brandName: 'Nike',
      grossSalesAmount: 90000,
      discountAmount: 6000,
      netItemSalesAmount: 84000,
      unitsSold: 60,
      invoiceCount: 25,
      revenueSharePercentage: 60.00,
      unitSharePercentage: 50.00,
      returnedUnits: 2,
      returnedRefundAmount: 2800,
      topArticles: [
        {
          productId: 101,
          articleNumber: 'NK-AIR-90',
          productName: 'Nike Air Max 90',
          brandId: 1,
          brandName: 'Nike',
          categoryId: 1,
          categoryName: 'Sneakers',
          unitsSold: 35,
          grossSalesAmount: 52500,
          discountAmount: 3500,
          netItemSalesAmount: 49000,
          invoiceCount: 18,
          returnedUnits: 1
        }
      ]
    },
    {
      brandId: 2,
      brandName: 'Puma',
      grossSalesAmount: 40000,
      discountAmount: 2000,
      netItemSalesAmount: 38000,
      unitsSold: 40,
      invoiceCount: 15,
      revenueSharePercentage: 27.14,
      unitSharePercentage: 33.33,
      returnedUnits: 1,
      returnedRefundAmount: 950,
      topArticles: []
    },
    {
      brandId: null,
      brandName: 'Unbranded',
      grossSalesAmount: 20000,
      discountAmount: 2000,
      netItemSalesAmount: 18000,
      unitsSold: 20,
      invoiceCount: 5,
      revenueSharePercentage: 12.86,
      unitSharePercentage: 16.67,
      returnedUnits: 0,
      returnedRefundAmount: 0,
      topArticles: []
    }
  ],
  categories: [
    {
      categoryId: 1,
      categoryName: 'Sneakers',
      grossSalesAmount: 100000,
      discountAmount: 7000,
      netItemSalesAmount: 93000,
      unitsSold: 70,
      invoiceCount: 30,
      revenueSharePercentage: 66.43,
      unitSharePercentage: 58.33,
      returnedUnits: 2,
      returnedRefundAmount: 2800
    },
    {
      categoryId: null,
      categoryName: 'General',
      grossSalesAmount: 50000,
      discountAmount: 3000,
      netItemSalesAmount: 47000,
      unitsSold: 50,
      invoiceCount: 15,
      revenueSharePercentage: 33.57,
      unitSharePercentage: 41.67,
      returnedUnits: 1,
      returnedRefundAmount: 950
    }
  ],
  topArticles: []
}

describe('Brand & Category Contribution Analytics (Phase 5.3)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(reportsApi.getProductVelocity).mockResolvedValue([])
    vi.mocked(reportsApi.getProductSales).mockResolvedValue({
      content: [],
      totalPages: 1,
      totalElements: 0,
      size: 20,
      number: 0
    })
    vi.mocked(reportsApi.getCatalogContribution).mockResolvedValue(mockContributionData)
  })

  it('1. Renders Brand Contribution tab with ranked brands and revenue/unit shares', async () => {
    render(<ProductCatalogAnalyticsView />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /brand contribution/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /brand contribution/i }))

    expect(screen.getByText('Nike')).toBeInTheDocument()
    expect(screen.getByText('Puma')).toBeInTheDocument()
    expect(screen.getByText('60%')).toBeInTheDocument()
    expect(screen.getByText('50%')).toBeInTheDocument()
    expect(screen.getByText('27.14%')).toBeInTheDocument()
  })

  it('2. Correctly renders Unbranded fallback group with Fallback badge', async () => {
    render(<ProductCatalogAnalyticsView />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /brand contribution/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /brand contribution/i }))

    expect(screen.getByText('Unbranded')).toBeInTheDocument()
    expect(screen.getByText('Fallback')).toBeInTheDocument()
  })

  it('3. Expands and collapses brand top-selling articles drilldown', async () => {
    render(<ProductCatalogAnalyticsView />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /brand contribution/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /brand contribution/i }))

    const topArticlesBtns = screen.getAllByRole('button', { name: /top articles/i })
    expect(topArticlesBtns.length).toBeGreaterThanOrEqual(1)

    // Click Top Articles on first brand (Nike)
    fireEvent.click(topArticlesBtns[0])

    await waitFor(() => {
      expect(screen.getByText('NK-AIR-90')).toBeInTheDocument()
      expect(screen.getByText('Nike Air Max 90')).toBeInTheDocument()
    })

    // Click Hide Articles
    fireEvent.click(screen.getByRole('button', { name: /hide articles/i }))
    expect(screen.queryByText('NK-AIR-90')).not.toBeInTheDocument()
  })

  it('4. Renders Category Contribution tab with categories and General fallback', async () => {
    render(<ProductCatalogAnalyticsView />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /category contribution/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /category contribution/i }))

    expect(screen.getByText('Sneakers')).toBeInTheDocument()
    expect(screen.getByText('General')).toBeInTheDocument()
    expect(screen.getByText('66.43%')).toBeInTheDocument()
    expect(screen.getByText('58.33%')).toBeInTheDocument()
  })

  it('5. Handles zero-denominator cleanly displaying N/A', async () => {
    const zeroData: BrandCategoryContributionDto = {
      ...mockContributionData,
      totalNetSales: 0,
      totalUnitsSold: 0,
      revenueShareStatus: 'ZERO_DENOMINATOR',
      unitShareStatus: 'ZERO_DENOMINATOR',
      brands: [
        {
          brandId: 1,
          brandName: 'Nike',
          grossSalesAmount: 0,
          discountAmount: 0,
          netItemSalesAmount: 0,
          unitsSold: 0,
          invoiceCount: 0,
          revenueSharePercentage: null,
          unitSharePercentage: null,
          returnedUnits: 0,
          returnedRefundAmount: 0
        }
      ]
    }

    vi.mocked(reportsApi.getCatalogContribution).mockResolvedValue(zeroData)

    render(<ProductCatalogAnalyticsView />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /brand contribution/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /brand contribution/i }))

    const naElements = screen.getAllByText('N/A')
    expect(naElements.length).toBeGreaterThanOrEqual(2)
  })

  it('6. Supports Marathi localization for brand and category tabs', async () => {
    render(<ProductCatalogAnalyticsView lang="mr" />)

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /ब्रँड योगदान/i })).toBeInTheDocument()
      expect(screen.getByRole('button', { name: /श्रेणी योगदान/i })).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /ब्रँड योगदान/i }))
    expect(screen.getByText(/योगदान आधार:/i)).toBeInTheDocument()
  })
})
