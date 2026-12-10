import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { CatalogDashboard } from '@/components/CatalogDashboard'
import * as reportsApi from '@/api/reports'
import * as purchaseApi from '@/api/purchase'

vi.mock('@/components/ProductList', () => ({ ProductList: () => <div>ProductList</div> }))
vi.mock('@/components/BrandManagement', () => ({ BrandManagement: () => <div>BrandManagement</div> }))
vi.mock('@/components/CategoryManagement', () => ({ CategoryManagement: () => <div>CategoryManagement</div> }))
vi.mock('@/components/FootwearSizeMatrixView', () => ({ FootwearSizeMatrixView: () => <div>SizeMatrix</div> }))
vi.mock('@/components/BarcodeScannerSimulator', () => ({ BarcodeScannerSimulator: () => <div>Scanner</div> }))

vi.mock('@/api/reports', () => ({
  searchVariantsForTransfer: vi.fn()
}))

vi.mock('@/api/purchase', () => ({
  downloadVariantLabelsPdf: vi.fn(),
  downloadVariantLabelsZpl: vi.fn()
}))

describe('CatalogDashboard Barcode Label Printing (Phase A)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    global.URL.createObjectURL = vi.fn(() => 'blob:mock-url')
    global.URL.revokeObjectURL = vi.fn()
  })

  it('opens Print Barcode Labels panel, searches variant, and downloads label PDF', async () => {
    vi.mocked(reportsApi.searchVariantsForTransfer).mockResolvedValueOnce([
      { id: 77, sku: 'SKU-77', productName: 'Oxford Black', sizeValue: '9', color: 'Black' }
    ])
    vi.mocked(purchaseApi.downloadVariantLabelsPdf).mockResolvedValueOnce(new Blob(['pdf'], { type: 'application/pdf' }))

    render(<CatalogDashboard />)

    fireEvent.click(screen.getByRole('button', { name: /Print Barcode Labels/i }))
    fireEvent.change(screen.getByPlaceholderText(/Search SKU or product for labels/i), {
      target: { value: 'Oxford' }
    })
    fireEvent.click(screen.getByRole('button', { name: /Find Variant/i }))

    await waitFor(() => {
      expect(screen.getByLabelText('Label Variant')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByRole('button', { name: /Download Label PDF/i }))

    await waitFor(() => {
      expect(purchaseApi.downloadVariantLabelsPdf).toHaveBeenCalledWith([77], 3)
    })

    vi.mocked(purchaseApi.downloadVariantLabelsZpl).mockResolvedValueOnce(new Blob(['^XA^XZ'], { type: 'text/plain' }))
    fireEvent.click(screen.getByRole('button', { name: /Download ZPL Labels/i }))
    await waitFor(() => {
      expect(purchaseApi.downloadVariantLabelsZpl).toHaveBeenCalledWith([77], 3)
    })
  })
})
