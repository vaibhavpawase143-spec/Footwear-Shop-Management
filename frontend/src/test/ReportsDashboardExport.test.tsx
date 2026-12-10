import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import { ReportsDashboard } from '@/components/reports/ReportsDashboard'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/reports', () => ({
  getPerformanceScore: vi.fn(),
  getCategoryReport: vi.fn(),
  runCustomReport: vi.fn(),
  exportCustomReport: vi.fn(),
  getStaffReportPermissions: vi.fn(),
  saveStaffReportPermission: vi.fn(),
  exportReportExcel: vi.fn(),
  exportReportPdf: vi.fn(),
}))

describe('ReportsDashboard Export Integration Test Suite', () => {
  beforeEach(() => {
    vi.clearAllMocks()

    // Mock URL.createObjectURL and URL.revokeObjectURL
    global.URL.createObjectURL = vi.fn(() => 'blob:mock-url')
    global.URL.revokeObjectURL = vi.fn()
    window.alert = vi.fn()

    vi.mocked(reportsApi.getPerformanceScore).mockResolvedValue({
      scoreDate: '2026-11-24',
      totalScore: 88,
      salesScore: 23,
      profitScore: 18,
      inventoryScore: 22,
      customerScore: 17,
      expenseScore: 8,
      scoreChange: 2,
      alert5PercentDrop: false,
    } as any)

    vi.mocked(reportsApi.getCategoryReport).mockResolvedValue({
      category: 'SALES',
      period: 'All Time',
      generatedAt: '2026-11-24T16:00:00Z',
      summaryMetrics: {
        'Total Transactions': 12,
        'Total Sales Revenue': '₹ 18,500.00',
      },
      tableHeaders: ['Sale Number', 'Date', 'Customer', 'Items Count', 'Total Amount (₹)', 'Status'],
      tableRows: [
        {
          'Sale Number': 'POS-001',
          'Date': '2026-11-24',
          'Customer': 'Walk-in',
          'Items Count': 2,
          'Total Amount (₹)': '₹ 1,500.00',
          'Status': 'COMPLETED',
        },
      ],
    } as any)
  })

  it('renders Export Excel and Export PDF buttons on report card', async () => {
    render(<ReportsDashboard />)

    await waitFor(() => {
      expect(screen.getByText('Excel (.xlsx)')).toBeInTheDocument()
      expect(screen.getByText('PDF')).toBeInTheDocument()
    })
  })

  it('triggers Excel export download on clicking Excel button', async () => {
    const mockBlob = new Blob(['mock excel'], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    vi.mocked(reportsApi.exportReportExcel).mockResolvedValue(mockBlob)

    render(<ReportsDashboard />)

    const excelBtn = await screen.findByText('Excel (.xlsx)')
    fireEvent.click(excelBtn)

    await waitFor(() => {
      expect(reportsApi.exportReportExcel).toHaveBeenCalledWith('SALES')
      expect(global.URL.createObjectURL).toHaveBeenCalledWith(mockBlob)
      expect(global.URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock-url')
    })
  })

  it('triggers PDF export download on clicking PDF button and revokes URL', async () => {
    const mockBlob = new Blob(['%PDF-1.4 mock'], { type: 'application/pdf' })
    vi.mocked(reportsApi.exportReportPdf).mockResolvedValue(mockBlob)

    render(<ReportsDashboard />)

    const pdfBtn = await screen.findByText('PDF')
    fireEvent.click(pdfBtn)

    await waitFor(() => {
      expect(reportsApi.exportReportPdf).toHaveBeenCalledWith('SALES')
      expect(global.URL.createObjectURL).toHaveBeenCalledWith(mockBlob)
      expect(global.URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock-url')
    })
  })

  it('handles export failure gracefully and alerts the user', async () => {
    vi.mocked(reportsApi.exportReportExcel).mockRejectedValue({
      response: { data: { message: 'Staff does not have permission to export reports' } },
    })

    render(<ReportsDashboard />)

    const excelBtn = await screen.findByText('Excel (.xlsx)')
    fireEvent.click(excelBtn)

    await waitFor(() => {
      expect(window.alert).toHaveBeenCalledWith('Staff does not have permission to export reports')
    })
  })
})
