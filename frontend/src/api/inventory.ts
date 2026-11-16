import { apiClient } from './client'
import type { ApiResponse, PaginatedData } from '@/types'
import type {
  InventoryDto,
  OpeningStockRequest,
  StockInRequest,
  StockOutRequest,
  StockAdjustmentRequest,
  StockAdjustmentDto,
  StockMovementDto,
  InventorySummaryDto
} from '@/types/inventory'

export async function fetchInventory(page = 0, size = 20): Promise<PaginatedData<InventoryDto>> {
  const response = await apiClient.get<ApiResponse<PaginatedData<InventoryDto>>>(
    `/inventory?page=${page}&size=${size}`
  )
  return response.data.data
}

export async function fetchProductInventory(productId: number): Promise<InventoryDto[]> {
  const response = await apiClient.get<ApiResponse<InventoryDto[]>>(`/inventory/products/${productId}`)
  return response.data.data
}

export async function fetchLowStock(): Promise<InventoryDto[]> {
  const response = await apiClient.get<ApiResponse<InventoryDto[]>>('/inventory/low-stock')
  return response.data.data
}

export async function fetchOutOfStock(): Promise<InventoryDto[]> {
  const response = await apiClient.get<ApiResponse<InventoryDto[]>>('/inventory/out-of-stock')
  return response.data.data
}

export async function fetchInventorySummary(): Promise<InventorySummaryDto> {
  const response = await apiClient.get<ApiResponse<InventorySummaryDto>>('/inventory/summary')
  return response.data.data
}

export async function setOpeningStock(data: OpeningStockRequest): Promise<InventoryDto> {
  const response = await apiClient.post<ApiResponse<InventoryDto>>('/inventory/opening-stock', data)
  return response.data.data
}

export async function stockIn(data: StockInRequest): Promise<InventoryDto> {
  const response = await apiClient.post<ApiResponse<InventoryDto>>('/inventory/stock-in', data)
  return response.data.data
}

export async function stockOut(data: StockOutRequest): Promise<InventoryDto> {
  const response = await apiClient.post<ApiResponse<InventoryDto>>('/inventory/stock-out', data)
  return response.data.data
}

export async function adjustStock(data: StockAdjustmentRequest): Promise<StockAdjustmentDto> {
  const response = await apiClient.post<ApiResponse<StockAdjustmentDto>>('/inventory/adjustments', data)
  return response.data.data
}

export async function fetchStockMovements(page = 0, size = 20): Promise<PaginatedData<StockMovementDto>> {
  const response = await apiClient.get<ApiResponse<PaginatedData<StockMovementDto>>>(
    `/inventory/movements?page=${page}&size=${size}`
  )
  return response.data.data
}

export async function fetchVariantMovements(variantId: number): Promise<StockMovementDto[]> {
  const response = await apiClient.get<ApiResponse<StockMovementDto[]>>(`/inventory/movements/variants/${variantId}`)
  return response.data.data
}

