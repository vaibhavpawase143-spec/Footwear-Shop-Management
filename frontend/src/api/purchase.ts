import { apiClient } from './client'
import type { ApiResponse } from '@/types'
import type {
  SupplierDto,
  SaveSupplierRequest,
  PurchaseOrderDto,
  CreatePurchaseOrderRequest,
  GrnDto,
  ReceiveGrnRequest,
  SupplierLedgerEntryDto,
  SupplierPaymentDto,
  RecordSupplierPaymentRequest,
  PurchaseReturnDto,
  CreatePurchaseReturnRequest
} from '@/types/purchase'

export async function getSuppliers(): Promise<SupplierDto[]> {
  const res = await apiClient.get<ApiResponse<SupplierDto[]>>('/purchases/suppliers')
  return res.data.data || []
}

export async function createSupplier(payload: SaveSupplierRequest): Promise<SupplierDto> {
  const res = await apiClient.post<ApiResponse<SupplierDto>>('/purchases/suppliers', payload)
  return res.data.data
}

export async function updateSupplier(id: number, payload: SaveSupplierRequest): Promise<SupplierDto> {
  const res = await apiClient.put<ApiResponse<SupplierDto>>(`/purchases/suppliers/${id}`, payload)
  return res.data.data
}

export async function deactivateSupplier(id: number): Promise<void> {
  await apiClient.delete(`/purchases/suppliers/${id}`)
}

export async function getPurchaseOrders(locationId?: number, status?: string): Promise<PurchaseOrderDto[]> {
  const res = await apiClient.get<ApiResponse<PurchaseOrderDto[]>>('/purchases/orders', {
    params: {
      ...(locationId ? { locationId } : {}),
      ...(status ? { status } : {})
    }
  })
  return res.data.data || []
}

export async function createPurchaseOrder(payload: CreatePurchaseOrderRequest): Promise<PurchaseOrderDto> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderDto>>('/purchases/orders', payload)
  return res.data.data
}

export async function submitPurchaseOrder(id: number): Promise<PurchaseOrderDto> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderDto>>(`/purchases/orders/${id}/submit`)
  return res.data.data
}

export async function cancelPurchaseOrder(id: number): Promise<PurchaseOrderDto> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderDto>>(`/purchases/orders/${id}/cancel`)
  return res.data.data
}

export async function getGrns(locationId?: number): Promise<GrnDto[]> {
  const res = await apiClient.get<ApiResponse<GrnDto[]>>('/purchases/grns', {
    params: locationId ? { locationId } : undefined
  })
  return res.data.data || []
}

export async function receiveGrn(payload: ReceiveGrnRequest): Promise<GrnDto> {
  const res = await apiClient.post<ApiResponse<GrnDto>>('/purchases/grns', payload)
  return res.data.data
}

export async function downloadPurchaseOrderPdf(id: number): Promise<Blob> {
  const res = await apiClient.get(`/purchases/orders/${id}/pdf`, { responseType: 'blob' })
  return res.data
}

export async function downloadGrnPdf(id: number): Promise<Blob> {
  const res = await apiClient.get(`/purchases/grns/${id}/pdf`, { responseType: 'blob' })
  return res.data
}

export async function downloadGrnLabelsPdf(id: number): Promise<Blob> {
  const res = await apiClient.get(`/purchases/grns/${id}/labels/pdf`, { responseType: 'blob' })
  return res.data
}

export async function downloadGrnLabelsZpl(id: number): Promise<Blob> {
  const res = await apiClient.get(`/purchases/grns/${id}/labels/zpl`, { responseType: 'blob' })
  return res.data
}

export async function downloadVariantLabelsPdf(variantIds: number[], copies: number = 1): Promise<Blob> {
  const res = await apiClient.get('/catalog/labels/pdf', {
    params: { variantIds: variantIds.join(','), copies },
    responseType: 'blob'
  })
  return res.data
}

export async function downloadVariantLabelsZpl(variantIds: number[], copies: number = 1): Promise<Blob> {
  const res = await apiClient.get('/catalog/labels/zpl', {
    params: { variantIds: variantIds.join(','), copies },
    responseType: 'blob'
  })
  return res.data
}

export async function getSupplierLedger(supplierId: number): Promise<SupplierLedgerEntryDto[]> {
  const res = await apiClient.get<ApiResponse<SupplierLedgerEntryDto[]>>(`/purchases/suppliers/${supplierId}/ledger`)
  return res.data.data || []
}

export async function getSupplierPayments(supplierId?: number): Promise<SupplierPaymentDto[]> {
  const res = await apiClient.get<ApiResponse<SupplierPaymentDto[]>>('/purchases/payments', {
    params: supplierId ? { supplierId } : undefined
  })
  return res.data.data || []
}

export async function recordSupplierPayment(payload: RecordSupplierPaymentRequest): Promise<SupplierPaymentDto> {
  const res = await apiClient.post<ApiResponse<SupplierPaymentDto>>('/purchases/payments', payload)
  return res.data.data
}

export async function getPurchaseReturns(locationId?: number): Promise<PurchaseReturnDto[]> {
  const res = await apiClient.get<ApiResponse<PurchaseReturnDto[]>>('/purchases/returns', {
    params: locationId ? { locationId } : undefined
  })
  return res.data.data || []
}

export async function createPurchaseReturn(payload: CreatePurchaseReturnRequest): Promise<PurchaseReturnDto> {
  const res = await apiClient.post<ApiResponse<PurchaseReturnDto>>('/purchases/returns', payload)
  return res.data.data
}
