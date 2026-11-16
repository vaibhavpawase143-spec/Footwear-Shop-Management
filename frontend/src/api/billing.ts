import { apiClient } from './client';
import type { 
  BillCustomization, 
  UpdateBillCustomizationRequest, 
  LogoUploadResponse 
} from '../types/billing';

export const billingApi = {
  getCustomization: async (): Promise<BillCustomization> => {
    const response = await apiClient.get<{ success: boolean; data: BillCustomization }>(
      '/api/v1/billing/customization'
    );
    return response.data.data;
  },

  updateCustomization: async (data: UpdateBillCustomizationRequest): Promise<BillCustomization> => {
    const response = await apiClient.put<{ success: boolean; data: BillCustomization }>(
      '/api/v1/billing/customization',
      data
    );
    return response.data.data;
  },

  resetToDefault: async (): Promise<BillCustomization> => {
    const response = await apiClient.post<{ success: boolean; data: BillCustomization }>(
      '/api/v1/billing/customization/reset'
    );
    return response.data.data;
  },

  uploadLogo: async (file: File): Promise<LogoUploadResponse> => {
    const formData = new FormData();
    formData.append('file', file);
    const response = await apiClient.post<{ success: boolean; data: LogoUploadResponse }>(
      '/api/v1/billing/customization/logo',
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data'
        }
      }
    );
    return response.data.data;
  },

  downloadSamplePdf: async (overrides?: UpdateBillCustomizationRequest, lang: string = 'bilingual', filename?: string) => {
    const response = await apiClient.post(
      '/api/v1/billing/customization/sample-pdf',
      overrides || {},
      {
        params: { lang },
        responseType: 'blob'
      }
    );
    const blob = new Blob([response.data], { type: 'application/pdf' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || 'Sample-Footwear-Invoice.pdf';
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  }
};

