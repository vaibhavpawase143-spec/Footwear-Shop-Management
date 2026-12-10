/**
 * Inventory & Stock Management Domain Types and API Contracts
 */

export interface InventoryDto {
  id: number
  variantId: number
  productId: number
  productName: string
  articleNumber: string
  brandName?: string
  sizeSystemCode: string
  sizeValue: string
  color: string
  sku: string
  barcode?: string
  sellingPrice: number
  mrp: number
  quantity: number
  lowStockThreshold: number
  status: 'IN_STOCK' | 'LOW_STOCK' | 'OUT_OF_STOCK'
  updatedAt: string
}

export interface OpeningStockRequest {
  variantId: number
  quantity: number
  lowStockThreshold?: number
  notes?: string
}

export interface StockInRequest {
  variantId: number
  quantity: number
  reason: string
  referenceNumber?: string
}

export interface StockOutRequest {
  variantId: number
  quantity: number
  reason: string
  referenceNumber?: string
}

export interface StockAdjustmentItemRequest {
  variantId: number
  physicalQuantity: number
  notes?: string
}

export interface StockAdjustmentRequest {
  adjustmentType: string
  reason: string
  notes?: string
  items: StockAdjustmentItemRequest[]
}

export interface StockAdjustmentItemDto {
  id: number
  variantId: number
  productName: string
  articleNumber: string
  sizeValue: string
  color: string
  sku: string
  systemQuantity: number
  physicalQuantity: number
  differenceQuantity: number
  notes?: string
}

export interface StockAdjustmentDto {
  id: number
  adjustmentNumber: string
  adjustmentType: string
  reason: string
  notes?: string
  status: string
  performedBy: string
  items: StockAdjustmentItemDto[]
  createdAt: string
  updatedAt: string
}

export interface StockMovementDto {
  id: number
  variantId: number
  productName: string
  articleNumber: string
  brandName?: string
  sizeSystemCode: string
  sizeValue: string
  color: string
  sku: string
  barcode?: string
  movementType: string
  quantity: number
  balanceBefore: number
  balanceAfter: number
  reason: string
  referenceNumber?: string
  performedBy: string
  createdAt: string
}

export interface InventorySummaryDto {
  totalTrackedVariants: number
  totalStockUnits: number
  totalValuation: number | null
  inStockCount: number
  lowStockCount: number
  outOfStockCount: number
}

