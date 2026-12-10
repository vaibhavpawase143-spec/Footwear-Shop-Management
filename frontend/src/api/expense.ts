import { apiClient } from './client'
import type { ApiResponse } from '@/types'
import type { StoreExpenseDto, CreateExpenseRequest } from '@/types/expense'

export async function getExpenses(locationId?: number): Promise<StoreExpenseDto[]> {
  const res = await apiClient.get<ApiResponse<StoreExpenseDto[]>>('/expenses', {
    params: locationId ? { locationId } : undefined
  })
  return res.data.data || []
}

export async function createExpense(payload: CreateExpenseRequest): Promise<StoreExpenseDto> {
  const res = await apiClient.post<ApiResponse<StoreExpenseDto>>('/expenses', payload)
  return res.data.data
}
