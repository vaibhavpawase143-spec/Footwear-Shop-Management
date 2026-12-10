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
import type {
  SalesOverviewDto,
  SalesTrendItemDto,
  HourlyRushItemDto,
  ProductSalesDto,
  ProductVelocityDto,
  InventorySummaryDto,
  CustomerUdhariSummaryDto,
  RegisterEodDto,
  GstAnalyticsDto,
  ComparativeSalesOverviewDto,
  StaffPerformanceReportDto,
  BrandCategoryContributionDto,
  PageResponse
} from '../types/reports'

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

export async function exportCustomReport(query: CustomReportQueryDto, format: 'EXCEL' | 'PDF' = 'EXCEL'): Promise<Blob> {
  const res = await apiClient.post('/reports/custom/export', query, {
    params: { format },
    responseType: 'blob'
  })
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

export async function runScheduledReportNow(id: number): Promise<{
  scheduleId: number
  reportName: string
  status: string
  recipientEmail?: string
  message: string
  executedAt: string
}> {
  const res = await apiClient.post<ApiResponse<any>>(`/reports/scheduled/${id}/run-now`)
  return res.data.data
}

export async function getStaffReportPermissions(): Promise<StaffReportPermissionDto[]> {
  const res = await apiClient.get<ApiResponse<StaffReportPermissionDto[]>>('/reports/staff-permissions')
  return res.data.data
}

export async function saveStaffReportPermission(payload: StaffReportPermissionDto): Promise<void> {
  await apiClient.post('/reports/staff-permissions', payload)
}

// =============================================================================
// REPORT EXPORT API (Excel & PDF)
// =============================================================================

export async function exportReportExcel(category: string): Promise<Blob> {
  const cat = category.toUpperCase().trim()
  const res = await apiClient.get(`/reports/exports/category/${cat}/excel`, { responseType: 'blob' })
  return res.data
}

export async function exportReportPdf(category: string): Promise<Blob> {
  const cat = category.toUpperCase().trim()
  const res = await apiClient.get(`/reports/exports/category/${cat}/pdf`, { responseType: 'blob' })
  return res.data
}

export async function exportSalesOverviewExcel(startDate?: string, endDate?: string, locationId?: number): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/sales/excel', {
    params: { startDate, endDate, locationId },
    responseType: 'blob'
  })
  return res.data
}

export async function exportSalesOverviewPdf(startDate?: string, endDate?: string, locationId?: number): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/sales/pdf', {
    params: { startDate, endDate, locationId },
    responseType: 'blob'
  })
  return res.data
}

export async function exportInventoryReportExcel(locationId?: number): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/inventory/excel', {
    params: locationId ? { locationId } : undefined,
    responseType: 'blob'
  })
  return res.data
}

export async function exportInventoryReportPdf(locationId?: number): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/inventory/pdf', {
    params: locationId ? { locationId } : undefined,
    responseType: 'blob'
  })
  return res.data
}

export async function exportUdhariReportExcel(): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/udhari/excel', { responseType: 'blob' })
  return res.data
}

export async function exportUdhariReportPdf(): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/udhari/pdf', { responseType: 'blob' })
  return res.data
}

export async function exportRegisterEodExcel(startDate?: string, endDate?: string, locationId?: number): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/register-eod/excel', {
    params: { startDate, endDate, locationId },
    responseType: 'blob'
  })
  return res.data
}

export async function exportRegisterEodPdf(startDate?: string, endDate?: string, locationId?: number): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/register-eod/pdf', {
    params: { startDate, endDate, locationId },
    responseType: 'blob'
  })
  return res.data
}

export async function exportGstReportExcel(startDate?: string, endDate?: string): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/gst/excel', {
    params: { startDate, endDate },
    responseType: 'blob'
  })
  return res.data
}

export async function exportGstReportPdf(startDate?: string, endDate?: string): Promise<Blob> {
  const res = await apiClient.get('/reports/exports/gst/pdf', {
    params: { startDate, endDate },
    responseType: 'blob'
  })
  return res.data
}

// =============================================================================
// MODERN ANALYTICS API GET METHODS
// =============================================================================

