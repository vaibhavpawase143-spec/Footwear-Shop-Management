import { apiClient } from './client';
import type { 
  PosVariant, 
  CheckoutRequest, 
  Sale, 
  DigitalReceipt, 
  SalesDailySummary,
  WhatsAppShare,
  SmsShareData,
  PublicInvoice 
} from '../types/pos';

export const posApi = {
  lookupVariant: async (code: string, locationId?: number): Promise<PosVariant> => {
    const response = await apiClient.get<{ success: boolean; data: PosVariant }>('/pos/lookup', {
      params: locationId ? { code, locationId } : { code }
    });
    return response.data.data;
  },

  searchVariants: async (query?: string, locationId?: number): Promise<PosVariant[]> => {
    const response = await apiClient.get<{ success: boolean; data: PosVariant[] }>('/pos/products/search', {
      params: locationId ? { query, locationId } : { query }
    });
    return response.data.data;
  },

  checkout: async (request: CheckoutRequest): Promise<Sale> => {
    const response = await apiClient.post<{ success: boolean; data: Sale }>('/pos/checkout', request);
    return response.data.data;
  },

  getSales: async (params?: {
    search?: string;
    startDate?: string;
    endDate?: string;
    page?: number;
    size?: number;
  }) => {
    const response = await apiClient.get<{
      success: boolean;
      data: {
        content: Sale[];
        totalElements: number;
        totalPages: number;
        size: number;
        number: number;
      };
    }>('/pos/sales', { params });
    return response.data.data;
  },

  getSale: async (id: number): Promise<Sale> => {
    const response = await apiClient.get<{ success: boolean; data: Sale }>(`/pos/sales/${id}`);
    return response.data.data;
  },

  getReceipt: async (id: number): Promise<DigitalReceipt> => {
    const response = await apiClient.get<{ success: boolean; data: DigitalReceipt }>(`/pos/sales/${id}/receipt`);
    return response.data.data;
  },

  getTodaySummary: async (): Promise<SalesDailySummary> => {
    const response = await apiClient.get<{ success: boolean; data: SalesDailySummary }>('/pos/summary/today');
    return response.data.data;
  },

  searchCustomers: async (query?: string): Promise<Array<{ id: number; name: string; phone: string; currentBalance?: number }>> => {
    const response = await apiClient.get<{
      success: boolean;
      data: { content: Array<{ id: number; name: string; phone: string; currentBalance?: number }> };
    }>('/customers', { params: { query: query?.trim() || undefined, page: 0, size: 15 } });
    return response.data.data?.content || [];
  },

  // Phase 7: Professional PDF, QR & WhatsApp
  downloadPdf: async (saleId: number, lang: string = 'bilingual', filename?: string, format: string = 'A4') => {
    const response = await apiClient.get(`/pos/sales/${saleId}/pdf`, {
      params: { lang, format },
      responseType: 'blob'
    });
    const blob = new Blob([response.data], { type: 'application/pdf' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || `Invoice-${saleId}.pdf`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  },

  downloadEscPos: async (saleId: number, width: 58 | 80 = 80, filename?: string) => {
    const response = await apiClient.get(`/pos/sales/${saleId}/escpos`, {
      params: { width },
      responseType: 'blob'
    });
    const blob = new Blob([response.data], { type: 'application/octet-stream' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || `Receipt-${saleId}-${width}mm.bin`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  },

  shareWhatsApp: async (saleId: number, phone?: string): Promise<WhatsAppShare> => {
    const response = await apiClient.post<{ success: boolean; data: WhatsAppShare }>(
      `/pos/sales/${saleId}/share/whatsapp`,
      null,
      { params: { phone } }
    );
    return response.data.data;
  },

  shareSms: async (saleId: number, phone?: string): Promise<SmsShareData> => {
    const response = await apiClient.post<{ success: boolean; data: SmsShareData }>(
      `/pos/sales/${saleId}/share/sms`,
      null,
      { params: { phone } }
    );
    return response.data.data;
  },

  getPublicInvoice: async (token: string): Promise<PublicInvoice> => {
    const response = await apiClient.get<{ success: boolean; data: PublicInvoice }>(
      `/public/invoices/${token}`
    );
    return response.data.data;
  },

  downloadPublicPdf: async (token: string, lang: string = 'bilingual', filename?: string, format: string = 'A4') => {
    const response = await apiClient.get(`/public/invoices/${token}/pdf`, {
      params: { lang, format },
      responseType: 'blob'
    });
    const blob = new Blob([response.data], { type: 'application/pdf' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || `Invoice-${token.substring(0, 8)}.pdf`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  },

  getPublicQrUrl: (token: string) => {
    const rawBase = import.meta.env.VITE_API_BASE_URL || import.meta.env.VITE_API_URL || '';
    const originBase = rawBase.replace(/\/api\/v1\/?$/, '').replace(/\/+$/, '');
    return `${originBase}/api/v1/public/invoices/${token}/qr`;
  }
};

