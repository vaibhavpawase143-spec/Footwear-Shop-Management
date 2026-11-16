export interface EligibleItem {
  saleItemId: number;
  variantId: number;
  productName: string;
  articleNumber: string;
  brandName?: string;
  sizeSystem: string;
  sizeValue: string;
  color: string;
  sku: string;
  purchasedQuantity: number;
  alreadyReturnedQuantity: number;
  remainingReturnableQuantity: number;
  netUnitPrice: number;
  mrp: number;
}

export interface ReturnEligibility {
  saleId: number;
  saleNumber: string;
  saleDate: string;
  customerName?: string;
  customerPhone?: string;
  grandTotal: number;
  eligibleForReturn: boolean;
  policyNotes?: string;
  items: EligibleItem[];
}

export interface ReturnItemRequest {
  saleItemId: number;
  quantity: number;
  itemCondition: 'RESALABLE' | 'DAMAGED' | 'DEFECTIVE';
  conditionNotes?: string;
}

export interface ExchangeReplacementRequest {
  variantId: number;
  quantity: number;
}

export interface ProcessReturnRequest {
  saleId: number;
  items: ReturnItemRequest[];
  refundPaymentMethod: 'CASH' | 'UPI';
  refundPaymentReference?: string;
  reason: string;
  notes?: string;
  idempotencyKey?: string;
}

export interface ProcessExchangeRequest {
  saleId: number;
  returnItems: ReturnItemRequest[];
  replacementItems: ExchangeReplacementRequest[];
  additionalPaymentMethod?: 'CASH' | 'UPI';
  additionalPaymentReference?: string;
  refundPaymentMethod?: 'CASH' | 'UPI';
  refundPaymentReference?: string;
  reason: string;
  notes?: string;
  idempotencyKey?: string;
}

export interface ReturnItemDto {
  id: number;
  saleItemId: number;
  returnedVariantId: number;
  productName: string;
  articleNumber: string;
  brandName?: string;
  sizeSystem: string;
  sizeValue: string;
  color: string;
  sku: string;
  quantity: number;
  unitPrice: number;
  totalRefundAmount: number;
  itemCondition: 'RESALABLE' | 'DAMAGED' | 'DEFECTIVE';
  restocked: boolean;
  conditionNotes?: string;
}

export interface ExchangeItemDto {
  id: number;
  replacementVariantId: number;
  productName: string;
  articleNumber: string;
  brandName?: string;
  sizeSystem: string;
  sizeValue: string;
  color: string;
  sku: string;
  quantity: number;
  unitPrice: number;
  totalPrice: number;
}

export interface ReturnResponse {
  id: number;
  returnNumber: string;
  returnType: 'RETURN' | 'EXCHANGE';
  saleId: number;
  originalSaleNumber: string;
  processedByName: string;
  customerName?: string;
  customerPhone?: string;
  totalReturnAmount: number;
  replacementTotalAmount: number;
  netRefundAmount: number;
  additionalPaymentAmount: number;
  refundPaymentMethod?: string;
  refundPaymentReference?: string;
  additionalPaymentMethod?: string;
  additionalPaymentReference?: string;
  reason: string;
  notes?: string;
  returnItems: ReturnItemDto[];
  exchangeItems: ExchangeItemDto[];
  createdAt: string;
}

export interface ReturnReceipt {
  storeName: string;
  storeAddress?: string;
  storePhone?: string;
  storeEmail?: string;
  taxNumber?: string;
  currency: string;
  returnNumber: string;
  returnType: 'RETURN' | 'EXCHANGE';
  originalSaleNumber: string;
  createdAt: string;
  processedByName: string;
  customerName?: string;
  customerPhone?: string;
  reason: string;
  totalReturnAmount: number;
  replacementTotalAmount: number;
  netRefundAmount: number;
  additionalPaymentAmount: number;
  refundPaymentMethod?: string;
  refundPaymentReference?: string;
  additionalPaymentMethod?: string;
  additionalPaymentReference?: string;
  returnedItems: ReturnItemDto[];
  exchangeItems: ExchangeItemDto[];
  receiptFooterMessage?: string;
}

