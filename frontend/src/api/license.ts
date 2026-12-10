import { apiClient } from './client'
import type {
  ApiResponse,
  LicenseStatusDto,
  PlatformPaymentConfigDto,
  PaymentInstructionsDto,
  PaymentRequestDto,
  CreatePaymentRequestForm,
  VerifyPaymentRequestDto,
  PaginatedData,
  LicenseKeyConfirmationDto,
  GeneratedLicenseKeyResponseDto,
  AdminLicenseKeyDetailDto,
  ActivationSuccessResponseDto,
  ActivationLockDto,
  LicenseNotificationDto,
  HistoricalExportResponseDto,
  CreateHistoricalExportForm,
  IncidentResponseDto,
} from '@/types'

// ============================================================================
// Shop Owner License & Payment APIs
// ============================================================================

export async function getMyLicenseStatus(): Promise<LicenseStatusDto> {
  const res = await apiClient.get<ApiResponse<LicenseStatusDto>>('/license/me')
  return res.data.data
}

export async function getPaymentInstructions(): Promise<PaymentInstructionsDto> {
  const res = await apiClient.get<ApiResponse<PaymentInstructionsDto>>('/license/payments/instructions')
  return res.data.data
}

export async function submitPaymentRequest(form: CreatePaymentRequestForm): Promise<PaymentRequestDto> {
  if (form.screenshot) {
    const formData = new FormData()
    formData.append('amount', form.amount.toString())
    formData.append('transactionReference', form.transactionReference)
    formData.append('paymentDate', form.paymentDate)
    formData.append('paymentApp', form.paymentApp)
    if (form.paymentMethod) formData.append('paymentMethod', form.paymentMethod)
    if (form.remarks) formData.append('remarks', form.remarks)
    formData.append('screenshot', form.screenshot)

    const res = await apiClient.post<ApiResponse<PaymentRequestDto>>('/license/payments/requests', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    })
    return res.data.data
  } else {
    const payload = {
      amount: form.amount,
      transactionReference: form.transactionReference,
      paymentDate: form.paymentDate,
      paymentApp: form.paymentApp,
      paymentMethod: form.paymentMethod || 'UPI',
      remarks: form.remarks,
    }
    const res = await apiClient.post<ApiResponse<PaymentRequestDto>>('/license/payments/requests', payload)
    return res.data.data
  }
}

export async function getMyPaymentRequests(): Promise<PaymentRequestDto[]> {
  const res = await apiClient.get<ApiResponse<PaymentRequestDto[]>>('/license/payments/requests')
  return res.data.data
}

export function getPaymentScreenshotUrl(id: number): string {
  const baseUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'
  return `${baseUrl}/license/payments/requests/${id}/screenshot`
}

export async function fetchScreenshotBlob(id: number): Promise<Blob> {
  const res = await apiClient.get(`/license/payments/requests/${id}/screenshot`, {
    responseType: 'blob',
  })
  return res.data
}

export async function activateLicenseKey(licenseKey: string): Promise<ActivationSuccessResponseDto> {
  const res = await apiClient.post<ApiResponse<ActivationSuccessResponseDto>>('/license/activate', {
    licenseKey,
    confirmation: true,
  })
  return res.data.data
}

export async function getMyNotifications(): Promise<LicenseNotificationDto[]> {
  const res = await apiClient.get<ApiResponse<LicenseNotificationDto[]>>('/license/notifications')
  return res.data.data
}

export async function markNotificationRead(id: number): Promise<void> {
  await apiClient.put(`/license/notifications/${id}/read`)
}

export async function createHistoricalExport(form: CreateHistoricalExportForm): Promise<HistoricalExportResponseDto> {
  const res = await apiClient.post<ApiResponse<HistoricalExportResponseDto>>('/license/export', form)
  return res.data.data
}

export function getHistoricalExportDownloadUrl(token: string): string {
  const baseUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'
  return `${baseUrl}/license/export/${token}`
}

// ============================================================================
// Super Admin Payment Review & License Key Management APIs
// ============================================================================

export async function getAdminPlatformPaymentConfig(): Promise<PlatformPaymentConfigDto> {
  const res = await apiClient.get<ApiResponse<PlatformPaymentConfigDto>>('/admin/license/payments/config')
  return res.data.data
}

