export type GstRegistrationType = 'REGULAR' | 'COMPOSITION' | 'UNREGISTERED';
export type GstCalculationMode = 'INCLUSIVE' | 'EXCLUSIVE';
export type GstInvoiceType = 'TAX_INVOICE' | 'BILL_OF_SUPPLY' | 'NON_GST_INVOICE';
export type GstSupplyType = 'INTRA_STATE' | 'INTER_STATE';

export interface ShopGstSetting {
  settingId?: number;
  tenantId: string;
  gstRegistrationType: GstRegistrationType;
  gstin?: string;
  legalBusinessName?: string;
  tradeName?: string;
  registeredAddress?: string;
  stateCode?: string;
  stateName?: string;
  isCompositionScheme?: boolean;
  compositionRate?: number;
  defaultCalculationMode?: GstCalculationMode;
  certificateUrl?: string;
  isEnabled?: boolean;
  effectiveFrom?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface UpdateGstSettingRequest {
  gstRegistrationType: GstRegistrationType;
  gstin?: string;
  legalBusinessName?: string;
  tradeName?: string;
  registeredAddress?: string;
  stateCode?: string;
  stateName?: string;
  isCompositionScheme?: boolean;
  compositionRate?: number;
  defaultCalculationMode?: GstCalculationMode;
  certificateUrl?: string;
  isEnabled?: boolean;
  effectiveFrom?: string;
}

export interface GstRate {
  rateId: number;
  tenantId?: string;
  ratePercentage: number;
  displayName: string;
  isStandard?: boolean;
  isActive?: boolean;
}

export interface CreateCustomRateRequest {
  ratePercentage: number;
  displayName: string;
}

export interface GstCategorySetting {
  categorySettingId?: number;
  tenantId: string;
  categoryId: number;
  categoryName?: string;
  hsnCode: string;
  gstRateId: number;
  ratePercentage?: number;
  isEnabled?: boolean;
}

export interface GstProductSetting {
  productSettingId?: number;
  tenantId: string;
  productId: number;
  productName?: string;
  hsnCodeOverride?: string;
  gstRateIdOverride?: number;
  ratePercentageOverride?: number;
  calculationModeOverride?: GstCalculationMode;
  isEnabled?: boolean;
}

export interface GstCalculationItemRequest {
  productId?: number;
  categoryId?: number;
  productName?: string;
  quantity: number;
  unitPrice: number;
  discountAmount?: number;
  calculationModeOverride?: GstCalculationMode;
}

export interface GstItemCalculation {
  productId?: number;
  productName?: string;
  hsnCode: string;
  quantity: number;
  unitPrice: number;
  discountAmount: number;
  calculationMode: string;
  ratePercentage: number;
  taxableValue: number;
  cgstRate: number;
  cgstAmount: number;
  sgstRate: number;
  sgstAmount: number;
  igstRate: number;
  igstAmount: number;
  totalTax: number;
  lineTotal: number;
}

export interface GstCalculationResult {
  shopRegistrationType: GstRegistrationType;
  invoiceType: GstInvoiceType;
  shopStateCode: string;
  placeOfSupply: string;
  isInterState: boolean;
  isCompositionScheme: boolean;
  compositionRate?: number;
  totalTaxableAmount: number;
  totalCgstAmount: number;
  totalSgstAmount: number;
  totalIgstAmount: number;
  totalTaxAmount: number;
  totalDiscountAmount: number;
  grandTotal: number;
  items: GstItemCalculation[];
}

export interface GstInvoiceItem {
  itemId?: number;
  invoiceId?: number;
  productId?: number;
  itemDescription: string;
  hsnCode: string;
  quantity: number;
  unitOfMeasurement?: string;
  unitPrice: number;
  grossAmount: number;
  discountAmount: number;
  taxableAmount: number;
  gstRate: number;
  cgstRate: number;
  cgstAmount: number;
  sgstRate: number;
  sgstAmount: number;
  igstRate: number;
  igstAmount: number;
  totalTaxAmount: number;
  netTotal: number;
}

export interface GstInvoice {
  invoiceId: number;
  tenantId: string;
  saleId?: number;
  invoiceNumber: string;
  invoiceType: GstInvoiceType;
  financialYear: string;
  supplierGstin?: string;
  supplierLegalName?: string;
  supplierStateCode?: string;
  supplierStateName?: string;
  buyerGstin?: string;
  buyerLegalName?: string;
  buyerPhone?: string;
  placeOfSupply?: string;
  isInterState?: boolean;
  totalTaxableAmount: number;
  totalCgstAmount: number;
  totalSgstAmount: number;
  totalIgstAmount: number;
  totalTaxAmount: number;
  roundingAdjustment?: number;
  grandTotal: number;
  invoiceStatus: 'ACTIVE' | 'CANCELLED';
  cancellationReason?: string;
  cancelledAt?: string;
  verificationQrData?: string;
  upiPaymentQrData?: string;
  createdAt: string;
  items: GstInvoiceItem[];
}

export interface GstCreditDebitNoteItem {
  itemId?: number;
  noteId?: number;
  productId?: number;
  itemDescription: string;
  hsnCode: string;
  quantity: number;
  unitPrice: number;
  taxableAmount: number;
  gstRate: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  totalTaxAmount: number;
  netTotal: number;
}

export interface GstCreditDebitNote {
  noteId: number;
  tenantId: string;
  noteType: 'CREDIT_NOTE' | 'DEBIT_NOTE' | 'CREDIT' | 'DEBIT';
  noteNumber: string;
  financialYear: string;
  originalInvoiceId: number;
  originalInvoiceNumber: string;
  reason: string;
  buyerGstin?: string;
  buyerLegalName?: string;
  placeOfSupply?: string;
  isInterState?: boolean;
  totalTaxableAmount: number;
  totalCgstAmount: number;
  totalSgstAmount: number;
  totalIgstAmount: number;
  totalTaxAmount: number;
  grandTotal: number;
  noteStatus: string;
  createdAt: string;
  items: GstCreditDebitNoteItem[];
}

export interface PurchaseGstItem {
  itemId?: number;
  purchaseEntryId?: number;
  itemDescription: string;
  hsnCode: string;
  quantity: number;
  unitPrice: number;
  taxableAmount: number;
  gstRate: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  totalTaxAmount: number;
  netTotal: number;
}

export interface PurchaseGstEntry {
  purchaseEntryId: number;
  tenantId: string;
  supplierGstin: string;
  supplierName: string;
  supplierStateCode: string;
  supplierInvoiceNumber: string;
  invoiceDate: string;
  placeOfSupply?: string;
  isInterState?: boolean;
  totalTaxableAmount: number;
  totalCgstAmount: number;
  totalSgstAmount: number;
  totalIgstAmount: number;
  totalTaxAmount: number;
  grandTotal: number;
  itcEligibility: 'ELIGIBLE' | 'INELIGIBLE_COMPOSITION_UNREGISTERED' | 'INELIGIBLE';
  ineligibilityReason?: string;
  invoiceAttachmentUrl?: string;
  ocrExtracted?: boolean;
  verifiedByOwner: boolean;
  createdAt: string;
  items: PurchaseGstItem[];
}

export interface OcrExtractionResult {
  supplierGstin?: string;
  supplierName?: string;
  supplierInvoiceNumber?: string;
  invoiceDate?: string;
  taxableAmount?: number;
  cgstAmount?: number;
  sgstAmount?: number;
  igstAmount?: number;
  totalAmount?: number;
  confidenceScore: number;
}

export interface GstReportSummary {
  reportType: string;
  financialYear: string;
  totalInvoices: number;
  totalCreditNotes: number;
  totalDebitNotes: number;
  totalPurchases: number;
  totalSalesTaxable: number;
  totalSalesCgst: number;
  totalSalesSgst: number;
  totalSalesIgst: number;
  totalSalesTax: number;
  totalSalesGross: number;
  totalCreditNotesTaxable: number;
  totalCreditNotesTax: number;
  totalPurchaseTaxable: number;
  totalPurchaseCgst: number;
  totalPurchaseSgst: number;
  totalPurchaseIgst: number;
  totalPurchaseTax: number;
  totalEligibleItc: number;
  totalIneligibleItc: number;
  netOutputTaxLiability: number;
  netTaxPayableAfterItc: number;
}

export interface HsnSummary {
  hsnCode: string;
  description: string;
  uqc: string;
  totalQuantity: number;
  totalValue: number;
  taxableValue: number;
  rate: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  totalTax: number;
}
