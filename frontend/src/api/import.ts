import { apiClient } from './client'
import type { ApiResponse } from '../types'
import type { 
  ImportDraftDto, 
  ImportSummaryDto, 
  ImportCommitRequestDto 
} from '../types/enterprise'

export async function downloadExcelTemplate(): Promise<Blob> {
  const res = await apiClient.get('/import/template', { responseType: 'blob' })
  return res.data
}

export async function uploadImportDraft(file: File, imagesZip?: File, draftName?: string): Promise<ImportDraftDto> {
  const formData = new FormData()
  formData.append('file', file)
  if (imagesZip) {
    formData.append('imagesZip', imagesZip)
  }
  if (draftName) {
    formData.append('draftName', draftName)
  }

  const res = await apiClient.post<ApiResponse<ImportDraftDto>>('/import/drafts', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  return res.data.data
}

export async function getImportDrafts(): Promise<ImportDraftDto[]> {
  const res = await apiClient.get<ApiResponse<ImportDraftDto[]>>('/import/drafts')
  return res.data.data
}

export async function getImportDraftDetails(id: number): Promise<ImportDraftDto> {
  const res = await apiClient.get<ApiResponse<ImportDraftDto>>(`/import/drafts/${id}`)
  return res.data.data
}

export async function acquireDraftLock(id: number): Promise<void> {
  await apiClient.post(`/import/drafts/${id}/lock`)
}

export async function releaseDraftLock(id: number): Promise<void> {
  await apiClient.post(`/import/drafts/${id}/unlock`)
}

export async function deleteImportDraft(id: number): Promise<void> {
  await apiClient.delete(`/import/drafts/${id}`)
}

export async function commitImportDraft(payload: ImportCommitRequestDto): Promise<ImportSummaryDto> {
  const res = await apiClient.post<ApiResponse<ImportSummaryDto>>('/import/commit', payload)
  return res.data.data
}

export async function getImportHistories(): Promise<ImportSummaryDto[]> {
  const res = await apiClient.get<ApiResponse<ImportSummaryDto[]>>('/import/history')
  return res.data.data
}
