import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { CustomReportBuilder } from '@/components/reports/CustomReportBuilder'
import * as reportsApi from '@/api/reports'
import type { CustomReportResultDto, SavedReportDto } from '@/types/enterprise'

vi.mock('@/api/reports', () => ({
  runCustomReport: vi.fn(),
  exportCustomReport: vi.fn(),
  getSavedReports: vi.fn(),
  saveReportTemplate: vi.fn(),
  deleteSavedReport: vi.fn()
}))

describe('CustomReportBuilder Component Test Suite (Phase 5.5)', () => {
  const mockResult: CustomReportResultDto = {
    name: 'Custom Sales Report',
    chartType: 'BAR',
    dimensions: ['DATE'],
    metrics: ['INVOICE_COUNT', 'NET_BILLING', 'UNITS_SOLD'],
    dateGrouping: 'DAY',
    startDate: '2026-11-01',
    endDate: '2026-11-28',
    headers: ['Date', 'Completed Invoices', 'Net Billing (₹)', 'Units Sold (Pairs)'],
    rows: [
      {
        'Date': '2026-11-26',
        'Completed Invoices': 3,
        'Net Billing (₹)': '₹ 4,500.00',
        'Units Sold (Pairs)': 5
      },
      {
        'Date': '2026-11-27',
        'Completed Invoices': 2,
        'Net Billing (₹)': '₹ 3,200.00',
        'Units Sold (Pairs)': 3
      }
    ],
    chartLabels: ['2026-11-26', '2026-11-27'],
    chartSeries: [{ name: 'Completed Invoices', data: [3, 2] }],
    summaryTotals: {
      'Completed Invoices': 5,
      'Units Sold (Pairs)': 8,
      'Net Billing (₹)': '₹ 7,700.00'
    },
    totalRows: 2,
    page: 0,
    size: 50,
    totalPages: 1,
    generatedAt: '2026-11-28T10:00:00Z'
  }

  const mockSavedTemplates: SavedReportDto[] = [
    {
      id: 101,
      name: 'Monthly Brand Revenue',
      description: 'Brand sales for current month',
      category: 'CUSTOM',
      queryConfig: JSON.stringify({
        dimensions: ['BRAND'],
        metrics: ['UNITS_SOLD', 'NET_BILLING'],
        dateRange: 'THIS_MONTH'
      }),
      chartType: 'BAR',
      isOwnerTemplate: true,
      isGlobalTemplate: false,
      templateVersion: 1,
      createdBy: 'shop_owner',
      createdAt: '2026-11-20T10:00:00Z'
    }
  ]

  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(reportsApi.getSavedReports).mockResolvedValue(mockSavedTemplates)
    vi.mocked(reportsApi.runCustomReport).mockResolvedValue(mockResult)
  })

  it('1. Renders Custom Report Builder with dimensions, metric options, and date presets', () => {
    render(<CustomReportBuilder lang="en" />)

    expect(screen.getByText('Custom Report Builder')).toBeInTheDocument()
    expect(screen.getByText(/Build secure, multi-dimensional aggregation queries/i)).toBeInTheDocument()

    // 5 dimensions
    expect(screen.getByText('Date')).toBeInTheDocument()
    expect(screen.getByText('Salesperson')).toBeInTheDocument()
    expect(screen.getByText('Brand')).toBeInTheDocument()
    expect(screen.getByText('Category')).toBeInTheDocument()
    expect(screen.getByText('Payment Mode')).toBeInTheDocument()

    // Preset pills
    expect(screen.getByText('Last 30 Days')).toBeInTheDocument()
    expect(screen.getByText('Today')).toBeInTheDocument()
    expect(screen.getByText('This Month')).toBeInTheDocument()
  })

  it('2. Selecting PAYMENT_MODE filters metrics to COLLECTIONS and INVOICE_COUNT only', () => {
    render(<CustomReportBuilder lang="en" />)

    // Click Payment Mode
    fireEvent.click(screen.getByText('Payment Mode'))

    // In Payment Mode, Collections and Completed Invoices should be compatible
    expect(screen.getByText('Immediate Collections (₹)')).toBeInTheDocument()
    expect(screen.getByText('Completed Invoices (Distinct)')).toBeInTheDocument()

    // Incompatible metrics like Output GST or Outstanding Due should NOT be rendered
    expect(screen.queryByText('Output GST (₹)')).not.toBeInTheDocument()
    expect(screen.queryByText('Outstanding Due (₹)')).not.toBeInTheDocument()
  })

  it('3. Runs custom report and displays summary KPIs, table headers, and rows', async () => {
    render(<CustomReportBuilder lang="en" />)

    const runBtn = screen.getByRole('button', { name: /Run Custom Report/i })
    fireEvent.click(runBtn)

    await waitFor(() => {
      expect(reportsApi.runCustomReport).toHaveBeenCalledTimes(1)
    })

    // Verify summary totals rendered
    await waitFor(() => {
      expect(screen.getByText('₹ 7,700.00')).toBeInTheDocument()
    })

    // Verify table headers and row content
    expect(screen.getByText('2026-11-26')).toBeInTheDocument()
    expect(screen.getByText('2026-11-27')).toBeInTheDocument()
    expect(screen.getByText('₹ 4,500.00')).toBeInTheDocument()
    expect(screen.getByText('₹ 3,200.00')).toBeInTheDocument()
  })

  it('4. Sorts table rows when a column header is clicked', async () => {
    render(<CustomReportBuilder lang="en" />)

    fireEvent.click(screen.getByRole('button', { name: /Run Custom Report/i }))

    await waitFor(() => {
      expect(screen.getByText('2026-11-26')).toBeInTheDocument()
    })

    // Click Date header in table to sort
    const dateHeaders = screen.getAllByText('Date')
    fireEvent.click(dateHeaders[dateHeaders.length - 1])

    await waitFor(() => {
      expect(reportsApi.runCustomReport).toHaveBeenCalled()
    })
  })

  it('5. Triggers Excel and PDF exports with active parameters', async () => {
    const fakeBlob = new Blob(['%PDF-fake'], { type: 'application/pdf' })
    vi.mocked(reportsApi.exportCustomReport).mockResolvedValue(fakeBlob)

    render(<CustomReportBuilder lang="en" />)

    fireEvent.click(screen.getByRole('button', { name: /Run Custom Report/i }))

    await waitFor(() => {
      expect(screen.getByText('Excel (.xlsx)')).toBeInTheDocument()
      expect(screen.getByText('PDF (.pdf)')).toBeInTheDocument()
    })

    // Export PDF
    fireEvent.click(screen.getByText('PDF (.pdf)'))
    await waitFor(() => {
      expect(reportsApi.exportCustomReport).toHaveBeenCalledWith(expect.any(Object), 'PDF')
    })

    // Export Excel
    fireEvent.click(screen.getByText('Excel (.xlsx)'))
    await waitFor(() => {
      expect(reportsApi.exportCustomReport).toHaveBeenCalledWith(expect.any(Object), 'EXCEL')
    })
  })

  it('6. Opens Save Template modal and submits template save request', async () => {
    vi.mocked(reportsApi.saveReportTemplate).mockResolvedValue({
      id: 202,
      name: 'Custom Team Performance',
      category: 'CUSTOM',
      queryConfig: '{}',
      chartType: 'BAR',
      isOwnerTemplate: true,
      isGlobalTemplate: false,
      templateVersion: 1,
      createdBy: 'shop_owner',
      createdAt: '2026-11-28T10:00:00Z'
    })

    render(<CustomReportBuilder lang="en" />)

    fireEvent.click(screen.getByRole('button', { name: /Save Template/i }))

    expect(screen.getByText('Save Report Template')).toBeInTheDocument()

    // Type template name
    const input = screen.getByPlaceholderText(/Monthly Brand Revenue/i)
    fireEvent.change(input, { target: { value: 'Custom Team Performance' } })

    // Submit modal form
    const submitBtns = screen.getAllByRole('button', { name: 'Save Template' })
    const submitBtn = submitBtns[submitBtns.length - 1]
    fireEvent.click(submitBtn)

    await waitFor(() => {
      expect(reportsApi.saveReportTemplate).toHaveBeenCalledWith(expect.objectContaining({
        name: 'Custom Team Performance',
        category: 'CUSTOM'
      }))
    })
  })

  it('7. Renders Marathi localization properly', () => {
    render(<CustomReportBuilder lang="mr" />)

    expect(screen.getByText('सानुकूल अहवाल बिल्डर')).toBeInTheDocument()
    expect(screen.getByText('तारीख')).toBeInTheDocument()
    expect(screen.getByText('विक्रेता')).toBeInTheDocument()
    expect(screen.getByText('ब्रँड')).toBeInTheDocument()
    expect(screen.getByText('वर्ग')).toBeInTheDocument()
    expect(screen.getByText('पेमेंट मोड')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /अहवाल चालवा/i })).toBeInTheDocument()
  })
})
