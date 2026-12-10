import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { ReportsDashboard } from '@/components/reports/ReportsDashboard'
import { StaffPerformanceView } from '@/components/reports/StaffPerformanceView'
import { ProductCatalogAnalyticsView } from '@/components/reports/ProductCatalogAnalyticsView'
import { PlatformConsolidationView } from '@/components/reports/PlatformConsolidationView'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/reports', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/api/reports')>()
  return {
    ...actual,
    getPerformanceScore: vi.fn(),
    getCategoryReport: vi.fn(),
    getOperationalAlerts: vi.fn(),
    getCacheMetrics: vi.fn(),
    getSalespersonPerformance: vi.fn(),
    exportStaffPerformanceExcel: vi.fn(),
    exportStaffPerformancePdf: vi.fn(),
    getProductVelocity: vi.fn(),
    getProductSales: vi.fn(),
    getCatalogContribution: vi.fn(),
    exportContributionExcel: vi.fn(),
    exportContributionPdf: vi.fn(),
    getPlatformConsolidation: vi.fn(),
    exportPlatformConsolidationExcel: vi.fn(),
    exportPlatformConsolidationPdf: vi.fn()
  }
})

describe('Phase 5.8 Export Parity, Alerts & Cache Observability', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    window.URL.createObjectURL = vi.fn(() => 'blob:mock')
    window.URL.revokeObjectURL = vi.fn()
  })

  it('1. ReportsDashboard renders Operational Alerts and Cache Metrics panels for SHOP_OWNER', async () => {
    vi.mocked(reportsApi.getPerformanceScore).mockResolvedValue({
      totalScore: 85, salesScore: 22, profitScore: 16, inventoryScore: 22, customerScore: 17, expenseScore: 8,
      scoreDate: '2026-12-06', scoreChange: 2
    } as any)
    vi.mocked(reportsApi.getCategoryReport).mockResolvedValue({
      category: 'SALES', title: 'Sales', generatedAt: '2026-12-06T06:30:00Z', summaryMetrics: {}, rows: []
    } as any)
    vi.mocked(reportsApi.getOperationalAlerts).mockResolvedValue([
      {
        id: 'CRITICAL_LOW_STOCK',
        category: 'INVENTORY',
        severity: 'CRITICAL',
        titleEn: 'Low-Stock Velocity Risk',
        titleMr: 'कमी साठा धोका',
        messageEn: '2 active SKUs are out of stock.',
        messageMr: '२ उत्पादने संपली आहेत.',
        metricValue: '2 OOS',
        thresholdValue: '< 7 days',
        generatedAt: '2026-12-06T06:30:00Z'
      }
    ])
    vi.mocked(reportsApi.getCacheMetrics).mockResolvedValue({
      cacheEnabled: true,
      generationRegistryEntries: 4,
      loadSuccessCount: 12,
      loadFailureCount: 0,
      totalLoadDurationMs: 45,
      cacheInfrastructureErrorCount: 0,
      dbFallbackCount: 0,
      invalidationEventCount: 1,
      invalidationFailureCount: 0,
      tiers: {
        'reports:realtime': { hitCount: 8, missCount: 2, hitRate: 0.8, evictionCount: 0, estimatedSize: 2 }
      }
    })

    render(<ReportsDashboard currentUser={{ id: 1, username: 'owner', roles: ['ROLE_SHOP_OWNER'] } as any} />)

    await waitFor(() => {
      expect(screen.getByTestId('operational-alerts-panel')).toBeInTheDocument()
      expect(screen.getByText('Low-Stock Velocity Risk')).toBeInTheDocument()
      expect(screen.getByTestId('cache-metrics-panel')).toBeInTheDocument()
      expect(screen.getByText('ENABLED')).toBeInTheDocument()
    })
  })

  it('2. StaffPerformanceView triggers Excel and PDF exports', async () => {
    vi.mocked(reportsApi.getSalespersonPerformance).mockResolvedValue({
      tenantId: 't1',
      scope: 'TENANT_WIDE',
      totalAttributedSales: 5000,
      totalCompletedInvoices: 2,
      totalUnitsSold: 4,
      activeSalespersonCount: 1,
      topPerformerName: 'Amit',
      topPerformerBilling: 5000,
      salespersons: [
        {
          staffId: 10, staffName: 'Amit', attributionType: 'ASSIGNED',
          completedInvoices: 2, grossBilling: 5000, unitsSold: 4, averageOrderValue: 2500,
          originReturnCount: 0, originReturnedUnits: 0, originRefundAmount: 0,
          returnRateUnits: 0, returnRateStatus: 'AVAILABLE',
          processedReturnCount: 0, processedRefundAmount: 0, processedExchangeAdditions: 0
        }
      ]
    } as any)
    vi.mocked(reportsApi.exportStaffPerformanceExcel).mockResolvedValue(new Blob(['xlsx']))
    vi.mocked(reportsApi.exportStaffPerformancePdf).mockResolvedValue(new Blob(['pdf']))

    render(<StaffPerformanceView startDate="2026-12-01T00:00:00Z" endDate="2026-12-06T23:59:59Z" />)

    await waitFor(() => expect(screen.getByText('Export Excel')).toBeInTheDocument())
    fireEvent.click(screen.getByText('Export Excel'))
    fireEvent.click(screen.getByText('Export PDF'))

    await waitFor(() => {
      expect(reportsApi.exportStaffPerformanceExcel).toHaveBeenCalledTimes(1)
      expect(reportsApi.exportStaffPerformancePdf).toHaveBeenCalledTimes(1)
    })
  })

  it('3. ProductCatalogAnalyticsView and PlatformConsolidationView trigger contribution and platform exports', async () => {
    vi.mocked(reportsApi.getProductVelocity).mockResolvedValue([])
    vi.mocked(reportsApi.getProductSales).mockResolvedValue({ content: [] } as any)
    vi.mocked(reportsApi.getCatalogContribution).mockResolvedValue({
      totalGrossSales: 0, totalDiscountAmount: 0, totalNetSales: 0, totalUnitsSold: 0, totalInvoices: 0,
      brands: [], categories: [], topArticles: []
    } as any)
    vi.mocked(reportsApi.exportContributionExcel).mockResolvedValue(new Blob(['xlsx']))
    vi.mocked(reportsApi.exportPlatformConsolidationPdf).mockResolvedValue(new Blob(['pdf']))
    vi.mocked(reportsApi.getPlatformConsolidation).mockResolvedValue({
      startDate: '2026-11-01T00:00:00Z', endDate: '2026-12-06T00:00:00Z',
      totalActiveTenants: 1, matchedTenants: 1, totalInvoices: 0, totalUnitsSold: 0,
      totalGrossBilling: 0, totalDiscounts: 0, totalNetBilling: 0, totalCollections: 0,
      totalReturnsRefund: 0, totalOutstandingUdhari: 0, totalStockUnits: 0, totalStockRetailValuation: 0,
      tenants: [], page: 0, size: 20, totalElements: 0, totalPages: 0,
      unsupportedDataGaps: ['INTRA_TENANT_BRANCHES_NOT_MODELED_IN_V28'], generatedAt: '2026-12-06T00:00:00Z'
    })

    render(<ProductCatalogAnalyticsView />)
    await waitFor(() => expect(screen.getByText('Export Contribution Excel')).toBeInTheDocument())
    fireEvent.click(screen.getByText('Export Contribution Excel'))
    await waitFor(() => expect(reportsApi.exportContributionExcel).toHaveBeenCalledTimes(1))

    render(<PlatformConsolidationView />)
    await waitFor(() => expect(screen.getByText('PDF')).toBeInTheDocument())
    fireEvent.click(screen.getByText('PDF'))
    await waitFor(() => expect(reportsApi.exportPlatformConsolidationPdf).toHaveBeenCalledTimes(1))
  })
})