export async function updateAdminPlatformPaymentConfig(
  config: PlatformPaymentConfigDto
): Promise<PlatformPaymentConfigDto> {
  const res = await apiClient.put<ApiResponse<PlatformPaymentConfigDto>>('/admin/license/payments/config', config)
  return res.data.data
}

export async function getAdminPaymentRequests(params?: {
  status?: string
  search?: string
  fromDate?: string
  toDate?: string
  page?: number
  size?: number
}): Promise<PaginatedData<PaymentRequestDto>> {
  const res = await apiClient.get<ApiResponse<PaginatedData<PaymentRequestDto>>>('/admin/license/payments/requests', {
    params,
  })
  return res.data.data
}

export async function verifyPaymentRequest(
  id: number,
  verificationData: VerifyPaymentRequestDto
): Promise<PaymentRequestDto> {
  const res = await apiClient.post<ApiResponse<PaymentRequestDto>>(`/admin/license/payments/requests/${id}/verify`, verificationData)
  return res.data.data
}

export async function rejectPaymentRequest(id: number, reason: string): Promise<PaymentRequestDto> {
  const res = await apiClient.post<ApiResponse<PaymentRequestDto>>(`/admin/license/payments/requests/${id}/reject`, {
    reason,
  })
  return res.data.data
}

export async function getKeyConfirmationDetails(paymentRequestId: number): Promise<LicenseKeyConfirmationDto> {
  const res = await apiClient.get<ApiResponse<LicenseKeyConfirmationDto>>(`/admin/license/keys/confirm/${paymentRequestId}`)
  return res.data.data
}

export async function generateLicenseKey(paymentRequestId: number, idempotencyKey?: string): Promise<GeneratedLicenseKeyResponseDto> {
  const res = await apiClient.post<ApiResponse<GeneratedLicenseKeyResponseDto>>('/admin/license/keys/generate', {
    paymentRequestId,
    idempotencyKey,
  })
  return res.data.data
}

export async function issueDirectLicenseKey(payload: {
  tenantId: string
  validityMonths?: number
  referenceNote?: string
  idempotencyKey?: string
}): Promise<GeneratedLicenseKeyResponseDto> {
  const res = await apiClient.post<ApiResponse<GeneratedLicenseKeyResponseDto>>('/admin/license/keys/issue', payload)
  return res.data.data
}

export async function regenerateLicenseKey(oldKeyId: number, reason: string, idempotencyKey?: string): Promise<GeneratedLicenseKeyResponseDto> {
  const res = await apiClient.post<ApiResponse<GeneratedLicenseKeyResponseDto>>(`/admin/license/keys/${oldKeyId}/regenerate`, {
    reason,
    idempotencyKey,
  })
  return res.data.data
}

export async function listAdminLicenseKeys(params?: { tenantId?: string; status?: string }): Promise<AdminLicenseKeyDetailDto[]> {
  const res = await apiClient.get<ApiResponse<AdminLicenseKeyDetailDto[]>>('/admin/license/keys', { params })
  return res.data.data
}

export async function listActiveActivationLocks(): Promise<ActivationLockDto[]> {
  const res = await apiClient.get<ApiResponse<ActivationLockDto[]>>('/admin/license/locks')
  return res.data.data
}

export async function unlockActivationLock(id: number, reason: string): Promise<void> {
  await apiClient.post(`/admin/license/locks/${id}/unlock`, { reason })
}

export async function suspendTenantLicense(tenantId: string, reason: string): Promise<void> {
  await apiClient.post(`/admin/license/tenants/${tenantId}/suspend`, { reason })
}

export async function resumeTenantLicense(tenantId: string, reason: string): Promise<void> {
  await apiClient.post(`/admin/license/tenants/${tenantId}/resume`, { reason })
}

export async function revokeTenantLicense(tenantId: string, reason: string): Promise<void> {
  await apiClient.post(`/admin/license/tenants/${tenantId}/revoke`, { reason })
}

// Incidents
export async function listIncidents(): Promise<IncidentResponseDto[]> {
  const res = await apiClient.get<ApiResponse<IncidentResponseDto[]>>('/admin/incidents')
  return res.data.data
}
