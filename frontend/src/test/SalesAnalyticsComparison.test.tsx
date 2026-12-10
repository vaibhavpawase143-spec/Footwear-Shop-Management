import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import { SalesAnalyticsView } from '@/components/reports/SalesAnalyticsView'
import * as reportsApi from '@/api/reports'
import type { ComparativeSalesOverviewDto, SalesOverviewDto } from '@/types/reports'

vi.mock('@/api/reports', () => ({
  getSalesOverview: vi.fn(),
  getSalesTrend: vi.fn(),
  getHourlyRush: vi.fn(),
  getSalesComparison: vi.fn()
}))

describe('SalesAnalyticsView Comparison Suite (Phase 5.1)', () => {
  const mockOverview: SalesOverviewDto = {
    tenantId: 'test-tenant',
    periodStart: '2026-11-01T00:00:00Z',
    periodEnd: '2026-11-26T23:59:59Z',
    totalInvoices: 10,
    grossBillingAmount: 15000,
    taxableSalesValue: 13000,
    discountTotal: 500,
    outputTaxTotal: 2000,
    totalRefunds: 800,
    additionalExchangesReceived: 200,
    netBillingValue: 14400,
    actualCollections: 12000,
    outstandingDueAmount: 3000,
    averageInvoiceValue: 1500,
    netBillingSemantics: 'TRANSACTION_PERIOD_NET_BILLING_ACTIVITY',
    cogsStatus: 'UNSUPPORTED_DATA_GAP',
    cogsMessage: 'Purchase cost is not tracked.',
    profitStatus: 'UNSUPPORTED_DATA_GAP',
    profitMessage: 'Profit cannot be calculated.'
  }

  const mockComparison: ComparativeSalesOverviewDto = {
    tenantId: 'test-tenant',
    comparisonMode: 'PREVIOUS_PERIOD',
    currentPeriodStart: '2026-11-01T00:00:00Z',
    currentPeriodEnd: '2026-11-26T23:59:59Z',
    comparisonPeriodStart: '2026-10-06T00:00:00Z',
    comparisonPeriodEnd: '2026-11-01T00:00:00Z',
    grossBilling: {
      currentValue: 15000,
      comparisonValue: 10000,
      absoluteDelta: 5000,
      percentageChange: 50.0,
      status: 'AVAILABLE'
    },
    invoiceCount: {
      currentValue: 10,
      comparisonValue: 8,
      absoluteDelta: 2,
      percentageChange: 25.0,
      status: 'AVAILABLE'
    },
    averageOrderValue: {
      currentValue: 1500,
      comparisonValue: 1250,
      absoluteDelta: 250,
      percentageChange: 20.0,
      status: 'AVAILABLE'
    },
    actualCollections: {
      currentValue: 12000,
      comparisonValue: 0,
      absoluteDelta: 12000,
      percentageChange: null,
      status: 'NEW_ACTIVITY'
    },
    netBillingValue: {
      currentValue: 14400,
      comparisonValue: 14400,
      absoluteDelta: 0,
      percentageChange: 0.0,
      status: 'NO_CHANGE'
    },
    currentTrend: [
      {
        periodBucket: '2026-11-01',
        invoiceCount: 2,
        grossBilling: 3000,
        taxableAmount: 2600,
        taxAmount: 400,
        paidAmount: 2500,
        dueAmount: 500
      }
    ],
    comparisonTrend: [
      {
        periodBucket: '2026-10-06',
        invoiceCount: 1,
        grossBilling: 1500,
        taxableAmount: 1300,
        taxAmount: 200,
        paidAmount: 1500,
        dueAmount: 0
      }
    ],
    netBillingSemantics: 'TRANSACTION_PERIOD_NET_BILLING_ACTIVITY'
  }

  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(reportsApi.getSalesOverview).mockResolvedValue(mockOverview)
    vi.mocked(reportsApi.getSalesTrend).mockResolvedValue([])
    vi.mocked(reportsApi.getHourlyRush).mockResolvedValue([])
    vi.mocked(reportsApi.getSalesComparison).mockResolvedValue(mockComparison)
  })

  it('1. Renders default SalesAnalyticsView with Comparison Off active', async () => {
    render(<SalesAnalyticsView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Period Comparison:')).toBeInTheDocument()
      expect(screen.getByText('Comparison Off')).toBeInTheDocument()
      expect(screen.getByText('Previous Period (PoP)')).toBeInTheDocument()
    })

    // Standard overview KPIs should be present
    expect(screen.getAllByText('Gross Billing').length).toBeGreaterThanOrEqual(1)
  })

  it('2. Switching to Previous Period (PoP) triggers API and displays comparative KPI cards', async () => {
    render(<SalesAnalyticsView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Previous Period (PoP)')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('Previous Period (PoP)'))

    await waitFor(() => {
      expect(reportsApi.getSalesComparison).toHaveBeenCalledWith('2026-11-01', '2026-11-26', 'PREVIOUS_PERIOD')
    })

    // Growth percentage badge (+50.00%)
    await waitFor(() => {
      expect(screen.getByText('+50.00%')).toBeInTheDocument()
    })

    // New Activity badge (Collections had 0 baseline, so NEW_ACTIVITY without misleading +100%)
    expect(screen.getByText('New Activity')).toBeInTheDocument()

    // No Change badge (Net billing had 0 delta)
    expect(screen.getByText('0.00% (No Change)')).toBeInTheDocument()
  })

  it('3. Dual Trend Overlay renders day-by-day comparison between periods', async () => {
    render(<SalesAnalyticsView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Previous Period (PoP)')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('Previous Period (PoP)'))

    await waitFor(() => {
      expect(screen.getByText('Dual Trend Overlay')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('Dual Trend Overlay'))

    // Day 1 row in comparison table
    expect(screen.getByText('Day 1')).toBeInTheDocument()
    expect(screen.getAllByText('2026-11-01').length).toBeGreaterThanOrEqual(1)
    expect(screen.getAllByText(/2026-10-06/).length).toBeGreaterThanOrEqual(1)
  })

  it('4. Handles comparison error gracefully without crashing overview', async () => {
    vi.mocked(reportsApi.getSalesComparison).mockRejectedValueOnce({
      response: { data: { message: 'Comparison service unavailable' } }
    })

    render(<SalesAnalyticsView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Previous Period (PoP)')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('Previous Period (PoP)'))

    await waitFor(() => {
      expect(screen.getByText('Comparison service unavailable')).toBeInTheDocument()
    })

    // Base overview should still be visible
    expect(screen.getAllByText('Invoices').length).toBeGreaterThanOrEqual(1)
  })

  it('5. Marathi localization renders properly for comparison controls and badges', async () => {
    render(<SalesAnalyticsView startDate="2026-11-01" endDate="2026-11-26" lang="mr" />)

    await waitFor(() => {
      expect(screen.getByText('कालावधी तुलना:')).toBeInTheDocument()
      expect(screen.getByText('तुलना बंद')).toBeInTheDocument()
      expect(screen.getByText('मागील कालावधी')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('मागील कालावधी'))

    await waitFor(() => {
      expect(screen.getByText('नवीन नोंद')).toBeInTheDocument()
      expect(screen.getByText('0.00% (बदल नाही)')).toBeInTheDocument()
    })
  })
})
