import { apiClient } from './client'
import type { ApiResponse } from '../types'
import type { 
  BackupEntitlementDto, 
  BackupPricingPlanDto, 
  BackupPaymentRequestDto, 
  BackupRecordDto, 
  BackupRestoreLogDto, 
  StaffBackupPermissionDto 
} from '../types/enterprise'

export async function getBackupEntitlement(): Promise<BackupEntitlementDto> {
  const res = await apiClient.get<ApiResponse<BackupEntitlementDto>>('/backup/entitlement')
  return res.data.data
}

export async function getActiveBackupPlans(): Promise<BackupPricingPlanDto[]> {
  const res = await apiClient.get<ApiResponse<BackupPricingPlanDto[]>>('/backup/plans')
  return res.data.data
}

export async function submitBackupPayment(payload: {
  planId: number
  amount: number
  paymentMethod: string
  transactionReference: string
  paymentDate: string
  screenshotPath?: string
}): Promise<BackupPaymentRequestDto> {
  const res = await apiClient.post<ApiResponse<BackupPaymentRequestDto>>('/backup/payments/submit', payload)
  return res.data.data
}

export async function getTenantBackupPayments(): Promise<BackupPaymentRequestDto[]> {
  const res = await apiClient.get<ApiResponse<BackupPaymentRequestDto[]>>('/backup/payments')
  return res.data.data
}

export async function createManualBackup(payload?: {
  backupType?: string
  dataCategories?: string[]
}): Promise<BackupRecordDto> {
  const res = await apiClient.post<ApiResponse<BackupRecordDto>>('/backup/create', payload || {})
  return res.data.data
}

export async function getBackupList(): Promise<BackupRecordDto[]> {
  const res = await apiClient.get<ApiResponse<BackupRecordDto[]>>('/backup/list')
  return res.data.data
}

export async function restoreBackup(payload: {
  backupId: number
  restoreMode: string
  selectedCategories?: string[]
  isTestRestore?: boolean
}): Promise<BackupRestoreLogDto> {
  const res = await apiClient.post<ApiResponse<BackupRestoreLogDto>>('/backup/restore', payload)
  return res.data.data
}

export async function getRestoreLogs(): Promise<BackupRestoreLogDto[]> {
  const res = await apiClient.get<ApiResponse<BackupRestoreLogDto[]>>('/backup/restore/logs')
  return res.data.data
}

export async function deleteBackupRecord(id: number): Promise<void> {
  await apiClient.delete(`/backup/${id}`)
}

export async function getStaffBackupPermissions(): Promise<StaffBackupPermissionDto[]> {
  const res = await apiClient.get<ApiResponse<StaffBackupPermissionDto[]>>('/backup/staff-permissions')
  return res.data.data
}

export async function saveStaffBackupPermission(payload: StaffBackupPermissionDto): Promise<void> {
  await apiClient.post('/backup/staff-permissions', payload)
}

// Super Admin Backup Management APIs
export async function getAdminBackupPlans(): Promise<BackupPricingPlanDto[]> {
  const res = await apiClient.get<ApiResponse<BackupPricingPlanDto[]>>('/admin/backup/plans')
  return res.data.data
}

export async function saveAdminBackupPlan(payload: Partial<BackupPricingPlanDto>): Promise<BackupPricingPlanDto> {
  const res = await apiClient.post<ApiResponse<BackupPricingPlanDto>>('/admin/backup/plans', payload)
  return res.data.data
}

export async function getAdminPendingBackupPayments(): Promise<BackupPaymentRequestDto[]> {
  const res = await apiClient.get<ApiResponse<BackupPaymentRequestDto[]>>('/admin/backup/payments/pending')
  return res.data.data
}

export async function verifyAdminBackupPayment(payload: {
  paymentRequestId: number
  status: 'APPROVED' | 'REJECTED'
  verifiedTransactionReference?: string
  rejectionReason?: string
}): Promise<BackupPaymentRequestDto> {
  const res = await apiClient.post<ApiResponse<BackupPaymentRequestDto>>('/admin/backup/payments/verify', payload)
  return res.data.data
}
