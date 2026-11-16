import { apiClient } from './client';
import type { PosVariant, CheckoutRequest, Sale, DigitalReceipt, SalesDailySummary } from '../types/pos';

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
  }
};
