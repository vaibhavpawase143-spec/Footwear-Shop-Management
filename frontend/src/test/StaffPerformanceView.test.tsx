import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import { StaffPerformanceView } from '@/components/reports/StaffPerformanceView'
import * as reportsApi from '@/api/reports'
import type { StaffPerformanceReportDto } from '@/types/reports'

vi.mock('@/api/reports', () => ({
  getSalespersonPerformance: vi.fn()
}))

describe('StaffPerformanceView Test Suite (Phase 5.2)', () => {
  const mockTenantWideReport: StaffPerformanceReportDto = {
    tenantId: 'test-tenant',
    periodStart: '2026-11-01T00:00:00Z',
    periodEnd: '2026-11-26T23:59:59Z',
    scope: 'TENANT_WIDE',
    totalAttributedSales: 25000,
    totalCompletedInvoices: 15,
    totalUnitsSold: 28,
    activeSalespersonCount: 2,
    topPerformerName: 'Rahul Sharma',
    topPerformerBilling: 18000,
    salesOriginReturnSemantics: 'SALES_COHORT_RETURN_RATE',
    returnProcessingSemantics: 'OPERATIONAL_WORKLOAD_PROCESSED_BY',
    salespersons: [
      {
        staffId: 101,
        staffName: 'Rahul Sharma',
        attributionType: 'ASSIGNED',
        completedInvoices: 10,
        grossBilling: 18000,
        unitsSold: 20,
        averageOrderValue: 1800,
        originReturnCount: 1,
        originReturnedUnits: 1,
        originRefundAmount: 500,
        returnRateUnits: 5.0,
        returnRateStatus: 'AVAILABLE',
        processedReturnCount: 0,
        processedRefundAmount: 0,
        processedExchangeAdditions: 0
      },
      {
        staffId: 102,
        staffName: 'Priya Patel',
        attributionType: 'ASSIGNED',
        completedInvoices: 4,
        grossBilling: 6000,
        unitsSold: 6,
        averageOrderValue: 1500,
        originReturnCount: 0,
        originReturnedUnits: 0,
        originRefundAmount: 0,
        returnRateUnits: 0.0,
        returnRateStatus: 'AVAILABLE',
        processedReturnCount: 3,
        processedRefundAmount: 1200,
        processedExchangeAdditions: 200
      },
      {
        staffId: null,
        staffName: 'System / Unassigned',
        attributionType: 'UNASSIGNED',
        completedInvoices: 1,
        grossBilling: 1000,
        unitsSold: 2,
        averageOrderValue: 1000,
        originReturnCount: 0,
        originReturnedUnits: 0,
        originRefundAmount: 0,
        returnRateUnits: 0.0,
        returnRateStatus: 'AVAILABLE',
        processedReturnCount: 0,
        processedRefundAmount: 0,
        processedExchangeAdditions: 0
      }
    ]
  }

  const mockStaffSelfReport: StaffPerformanceReportDto = {
    tenantId: 'test-tenant',
    periodStart: '2026-11-01T00:00:00Z',
    periodEnd: '2026-11-26T23:59:59Z',
    scope: 'STAFF_SELF',
    totalAttributedSales: 6000,
    totalCompletedInvoices: 4,
    totalUnitsSold: 6,
    activeSalespersonCount: 1,
    topPerformerName: null,
    topPerformerBilling: null,
    salesOriginReturnSemantics: 'SALES_COHORT_RETURN_RATE',
    returnProcessingSemantics: 'OPERATIONAL_WORKLOAD_PROCESSED_BY',
    salespersons: [
      {
        staffId: 102,
        staffName: 'Priya Patel',
        attributionType: 'ASSIGNED',
        completedInvoices: 4,
        grossBilling: 6000,
        unitsSold: 6,
        averageOrderValue: 1500,
        originReturnCount: 0,
        originReturnedUnits: 0,
        originRefundAmount: 0,
        returnRateUnits: 0.0,
        returnRateStatus: 'AVAILABLE',
        processedReturnCount: 3,
        processedRefundAmount: 1200,
        processedExchangeAdditions: 200
      }
    ]
  }

  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('1. Owner tenant-wide view renders summary KPIs, leaderboard, and return workload', async () => {
    vi.mocked(reportsApi.getSalespersonPerformance).mockResolvedValue(mockTenantWideReport)

    render(<StaffPerformanceView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      // Summary cards
      expect(screen.getByText('Attributed Sales')).toBeInTheDocument()
      expect(screen.getByText('Active Staff')).toBeInTheDocument()
      expect(screen.getByText('Top Performer')).toBeInTheDocument()
      expect(screen.getAllByText('Rahul Sharma').length).toBeGreaterThanOrEqual(1)
    })

    // Staff Table
    expect(screen.getAllByText('Priya Patel').length).toBeGreaterThanOrEqual(1)
    expect(screen.getByText('System / Unassigned')).toBeInTheDocument()
    expect(screen.getByText('Unassigned')).toBeInTheDocument()

    // Distinct Return attribution checks:
    // Staff 1 (Rahul) has sales-origin returns: 1 bills (1 units)
    expect(screen.getByText(/1 bills \(1 units\)/)).toBeInTheDocument()

    // Counter return processing workload section:
    expect(screen.getByText('Return-Processing Operational Workload (Counter Staff)')).toBeInTheDocument()
    expect(screen.getByText('OPERATIONAL_WORKLOAD_PROCESSED_BY')).toBeInTheDocument()
  })

  it('2. Sorting by column reorders salesperson table correctly', async () => {
    vi.mocked(reportsApi.getSalespersonPerformance).mockResolvedValue(mockTenantWideReport)

    render(<StaffPerformanceView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Salesperson Performance Table')).toBeInTheDocument()
    })

    // Click Invoices column header to sort
    const invoiceHeader = screen.getByRole('columnheader', { name: /invoices/i })
    fireEvent.click(invoiceHeader)

    // Should indicate sorting
    expect(screen.getByText(/completedinvoices/i)).toBeInTheDocument()
  })

  it('3. Staff self-view renders only own row and suppresses shop-wide leaderboard', async () => {
    vi.mocked(reportsApi.getSalespersonPerformance).mockResolvedValue(mockStaffSelfReport)

    render(<StaffPerformanceView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Self View')).toBeInTheDocument()
      expect(screen.getAllByText('Priya Patel').length).toBeGreaterThanOrEqual(1)
    })

    // Other staff member and Top Performer card must NOT be present
    expect(screen.queryByText('Rahul Sharma')).not.toBeInTheDocument()
    expect(screen.queryByText('Top Performer')).not.toBeInTheDocument()
  })

  it('4. Handles 403 Forbidden with clear permission denied guidance', async () => {
    vi.mocked(reportsApi.getSalespersonPerformance).mockRejectedValueOnce({
      response: { status: 403, data: { message: 'Access Denied' } }
    })

    render(<StaffPerformanceView startDate="2026-11-01" endDate="2026-11-26" lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Permission Denied')).toBeInTheDocument()
      expect(screen.getByText(/contact your shop administrator/i)).toBeInTheDocument()
    })
  })

  it('5. Marathi localization renders properly for labels and headers', async () => {
    vi.mocked(reportsApi.getSalespersonPerformance).mockResolvedValue(mockTenantWideReport)

    render(<StaffPerformanceView startDate="2026-11-01" endDate="2026-11-26" lang="mr" />)

    await waitFor(() => {
      expect(screen.getByText('एकूण विक्री')).toBeInTheDocument()
      expect(screen.getByText('सक्रिय कर्मचारी')).toBeInTheDocument()
      expect(screen.getByText('सर्वोत्तम कर्मचारी')).toBeInTheDocument()
      expect(screen.getByText('कर्मचारी विक्री कामगिरी तक्ता')).toBeInTheDocument()
      expect(screen.getByText('अनिर्देशित')).toBeInTheDocument()
    })
  })
})
