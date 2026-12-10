import type { BillCustomization } from './billing';

export interface PosVariant {
  id: number;
  productId: number;
  productName: string;
  articleNumber: string;
  brandName: string;
  categoryName: string;
  sizeSystemCode: string;
  sizeValue: string;
  color: string;
  sku: string;
  barcode?: string;
  sellingPrice: number;
  mrp: number;
  availableStock: number;
  status: string;
}

export interface CartItem {
  variantId: number;
  productName: string;
  articleNumber: string;
  brandName: string;
  sizeSystemCode: string;
  sizeValue: string;
  color: string;
  sku: string;
  barcode?: string;
  unitPrice: number;
  mrp: number;
  quantity: number;
  discountAmount: number;
  lineTotal: number;
  availableStock: number;
}

export interface PaymentItem {
  paymentMethod: 'CASH' | 'UPI';
  amount: number;
  upiReference?: string;
}

export interface CheckoutRequest {
  idempotencyKey?: string;
  locationId?: number;
  customerName?: string;
  customerPhone?: string;
  discountPercentage?: number;
  discountAmount?: number;
  items: {
    variantId: number;
    quantity: number;
    discountAmount?: number;
  }[];
  payments: PaymentItem[];
  allowCredit?: boolean;
  notes?: string;
}

export interface SaleItem {
  id: number;
  variantId: number;
  productName: string;
  articleNumber: string;
  brandName: string;
  sizeSystem: string;
  sizeValue: string;
  color: string;
  sku: string;
  barcode?: string;
  unitPrice: number;
  mrp: number;
  quantity: number;
  discountAmount: number;
  itemTotal: number;
}

export interface SalePayment {
  id: number;
  paymentMethod: 'CASH' | 'UPI';
  amount: number;
  upiReference?: string;
  status: string;
  createdAt: string;
}

export interface Sale {
  id: number;
  saleNumber: string;
  publicAccessToken: string;
  salespersonId: number;
  salespersonName: string;
  customerName?: string;
  customerPhone?: string;
  subtotal: number;
  taxRate: number;
  taxAmount: number;
  discountPercentage: number;
  discountAmount: number;
  grandTotal: number;
  paidAmount?: number;
  changeAmount?: number;
  dueAmount?: number;
  paymentStatus: string;
  notes?: string;
  items: SaleItem[];
  payments: SalePayment[];
  createdAt: string;
}

export interface DigitalReceipt {
  storeName: string;
  storeAddress: string;
  storePhone: string;
  storeEmail: string;
  taxNumber: string;
  currency: string;
  receiptHeaderMessage: string;
  receiptFooterMessage: string;
  customization?: BillCustomization;
  saleId: number;
  saleNumber: string;
  publicAccessToken: string;
  createdAt: string;
  salespersonName: string;
  customerName?: string;
  customerPhone?: string;
  items: {
    productName: string;
    articleNumber: string;
    brandName: string;
    sizeValue: string;
    color: string;
    sku: string;
    quantity: number;
    unitPrice: number;
    mrp: number;
    discountAmount: number;
    totalPrice: number;
  }[];
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  grandTotal: number;
  paidAmount?: number;
  changeAmount?: number;
  dueAmount?: number;
  payments: SalePayment[];
}

export interface SalesDailySummary {
  totalSalesCount: number;
  totalRevenue: number;
  cashRevenue: number;
  upiRevenue: number;
  totalDiscountGiven: number;
}

export interface WhatsAppShare {
  whatsappUrl: string;
  recipientPhone: string;
  invoiceUrl: string;
  messageText: string;
  deliveryStatus: string;
}

export interface SmsShareData {
  smsUrl: string;
  recipientPhone: string;
  invoiceUrl: string;
  messageText: string;
  deliveryStatus: string;
}

export interface PublicInvoiceItem {
  productName: string;
  articleNumber: string;
  brandName?: string;
  sizeSystem?: string;
  sizeValue: string;
  color: string;
  sku: string;
  quantity: number;
  unitPrice: number;
  mrp: number;
  discountAmount: number;
  itemTotal: number;
}

export interface PublicInvoice {
  storeName: string;
  storeAddress?: string;
  storePhone?: string;
  storeEmail?: string;
  taxNumber?: string;
  currency: string;
  receiptHeaderMessage?: string;
  receiptFooterMessage?: string;
  customization?: BillCustomization;
  saleNumber: string;
  publicAccessToken: string;
  createdAt: string;
  customerName?: string;
  customerPhone?: string;
  items: PublicInvoiceItem[];
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  grandTotal: number;
  paidAmount?: number;
  changeAmount?: number;
  dueAmount?: number;
  payments: {
    paymentMethod: string;
    amount: number;
    upiReference?: string;
    createdAt: string;
  }[];
}

