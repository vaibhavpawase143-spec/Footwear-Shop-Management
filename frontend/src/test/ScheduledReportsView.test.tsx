import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { ScheduledReportsView } from '@/components/reports/ScheduledReportsView'
import * as reportsApi from '@/api/reports'
import type { ScheduledReportDto } from '@/types/enterprise'

vi.mock('@/api/reports', () => ({
  getScheduledReports: vi.fn(),
  createScheduledReport: vi.fn(),
  deleteScheduledReport: vi.fn(),
  runScheduledReportNow: vi.fn(),
  getSavedReports: vi.fn()
}))

describe('ScheduledReportsView Component Test Suite (Phase 5.4)', () => {
  const mockSchedules: ScheduledReportDto[] = [
    {
      id: 1,
      reportName: 'Daily Sales Overview',
      frequency: 'DAILY',
      deliveryTimeIst: '09:00',
      recipientEmail: 'owner@store.com',
      exportFormat: 'PDF',
      isActive: true,
      nextRunAt: '2026-11-28T03:30:00Z',
      lastRunAt: '2026-11-27T03:30:00Z',
      lastStatus: 'SUCCESS',
      lastError: undefined
    },
    {
      id: 2,
      reportName: 'Product Performance',
      frequency: 'WEEKLY',
      deliveryTimeIst: '18:00',
      recipientEmail: 'manager@store.com',
      exportFormat: 'EXCEL',
      isActive: true,
      nextRunAt: '2026-11-30T12:30:00Z',
      lastRunAt: '2026-11-23T12:30:00Z',
      lastStatus: 'FAILED',
      lastError: 'SMTP delivery timeout'
    }
  ]

  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(reportsApi.getScheduledReports).mockResolvedValue(mockSchedules)
    vi.mocked(reportsApi.getSavedReports).mockResolvedValue([
      {
        id: 42,
        name: 'Top Margin Sneakers',
        category: 'CUSTOM',
        queryConfig: '{"reportType":"SALES"}',
        chartType: 'TABLE',
        createdAt: '2026-12-01T10:00:00Z'
      }
    ])
  })

  it('1. Renders scheduled reports list with IST delivery times, format badges, and execution status', async () => {
    render(<ScheduledReportsView lang="en" />)

    expect(screen.getByText(/Automated Scheduled Report Delivery/i)).toBeInTheDocument()

    await waitFor(() => {
      expect(screen.getByText('Daily Sales Overview')).toBeInTheDocument()
      expect(screen.getByText('Product Performance')).toBeInTheDocument()
    })

    // Badges & Frequency
    expect(screen.getByText('DAILY')).toBeInTheDocument()
    expect(screen.getByText('WEEKLY')).toBeInTheDocument()
    expect(screen.getByText('09:00')).toBeInTheDocument()
    expect(screen.getByText('18:00')).toBeInTheDocument()

    // Last Status
    expect(screen.getByText('SUCCESS')).toBeInTheDocument()
    expect(screen.getByText('FAILED')).toBeInTheDocument()
    expect(screen.getByText('SMTP delivery timeout')).toBeInTheDocument()
  })

  it('2. Renders empty state message when no schedules are configured', async () => {
    vi.mocked(reportsApi.getScheduledReports).mockResolvedValueOnce([])
    render(<ScheduledReportsView lang="en" />)

    await waitFor(() => {
      expect(screen.getByText(/No scheduled reports configured yet/i)).toBeInTheDocument()
    })
  })

  it('3. Opens New Schedule modal and creates a schedule successfully', async () => {
    vi.mocked(reportsApi.createScheduledReport).mockResolvedValueOnce({
      id: 3,
      reportName: 'Inventory Valuation',
      frequency: 'DAILY',
      deliveryTimeIst: '10:00',
      recipientEmail: 'new@store.com',
      exportFormat: 'PDF',
      isActive: true,
      lastStatus: 'PENDING'
    })

    render(<ScheduledReportsView lang="en" />)

    const newBtn = screen.getByRole('button', { name: /New Schedule/i })
    fireEvent.click(newBtn)

    expect(screen.getByText(/Create Automated Scheduled Report/i)).toBeInTheDocument()

    // Fill email
    const emailInput = screen.getByPlaceholderText('owner@store.com')
    fireEvent.change(emailInput, { target: { value: 'new@store.com' } })

    const saveBtn = screen.getByRole('button', { name: /Save Schedule/i })
    fireEvent.click(saveBtn)

    await waitFor(() => {
      expect(reportsApi.createScheduledReport).toHaveBeenCalledWith(
        expect.objectContaining({
          recipientEmail: 'new@store.com'
        })
      )
    })
  })

  it('4. Triggers manual Run Now execution on button click', async () => {
    vi.mocked(reportsApi.runScheduledReportNow).mockResolvedValueOnce({
      scheduleId: 1,
      reportName: 'Daily Sales Overview',
      status: 'SUCCESS',
      recipientEmail: 'owner@store.com',
      message: 'Report executed and delivered successfully',
      executedAt: '2026-11-27T10:00:00Z'
    })

    render(<ScheduledReportsView lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Daily Sales Overview')).toBeInTheDocument()
    })

    const runNowButtons = screen.getAllByRole('button', { name: /Run Now/i })
    fireEvent.click(runNowButtons[0])

    await waitFor(() => {
      expect(reportsApi.runScheduledReportNow).toHaveBeenCalledWith(1)
      expect(screen.getByText(/Report executed and delivered successfully/i)).toBeInTheDocument()
    })
  })

  it('5. Prompts confirmation and deletes schedule on delete button click', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    vi.mocked(reportsApi.deleteScheduledReport).mockResolvedValueOnce()

    render(<ScheduledReportsView lang="en" />)

    await waitFor(() => {
      expect(screen.getByText('Daily Sales Overview')).toBeInTheDocument()
    })

    const deleteButtons = screen.getAllByTitle('Delete schedule')
    fireEvent.click(deleteButtons[0])

    await waitFor(() => {
      expect(reportsApi.deleteScheduledReport).toHaveBeenCalledWith(1)
    })
  })

  it('6. Renders Marathi localization properly', async () => {
    render(<ScheduledReportsView lang="mr" />)

    expect(screen.getByText(/स्वयंचलित अहवाल वितरण/i)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /नवीन शेड्युल/i })).toBeInTheDocument()
  })

  it('7. Allows selecting CUSTOM category and a Saved Custom Report template (Phase 5.11)', async () => {
    vi.mocked(reportsApi.createScheduledReport).mockResolvedValueOnce({
      id: 9,
      reportId: 42,
      reportName: 'Top Margin Sneakers',
      frequency: 'DAILY',
      deliveryTimeIst: '09:00',
      recipientEmail: 'custom@store.com',
      exportFormat: 'PDF',
      isActive: true,
      lastStatus: 'PENDING'
    })

    render(<ScheduledReportsView lang="en" />)
    await waitFor(() => {
      expect(reportsApi.getSavedReports).toHaveBeenCalled()
    })

    fireEvent.click(screen.getByRole('button', { name: /New Schedule/i }))
    const categorySelect = screen.getByLabelText(/Report Category/i)
    expect(screen.getByRole('option', { name: /Purchases & GRN Summary/i })).toBeInTheDocument()
    fireEvent.change(categorySelect, { target: { value: 'CUSTOM' } })

    const templateSelect = screen.getByLabelText(/Saved Custom Report Template/i)
    expect(templateSelect).toHaveValue('42')

    fireEvent.change(screen.getByPlaceholderText('owner@store.com'), {
      target: { value: 'custom@store.com' }
    })
    fireEvent.click(screen.getByRole('button', { name: /Save Schedule/i }))

    await waitFor(() => {
      expect(reportsApi.createScheduledReport).toHaveBeenCalledWith(
        expect.objectContaining({
          reportId: 42,
          reportName: 'Top Margin Sneakers',
          recipientEmail: 'custom@store.com'
        })
      )
    })
  })
})
