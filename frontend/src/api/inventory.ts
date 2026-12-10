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

export async function fetchInventory(page = 0, size = 20, locationId?: number): Promise<PaginatedData<InventoryDto>> {
  const locParam = locationId ? `&locationId=${locationId}` : ''
  const response = await apiClient.get<ApiResponse<PaginatedData<InventoryDto>>>(
    `/inventory?page=${page}&size=${size}${locParam}`
  )
  return response.data.data
}

export async function fetchProductInventory(productId: number): Promise<InventoryDto[]> {
  const response = await apiClient.get<ApiResponse<InventoryDto[]>>(`/inventory/products/${productId}`)
  return response.data.data
}

export async function fetchLowStock(locationId?: number): Promise<InventoryDto[]> {
  const response = await apiClient.get<ApiResponse<InventoryDto[]>>('/inventory/low-stock', {
    params: locationId ? { locationId } : undefined
  })
  return response.data.data
}

export async function fetchOutOfStock(locationId?: number): Promise<InventoryDto[]> {
  const response = await apiClient.get<ApiResponse<InventoryDto[]>>('/inventory/out-of-stock', {
    params: locationId ? { locationId } : undefined
  })
  return response.data.data
}

export async function fetchInventorySummary(locationId?: number): Promise<InventorySummaryDto> {
  const response = await apiClient.get<ApiResponse<InventorySummaryDto>>('/inventory/summary', {
    params: locationId ? { locationId } : undefined
  })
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

export async function fetchStockAdjustments(search?: string, page = 0, size = 20): Promise<PaginatedData<StockAdjustmentDto>> {
  const params = new URLSearchParams({ page: page.toString(), size: size.toString() })
  if (search?.trim()) {
    params.append('search', search.trim())
  }
  const response = await apiClient.get<ApiResponse<PaginatedData<StockAdjustmentDto>>>(
    `/inventory/adjustments?${params.toString()}`
  )
  return response.data.data
}

export async function fetchStockAdjustmentById(id: number): Promise<StockAdjustmentDto> {
  const response = await apiClient.get<ApiResponse<StockAdjustmentDto>>(`/inventory/adjustments/${id}`)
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