export async function getSalesOverview(startDate?: string, endDate?: string, locationId?: number): Promise<SalesOverviewDto> {
  const res = await apiClient.get<ApiResponse<SalesOverviewDto>>('/reports/sales/overview', {
    params: { startDate, endDate, locationId }
  })
  return res.data.data
}

export async function getSalesComparison(
  startDate?: string,
  endDate?: string,
  comparisonMode: string = 'PREVIOUS_PERIOD',
  locationId?: number
): Promise<ComparativeSalesOverviewDto> {
  const res = await apiClient.get<ApiResponse<ComparativeSalesOverviewDto>>('/reports/sales/comparison', {
    params: { startDate, endDate, comparisonMode, locationId }
  })
  return res.data.data
}

export async function getSalespersonPerformance(
  startDate?: string,
  endDate?: string
): Promise<StaffPerformanceReportDto> {
  const res = await apiClient.get<ApiResponse<StaffPerformanceReportDto>>('/reports/sales/salesperson-performance', {
    params: { startDate, endDate }
  })
  return res.data.data
}

export async function getSalesTrend(startDate?: string, endDate?: string, locationId?: number): Promise<SalesTrendItemDto[]> {
  const res = await apiClient.get<ApiResponse<SalesTrendItemDto[]>>('/reports/sales/trend', {
    params: { startDate, endDate, locationId }
  })
  return res.data.data
}

export async function getHourlyRush(startDate?: string, endDate?: string, locationId?: number): Promise<HourlyRushItemDto[]> {
  const res = await apiClient.get<ApiResponse<HourlyRushItemDto[]>>('/reports/sales/hourly-rush', {
    params: { startDate, endDate, locationId }
  })
  return res.data.data
}

export async function getProductSales(
  startDate?: string,
  endDate?: string,
  page: number = 0,
  size: number = 20,
  locationId?: number
): Promise<PageResponse<ProductSalesDto>> {
  const res = await apiClient.get<ApiResponse<PageResponse<ProductSalesDto>>>('/reports/sales/products', {
    params: { startDate, endDate, page, size, locationId }
  })
  return res.data.data
}

export async function getProductVelocity(startDate?: string, endDate?: string): Promise<ProductVelocityDto[]> {
  const res = await apiClient.get<ApiResponse<ProductVelocityDto[]>>('/reports/sales/velocity', {
    params: { startDate, endDate }
  })
  return res.data.data
}

export async function getInventorySummary(locationId?: number): Promise<InventorySummaryDto> {
  const res = await apiClient.get<ApiResponse<InventorySummaryDto>>('/reports/inventory/summary', {
    params: { locationId }
  })
  return res.data.data
}

export async function getCustomerUdhariSummary(): Promise<CustomerUdhariSummaryDto> {
  const res = await apiClient.get<ApiResponse<CustomerUdhariSummaryDto>>('/reports/udhari/summary')
  return res.data.data
}

export async function getRegisterEod(startDate?: string, endDate?: string, locationId?: number): Promise<RegisterEodDto> {
  const res = await apiClient.get<ApiResponse<RegisterEodDto>>('/reports/payments/register-eod', {
    params: { startDate, endDate, locationId }
  })
  return res.data.data
}

export async function getGstOverview(startDate?: string, endDate?: string): Promise<GstAnalyticsDto> {
  const res = await apiClient.get<ApiResponse<GstAnalyticsDto>>('/reports/gst/overview', {
    params: { startDate, endDate }
  })
  return res.data.data
}

export async function getCatalogContribution(
  startDate?: string,
  endDate?: string,
  locationId?: number
): Promise<BrandCategoryContributionDto> {
  const res = await apiClient.get<ApiResponse<BrandCategoryContributionDto>>('/reports/catalog/contribution', {
    params: { startDate, endDate, locationId }
  })
  return res.data.data
}

export async function getPlatformConsolidation(params: {
  startDate?: string
  endDate?: string
  tenantIds?: string[]
  sortBy?: string
  sortDirection?: 'ASC' | 'DESC'
  page?: number
  size?: number
}): Promise<import('@/types/enterprise').PlatformConsolidationDto> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').PlatformConsolidationDto>>(
    '/reports/platform/consolidation',
    {
      params: {
        startDate: params.startDate,
        endDate: params.endDate,
        tenantIds: params.tenantIds && params.tenantIds.length > 0 ? params.tenantIds.join(',') : undefined,
        sortBy: params.sortBy,
        sortDirection: params.sortDirection,
        page: params.page,
        size: params.size
      }
    }
  )
  return res.data.data
}

