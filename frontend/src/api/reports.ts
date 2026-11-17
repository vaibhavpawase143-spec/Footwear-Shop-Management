import { apiClient } from './client'
import type { ApiResponse } from '../types'
import type { 
  BusinessPerformanceScoreDto, 
  CategoryReportDto, 
  CustomReportQueryDto, 
  CustomReportResultDto, 
  SavedReportDto, 
  ScheduledReportDto, 
  StaffReportPermissionDto 
} from '../types/enterprise'

export async function getPerformanceScore(): Promise<BusinessPerformanceScoreDto> {
  const res = await apiClient.get<ApiResponse<BusinessPerformanceScoreDto>>('/reports/score')
  return res.data.data
}

export async function getScoreHistory(): Promise<BusinessPerformanceScoreDto[]> {
  const res = await apiClient.get<ApiResponse<BusinessPerformanceScoreDto[]>>('/reports/score/history')
  return res.data.data
}

export async function getCategoryReport(category: string): Promise<CategoryReportDto> {
  const res = await apiClient.get<ApiResponse<CategoryReportDto>>(`/reports/categories/${category}`)
  return res.data.data
}

export async function runCustomReport(query: CustomReportQueryDto): Promise<CustomReportResultDto> {
  const res = await apiClient.post<ApiResponse<CustomReportResultDto>>('/reports/custom/run', query)
  return res.data.data
}

export async function exportCustomReport(query: CustomReportQueryDto): Promise<Blob> {
  const res = await apiClient.post('/reports/custom/export', query, { responseType: 'blob' })
  return res.data
}

export async function getSavedReports(): Promise<SavedReportDto[]> {
  const res = await apiClient.get<ApiResponse<SavedReportDto[]>>('/reports/saved')
  return res.data.data
}

export async function saveReportTemplate(payload: { name: string; description?: string; category: string; queryConfig: string; chartType?: string }): Promise<SavedReportDto> {
  const res = await apiClient.post<ApiResponse<SavedReportDto>>('/reports/saved', payload)
  return res.data.data
}

export async function deleteSavedReport(id: number): Promise<void> {
  await apiClient.delete(`/reports/saved/${id}`)
}

export async function getScheduledReports(): Promise<ScheduledReportDto[]> {
  const res = await apiClient.get<ApiResponse<ScheduledReportDto[]>>('/reports/scheduled')
  return res.data.data
}

export async function createScheduledReport(payload: { reportId?: number; reportName: string; frequency: string; deliveryTimeIst: string; recipientEmail: string; exportFormat: string }): Promise<ScheduledReportDto> {
  const res = await apiClient.post<ApiResponse<ScheduledReportDto>>('/reports/scheduled', payload)
  return res.data.data
}

export async function deleteScheduledReport(id: number): Promise<void> {
  await apiClient.delete(`/reports/scheduled/${id}`)
}

export async function getStaffReportPermissions(): Promise<StaffReportPermissionDto[]> {
  const res = await apiClient.get<ApiResponse<StaffReportPermissionDto[]>>('/reports/staff-permissions')
  return res.data.data
}

export async function saveStaffReportPermission(payload: StaffReportPermissionDto): Promise<void> {
  await apiClient.post('/reports/staff-permissions', payload)
}
