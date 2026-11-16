import { apiClient } from './client';
import type { 
  PosVariant, 
  CheckoutRequest, 
  Sale, 
  DigitalReceipt, 
  SalesDailySummary,
  WhatsAppShare,
  PublicInvoice 
} from '../types/pos';

export const posApi = {
  lookupVariant: async (code: string): Promise<PosVariant> => {
    const response = await apiClient.get<{ success: boolean; data: PosVariant }>('/api/v1/pos/lookup', {
      params: { code }
    });
    return response.data.data;
  },

  searchVariants: async (query?: string): Promise<PosVariant[]> => {
    const response = await apiClient.get<{ success: boolean; data: PosVariant[] }>('/api/v1/pos/products/search', {
      params: { query }
    });
    return response.data.data;
  },

  checkout: async (request: CheckoutRequest): Promise<Sale> => {
    const response = await apiClient.post<{ success: boolean; data: Sale }>('/api/v1/pos/checkout', request);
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
    }>('/api/v1/pos/sales', { params });
    return response.data.data;
  },

  getSale: async (id: number): Promise<Sale> => {
    const response = await apiClient.get<{ success: boolean; data: Sale }>(`/api/v1/pos/sales/${id}`);
    return response.data.data;
  },

  getReceipt: async (id: number): Promise<DigitalReceipt> => {
    const response = await apiClient.get<{ success: boolean; data: DigitalReceipt }>(`/api/v1/pos/sales/${id}/receipt`);
    return response.data.data;
  },

  getTodaySummary: async (): Promise<SalesDailySummary> => {
    const response = await apiClient.get<{ success: boolean; data: SalesDailySummary }>('/api/v1/pos/summary/today');
    return response.data.data;
  },

  // Phase 7: Professional PDF, QR & WhatsApp
  downloadPdf: async (saleId: number, lang: string = 'bilingual', filename?: string) => {
    const response = await apiClient.get(`/api/v1/pos/sales/${saleId}/pdf`, {
      params: { lang },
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

  shareWhatsApp: async (saleId: number, phone?: string): Promise<WhatsAppShare> => {
    const response = await apiClient.post<{ success: boolean; data: WhatsAppShare }>(
      `/api/v1/pos/sales/${saleId}/share/whatsapp`,
      null,
      { params: { phone } }
    );
    return response.data.data;
  },

  getPublicInvoice: async (token: string): Promise<PublicInvoice> => {
    const response = await apiClient.get<{ success: boolean; data: PublicInvoice }>(
      `/api/v1/public/invoices/${token}`
    );
    return response.data.data;
  },

  downloadPublicPdf: async (token: string, lang: string = 'bilingual', filename?: string) => {
    const response = await apiClient.get(`/api/v1/public/invoices/${token}/pdf`, {
      params: { lang },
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
    const baseUrl = import.meta.env.VITE_API_URL || '';
    return `${baseUrl}/api/v1/public/invoices/${token}/qr`;
  }
};

