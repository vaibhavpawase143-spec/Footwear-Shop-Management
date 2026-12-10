import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { ExpensesView } from '@/components/expense/ExpensesView'
import * as expenseApi from '@/api/expense'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/expense', () => ({
  getExpenses: vi.fn(),
  createExpense: vi.fn()
}))

vi.mock('@/api/reports', () => ({
  getLocations: vi.fn()
}))

describe('ExpensesView Component Test Suite (Phase B V31)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(expenseApi.getExpenses).mockResolvedValue([
      {
        id: 1,
        locationId: 1,
        locationName: 'Main Store',
        expenseNumber: 'EXP-20261207-0001',
        category: 'RENT',
        amount: 15000,
        expenseDate: '2026-12-07',
        paymentMethod: 'BANK_TRANSFER',
        description: 'December Shop Rent',
        recordedBy: 'owner'
      }
    ])
    vi.mocked(reportsApi.getLocations).mockResolvedValue([
      { id: 1, code: 'MAIN', name: 'Main Store', locationType: 'STORE', isDefault: true, isActive: true }
    ])
  })

  it('renders recorded expenses and submits a new expense', async () => {
    vi.mocked(expenseApi.createExpense).mockResolvedValueOnce({
      id: 2,
      locationId: 1,
      locationName: 'Main Store',
      expenseNumber: 'EXP-20261207-0002',
      category: 'UTILITIES',
      amount: 1200,
      expenseDate: '2026-12-07',
      paymentMethod: 'CASH',
      description: 'Electricity Bill',
      recordedBy: 'owner'
    })

    render(<ExpensesView />)

    await waitFor(() => {
      expect(screen.getByText('EXP-20261207-0001')).toBeInTheDocument()
      expect(screen.getByText('December Shop Rent')).toBeInTheDocument()
    })

    fireEvent.change(screen.getByLabelText('Expense Category'), { target: { value: 'UTILITIES' } })
    fireEvent.change(screen.getByPlaceholderText(/Description/i), { target: { value: 'Electricity Bill' } })
    fireEvent.click(screen.getByRole('button', { name: /Record Expense/i }))

    await waitFor(() => {
      expect(expenseApi.createExpense).toHaveBeenCalledWith(
        expect.objectContaining({
          category: 'UTILITIES',
          description: 'Electricity Bill'
        })
      )
    })
  })
})
