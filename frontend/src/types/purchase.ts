export interface SupplierDto {
  id: number
  code: string
  name: string
  contactPerson?: string
  phone?: string
  email?: string
  gstin?: string
  address?: string
  isActive: boolean
  currentPayableBalance?: number
  createdAt?: string
}

export interface SaveSupplierRequest {
  code: string
  name: string
  contactPerson?: string
  phone?: string
  email?: string
  gstin?: string
  address?: string
  isActive?: boolean
}

export interface PurchaseOrderItemDto {
  id: number
  variantId: number
  sku?: string
  productName?: string
  sizeValue?: string
  color?: string
  orderedQty: number
  receivedQty: number
  unitCost: number
  gstRate: number
  lineTotal: number
}

export interface PurchaseOrderDto {
  id: number
  poNumber: string
  supplierId: number
  supplierName: string
  locationId: number
  locationName: string
  status: 'DRAFT' | 'ORDERED' | 'PARTIALLY_RECEIVED' | 'RECEIVED' | 'CANCELLED' | string
  orderDate: string
  expectedDate?: string
  subtotalAmount: number
  taxAmount: number
  totalAmount: number
  notes?: string
  createdBy: string
  createdAt?: string
  items: PurchaseOrderItemDto[]
}

export interface CreatePurchaseOrderRequest {
  supplierId: number
  locationId?: number
  status?: 'DRAFT' | 'ORDERED'
  orderDate?: string
  expectedDate?: string
  notes?: string
  items: {
    variantId: number
    orderedQty: number
    unitCost?: number
    gstRate?: number
  }[]
}

export interface GrnItemDto {
  id: number
  poItemId?: number
  variantId: number
  sku?: string
  productName?: string
  receivedQty: number
  unitCost: number
  lineTotal: number
}

export interface GrnDto {
  id: number
  grnNumber: string
  purchaseOrderId?: number
  poNumber?: string
  supplierId: number
  supplierName: string
  locationId: number
  locationName: string
  supplierInvoiceNumber?: string
  receivedDate: string
  totalAmount: number
  notes?: string
  receivedBy: string
  createdAt?: string
  gstItcEntryId?: number
  items: GrnItemDto[]
}

export interface ReceiveGrnRequest {
  purchaseOrderId?: number
  supplierId?: number
  locationId?: number
  supplierInvoiceNumber?: string
  receivedDate?: string
  notes?: string
  createDraftGstItc?: boolean
  items: {
    poItemId?: number
    variantId: number
    receivedQty: number
    unitCost?: number
  }[]
}

export interface SupplierLedgerEntryDto {
  id: number
  supplierId: number
  grnId?: number
  entryType: string
  amount: number
  balanceBefore: number
  balanceAfter: number
  paymentMethod?: string
  referenceNumber?: string
  notes?: string
  createdBy: string
  createdAt?: string
}

export interface SupplierPaymentDto {
  id: number
  voucherNumber: string
  supplierId: number
  supplierName: string
  grnId?: number
  locationId: number
  amount: number
  paymentMethod: string
  transactionReference?: string
  notes?: string
  paidBy: string
  createdAt?: string
}

export interface RecordSupplierPaymentRequest {
  supplierId: number
  grnId?: number
  locationId?: number
  amount: number
  paymentMethod: string
  transactionReference?: string
  notes?: string
}

export interface PurchaseReturnItemDto {
  id: number
  variantId: number
  sku: string
  productName: string
  returnQty: number
  unitCost: number
  lineTotal: number
}

export interface PurchaseReturnDto {
  id: number
  returnNumber: string
  supplierId: number
  supplierName: string
  grnId?: number
  grnNumber?: string
  locationId?: number
  locationName?: string
  returnDate: string
  totalAmount: number
  reason?: string
  notes?: string
  createdBy?: string
  createdAt: string
  items: PurchaseReturnItemDto[]
}

export interface CreatePurchaseReturnItemRequest {
  variantId: number
  returnQty: number
  unitCost: number
}

export interface CreatePurchaseReturnRequest {
  supplierId: number
  grnId?: number
  locationId: number
  returnDate?: string
  reason?: string
  notes?: string
  items: CreatePurchaseReturnItemRequest[]
}
