import { apiClient } from './client';
import type {
  ShopGstSetting,
  UpdateGstSettingRequest,
  GstRate,
  CreateCustomRateRequest,
  GstCategorySetting,
  GstProductSetting,
  GstCalculationItemRequest,
  GstCalculationResult,
  GstInvoice,
  GstCreditDebitNote,
  PurchaseGstEntry,
  OcrExtractionResult,
  GstReportSummary,
  HsnSummary,
} from '../types/gst';

export const gstApi = {
  // Settings
  getSettings: async (): Promise<ShopGstSetting> => {
    const res = await apiClient.get('/gst/settings');
    return res.data.data;
  },

  updateSettings: async (payload: UpdateGstSettingRequest): Promise<ShopGstSetting> => {
    const res = await apiClient.put('/gst/settings', payload);
    return res.data.data;
  },

  getStaffPermissions: async (staffId: number) => {
    const res = await apiClient.get(`/gst/settings/staff/${staffId}/permissions`);
    return res.data.data;
  },

  updateStaffPermissions: async (staffId: number, permissions: { canCreateInvoices: boolean; canManagePurchases: boolean; canViewReports: boolean }) => {
    const res = await apiClient.put(`/gst/settings/staff/${staffId}/permissions`, permissions);
    return res.data.data;
  },

  // Rates
  getRates: async (): Promise<GstRate[]> => {
    const res = await apiClient.get('/gst/rates');
    return res.data.data;
  },

  createCustomRate: async (payload: CreateCustomRateRequest): Promise<GstRate> => {
    const res = await apiClient.post('/gst/rates/custom', payload);
    return res.data.data;
  },

  getCategorySettings: async (): Promise<GstCategorySetting[]> => {
    const res = await apiClient.get('/gst/rates/categories');
    return res.data.data;
  },

  updateCategorySetting: async (categoryId: number, gstRateId: number, hsnCode?: string): Promise<GstCategorySetting> => {
    const res = await apiClient.put(`/gst/rates/categories/${categoryId}`, null, {
      params: { gstRateId, hsnCode },
    });
    return res.data.data;
  },

  getProductSetting: async (productId: number): Promise<GstProductSetting | null> => {
    const res = await apiClient.get(`/gst/rates/products/${productId}`);
    return res.data.data;
  },

  updateProductSetting: async (
    productId: number,
    params: { hsnCodeOverride?: string; gstRateIdOverride?: number; calculationModeOverride?: string }
  ): Promise<GstProductSetting> => {
    const res = await apiClient.put(`/gst/rates/products/${productId}`, null, { params });
    return res.data.data;
  },

  // Invoices & Calculations
  calculateGst: async (items: GstCalculationItemRequest[], buyerStateCode?: string): Promise<GstCalculationResult> => {
    const res = await apiClient.post('/gst/invoices/calculate', items, {
      params: { buyerStateCode },
    });
    return res.data.data;
  },

  createInvoice: async (payload: {
    saleId?: number;
    buyerGstin?: string;
    buyerLegalName?: string;
    buyerStateCode?: string;
    items: GstCalculationItemRequest[];
  }): Promise<GstInvoice> => {
    const res = await apiClient.post('/gst/invoices', payload);
    return res.data.data;
  },

  getInvoices: async (startDate?: string, endDate?: string): Promise<GstInvoice[]> => {
    const res = await apiClient.get('/gst/invoices', { params: { startDate, endDate } });
    return res.data.data;
  },

  getInvoiceById: async (invoiceId: number): Promise<GstInvoice> => {
    const res = await apiClient.get(`/gst/invoices/${invoiceId}`);
    return res.data.data;
  },

  cancelInvoice: async (invoiceId: number, reason: string): Promise<GstInvoice> => {
    const res = await apiClient.post(`/gst/invoices/${invoiceId}/cancel`, { reason });
    return res.data.data;
  },

  // Credit / Debit Notes
  createCreditDebitNote: async (payload: {
    originalInvoiceId: number;
    noteType: string;
    reason: string;
    items: Array<{
      productId?: number;
      itemDescription: string;
      hsnCode: string;
      quantity: number;
      unitPrice: number;
      gstRate: number;
    }>;
  }): Promise<GstCreditDebitNote> => {
    const res = await apiClient.post('/gst/notes', payload);
    return res.data.data;
  },

  getCreditDebitNotes: async (startDate?: string, endDate?: string): Promise<GstCreditDebitNote[]> => {
    const res = await apiClient.get('/gst/notes', { params: { startDate, endDate } });
    return res.data.data;
  },

  // Purchases & OCR
  createPurchase: async (payload: {
    supplierGstin: string;
    supplierName: string;
    supplierInvoiceNumber: string;
    invoiceDate: string;
    items: Array<{
      itemDescription: string;
      hsnCode: string;
      quantity: number;
      unitPrice: number;
      taxableAmount?: number;
      gstRate: number;
    }>;
  }): Promise<PurchaseGstEntry> => {
    const res = await apiClient.post('/gst/purchases', payload);
    return res.data.data;
  },

  parsePurchaseOcr: async (rawText: string): Promise<OcrExtractionResult> => {
    const res = await apiClient.post('/gst/purchases/ocr-parse', { rawText });
    return res.data.data;
  },

  getPurchases: async (startDate?: string, endDate?: string): Promise<PurchaseGstEntry[]> => {
    const res = await apiClient.get('/gst/purchases', { params: { startDate, endDate } });
    return res.data.data;
  },

  verifyPurchase: async (entryId: number): Promise<PurchaseGstEntry> => {
    const res = await apiClient.post(`/gst/purchases/${entryId}/verify`);
    return res.data.data;
  },

  // Reports
  getSummaryReport: async (startDate?: string, endDate?: string): Promise<GstReportSummary> => {
    const res = await apiClient.get('/gst/reports/summary', { params: { startDate, endDate } });
    return res.data.data;
  },

  getHsnSummary: async (startDate?: string, endDate?: string): Promise<HsnSummary[]> => {
    const res = await apiClient.get('/gst/reports/hsn', { params: { startDate, endDate } });
    return res.data.data;
  },

  getGstr1: async (startDate?: string, endDate?: string) => {
    const res = await apiClient.get('/gst/reports/gstr1', { params: { startDate, endDate } });
    return res.data.data;
  },

  getGstr3b: async (startDate?: string, endDate?: string) => {
    const res = await apiClient.get('/gst/reports/gstr3b', { params: { startDate, endDate } });
    return res.data.data;
  },

  getGstr2bReconciliation: async (startDate?: string, endDate?: string) => {
    const res = await apiClient.get('/gst/reports/gstr2b-reconciliation', { params: { startDate, endDate } });
    return res.data.data;
  },
};
