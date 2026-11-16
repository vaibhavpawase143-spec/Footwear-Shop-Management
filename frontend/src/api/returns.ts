import { apiClient } from './client';
import type {
  ReturnEligibility,
  ProcessReturnRequest,
  ProcessExchangeRequest,
  ReturnResponse,
  ReturnReceipt
} from '../types/returns';

export const returnsApi = {
  checkEligibility: async (saleId: number): Promise<ReturnEligibility> => {
    const response = await apiClient.get<{ success: boolean; data: ReturnEligibility }>(
      `/api/v1/returns/eligibility/${saleId}`
    );
    return response.data.data;
  },

  processReturn: async (request: ProcessReturnRequest): Promise<ReturnResponse> => {
    const response = await apiClient.post<{ success: boolean; data: ReturnResponse }>(
      '/api/v1/returns',
      request
    );
    return response.data.data;
  },

  processExchange: async (request: ProcessExchangeRequest): Promise<ReturnResponse> => {
    const response = await apiClient.post<{ success: boolean; data: ReturnResponse }>(
      '/api/v1/returns/exchange',
      request
    );
    return response.data.data;
  },

  getReturns: async (params?: { search?: string; page?: number; size?: number }): Promise<{
    content: ReturnResponse[];
    totalPages: number;
    totalElements: number;
    number: number;
  }> => {
    const response = await apiClient.get<{
      success: boolean;
      data: {
        content: ReturnResponse[];
        totalPages: number;
        totalElements: number;
        number: number;
      };
    }>('/api/v1/returns', { params });
    return response.data.data;
  },

  getReturnById: async (id: number): Promise<ReturnResponse> => {
    const response = await apiClient.get<{ success: boolean; data: ReturnResponse }>(
      `/api/v1/returns/${id}`
    );
    return response.data.data;
  },

  getReturnReceipt: async (id: number): Promise<ReturnReceipt> => {
    const response = await apiClient.get<{ success: boolean; data: ReturnReceipt }>(
      `/api/v1/returns/${id}/receipt`
    );
    return response.data.data;
  }
};