async function fetchExportBlob(url: string, params?: Record<string, any>): Promise<Blob> {
  const res = await apiClient.get(url, { params, responseType: 'blob' })
  return res.data
}

export function exportStaffPerformanceExcel(startDate?: string, endDate?: string): Promise<Blob> {
  return fetchExportBlob('/reports/export/staff-performance/excel', { startDate, endDate })
}

export function exportStaffPerformancePdf(startDate?: string, endDate?: string): Promise<Blob> {
  return fetchExportBlob('/reports/export/staff-performance/pdf', { startDate, endDate })
}

export function exportContributionExcel(startDate?: string, endDate?: string): Promise<Blob> {
  return fetchExportBlob('/reports/export/contribution/excel', { startDate, endDate })
}

export function exportContributionPdf(startDate?: string, endDate?: string): Promise<Blob> {
  return fetchExportBlob('/reports/export/contribution/pdf', { startDate, endDate })
}

export function exportPlatformConsolidationExcel(params: {
  startDate?: string
  endDate?: string
  tenantIds?: string[]
  sortBy?: string
  sortDirection?: 'ASC' | 'DESC'
}): Promise<Blob> {
  return fetchExportBlob('/reports/export/platform-consolidation/excel', {
    startDate: params.startDate,
    endDate: params.endDate,
    tenantIds: params.tenantIds && params.tenantIds.length > 0 ? params.tenantIds.join(',') : undefined,
    sortBy: params.sortBy,
    sortDirection: params.sortDirection
  })
}

export function exportPlatformConsolidationPdf(params: {
  startDate?: string
  endDate?: string
  tenantIds?: string[]
  sortBy?: string
  sortDirection?: 'ASC' | 'DESC'
}): Promise<Blob> {
  return fetchExportBlob('/reports/export/platform-consolidation/pdf', {
    startDate: params.startDate,
    endDate: params.endDate,
    tenantIds: params.tenantIds && params.tenantIds.length > 0 ? params.tenantIds.join(',') : undefined,
    sortBy: params.sortBy,
    sortDirection: params.sortDirection
  })
}

export async function getOperationalAlerts(locationId?: number): Promise<import('@/types/enterprise').OperationalAlertDto[]> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').OperationalAlertDto[]>>('/reports/alerts', {
    params: locationId ? { locationId } : undefined
  })
  return res.data.data
}

export async function getCacheMetrics(): Promise<import('@/types/enterprise').AnalyticsCacheMetricsSnapshot> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').AnalyticsCacheMetricsSnapshot>>('/reports/cache/metrics')
  return res.data.data
}

export async function getLocations(): Promise<import('@/types/enterprise').LocationDto[]> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').LocationDto[]>>('/locations')
  return res.data.data
}

export async function createLocation(payload: {
  code: string
  name: string
  locationType: 'STORE' | 'WAREHOUSE'
  city?: string
  state?: string
}): Promise<import('@/types/enterprise').LocationDto> {
  const res = await apiClient.post<ApiResponse<import('@/types/enterprise').LocationDto>>('/locations', payload)
  return res.data.data
}

export async function getStockTransfers(): Promise<import('@/types/enterprise').StockTransferDto[]> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').StockTransferDto[]>>('/locations/transfers')
  return res.data.data
}

export async function dispatchStockTransfer(id: number): Promise<import('@/types/enterprise').StockTransferDto> {
  const res = await apiClient.post<ApiResponse<import('@/types/enterprise').StockTransferDto>>(`/locations/transfers/${id}/dispatch`)
  return res.data.data
}

export async function receiveStockTransfer(id: number): Promise<import('@/types/enterprise').StockTransferDto> {
  const res = await apiClient.post<ApiResponse<import('@/types/enterprise').StockTransferDto>>(`/locations/transfers/${id}/receive`)
  return res.data.data
}

export async function cancelStockTransfer(id: number): Promise<import('@/types/enterprise').StockTransferDto> {
  const res = await apiClient.post<ApiResponse<import('@/types/enterprise').StockTransferDto>>(`/locations/transfers/${id}/cancel`)
  return res.data.data
}

