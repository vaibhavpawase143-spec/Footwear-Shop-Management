export interface StoreExpenseDto {
  id: number
  locationId: number
  locationName: string
  expenseNumber: string
  category: string
  amount: number
  expenseDate: string
  paymentMethod: string
  description: string
  referenceNumber?: string
  recordedBy: string
  createdAt?: string
}

export interface CreateExpenseRequest {
  locationId?: number
  category: string
  amount: number
  expenseDate?: string
  paymentMethod?: string
  description: string
  referenceNumber?: string
}