export async function getLocationConsolidation(params?: {
  startDate?: string
  endDate?: string
  locationId?: number
}): Promise<import('@/types/enterprise').LocationConsolidationDto> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').LocationConsolidationDto>>(
    '/reports/locations/consolidation',
    { params }
  )
  return res.data.data
}

export async function createStockTransfer(payload: {
  sourceLocationId: number
  destinationLocationId: number
  notes?: string
  items: { variantId: number; quantity: number }[]
}): Promise<import('@/types/enterprise').StockTransferDto> {
  const res = await apiClient.post<ApiResponse<import('@/types/enterprise').StockTransferDto>>('/locations/transfers', payload)
  return res.data.data
}

export function exportLocationConsolidationExcel(params?: {
  startDate?: string
  endDate?: string
  locationId?: number
}): Promise<Blob> {
  return fetchExportBlob('/reports/export/locations-consolidation/excel', params)
}

export function exportLocationConsolidationPdf(params?: {
  startDate?: string
  endDate?: string
  locationId?: number
}): Promise<Blob> {
  return fetchExportBlob('/reports/export/locations-consolidation/pdf', params)
}

export function exportSalesComparisonExcel(
  startDate?: string,
  endDate?: string,
  comparisonMode: string = 'PREVIOUS_PERIOD'
): Promise<Blob> {
  return fetchExportBlob('/reports/export/sales-comparison/excel', { startDate, endDate, comparisonMode })
}

export function exportSalesComparisonPdf(
  startDate?: string,
  endDate?: string,
  comparisonMode: string = 'PREVIOUS_PERIOD'
): Promise<Blob> {
  return fetchExportBlob('/reports/export/sales-comparison/pdf', { startDate, endDate, comparisonMode })
}

export async function getStaffLocationPermissions(): Promise<import('@/types/enterprise').StaffLocationPermissionDto[]> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').StaffLocationPermissionDto[]>>('/locations/staff-permissions')
  return res.data.data
}

export async function saveStaffLocationPermission(
  payload: import('@/types/enterprise').StaffLocationPermissionDto
): Promise<import('@/types/enterprise').StaffLocationPermissionDto> {
  const res = await apiClient.post<ApiResponse<import('@/types/enterprise').StaffLocationPermissionDto>>('/locations/staff-permissions', payload)
  return res.data.data
}

export async function deleteStaffLocationPermission(userId: number): Promise<void> {
  await apiClient.delete(`/locations/staff-permissions/${userId}`)
}

export async function getStockTransferSummary(locationId?: number): Promise<import('@/types/enterprise').StockTransferSummaryDto> {
  const res = await apiClient.get<ApiResponse<import('@/types/enterprise').StockTransferSummaryDto>>(
    '/reports/locations/transfers-summary',
    { params: { locationId } }
  )
  return res.data.data
}

export function exportStockTransfersExcel(locationId?: number): Promise<Blob> {
  return fetchExportBlob('/reports/export/stock-transfers/excel', { locationId })
}

export function exportStockTransfersPdf(locationId?: number): Promise<Blob> {
  return fetchExportBlob('/reports/export/stock-transfers/pdf', { locationId })
}

export async function searchVariantsForTransfer(search: string, locationId?: number): Promise<{ id: number; sku: string; productName: string; sizeValue: string; color: string }[]> {
  const res = await apiClient.get<ApiResponse<any[]>>('/pos/products/search', {
    params: { query: search, ...(locationId ? { locationId } : {}) }
  })
  return res.data.data || []
}

export async function getSupplierPayableAging(): Promise<import('@/types/reports').SupplierPayableAgingDto> {
  const res = await apiClient.get<ApiResponse<import('@/types/reports').SupplierPayableAgingDto>>('/reports/purchases/payable-aging')
  return res.data.data
}

export async function getExpenseCategoryBreakdown(
  startDate?: string,
  endDate?: string,
  locationId?: number
): Promise<import('@/types/reports').ExpenseCategoryBreakdownDto> {
  const res = await apiClient.get<ApiResponse<import('@/types/reports').ExpenseCategoryBreakdownDto>>('/reports/expenses/category-breakdown', {
    params: { startDate, endDate, locationId }
  })
  return res.data.data
}



