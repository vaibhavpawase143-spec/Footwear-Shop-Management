import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import { getVelocityBadge, ProductCatalogAnalyticsView } from '@/components/reports/ProductCatalogAnalyticsView'
import * as reportsApi from '@/api/reports'

vi.mock('@/api/reports', () => ({
  getProductVelocity: vi.fn(),
  getProductSales: vi.fn()
}))

describe('Product Velocity Label Accuracy Test Suite (Phase 4.12)', () => {
  describe('getVelocityBadge unit tests', () => {
    it('1. Zero gross sales displays "No Sales in Selected Period"', () => {
      render(getVelocityBadge('DEAD_STOCK', 0, 0))
      expect(screen.getByText('No Sales in Selected Period')).toBeInTheDocument()
    })

    it('2. Gross sold equals returned units displays "No Net Movement in Selected Period"', () => {
      // 5 sold - 5 returned = 0 net movement
      render(getVelocityBadge('DEAD_STOCK', 5, 0))
      expect(screen.getByText('No Net Movement in Selected Period')).toBeInTheDocument()
    })

    it('3. Returned units exceed gross sold displays "No Net Movement in Selected Period"', () => {
      // 2 sold - 5 returned = -3 net movement
      render(getVelocityBadge('DEAD_STOCK', 2, -3))
      expect(screen.getByText('No Net Movement in Selected Period')).toBeInTheDocument()
    })

    it('4. Positive net movement displays correct tier badges', () => {
      // FAST_MOVING
      const { unmount: u1 } = render(getVelocityBadge('FAST_MOVING', 25, 20))
      expect(screen.getByText('Fast Moving')).toBeInTheDocument()
      u1()

      // MODERATE
      const { unmount: u2 } = render(getVelocityBadge('MODERATE', 10, 8))
      expect(screen.getByText('Moderate')).toBeInTheDocument()
      u2()

      // SLOW_MOVING
      const { unmount: u3 } = render(getVelocityBadge('SLOW_MOVING', 4, 3))
      expect(screen.getByText('Slow Moving')).toBeInTheDocument()
      u3()
    })
  })

  describe('ProductCatalogAnalyticsView component integration tests', () => {
    beforeEach(() => {
      vi.clearAllMocks()
      vi.mocked(reportsApi.getProductSales).mockResolvedValue({
        content: [],
        totalElements: 0,
        totalPages: 0,
        size: 50,
        number: 0
      } as any)
    })

    it('renders velocity table with distinct badges for zero sales vs net zero movement', async () => {
      vi.mocked(reportsApi.getProductVelocity).mockResolvedValue([
        {
          variantId: 201,
          productId: 1,
          sku: 'SKU-ZERO-SALES',
          productName: 'Zero Sales Sneaker',
          articleNumber: 'ART-001',
          brandName: 'Nike',
          sizeValue: '42',
          grossUnitsSold: 0,
          unitsReturned: 0,
          unitsExchangedIn: 0,
          netUnitsMoved: 0,
          currentStockQuantity: 10,
          velocityClassification: 'DEAD_STOCK'
        },
        {
          variantId: 202,
          productId: 2,
          sku: 'SKU-EQUAL-RET',
          productName: 'Equal Return Boot',
          articleNumber: 'ART-002',
          brandName: 'Adidas',
          sizeValue: '43',
          grossUnitsSold: 5,
          unitsReturned: 5,
          unitsExchangedIn: 0,
          netUnitsMoved: 0,
          currentStockQuantity: 8,
          velocityClassification: 'DEAD_STOCK'
        },
        {
          variantId: 203,
          productId: 3,
          sku: 'SKU-EXCEED-RET',
          productName: 'Exceed Return Loafer',
          articleNumber: 'ART-003',
          brandName: 'Puma',
          sizeValue: '41',
          grossUnitsSold: 2,
          unitsReturned: 5,
          unitsExchangedIn: 0,
          netUnitsMoved: -3,
          currentStockQuantity: 5,
          velocityClassification: 'DEAD_STOCK'
        },
        {
          variantId: 204,
          productId: 4,
          sku: 'SKU-POS-NET',
          productName: 'High Velocity Runner',
          articleNumber: 'ART-004',
          brandName: 'Reebok',
          sizeValue: '44',
          grossUnitsSold: 30,
          unitsReturned: 2,
          unitsExchangedIn: 0,
          netUnitsMoved: 28,
          currentStockQuantity: 15,
          velocityClassification: 'FAST_MOVING'
        }
      ] as any)

      render(<ProductCatalogAnalyticsView />)

      await waitFor(() => {
        // Zero gross sales item
        expect(screen.getByText('Zero Sales Sneaker')).toBeInTheDocument()
        expect(screen.getByText('No Sales in Selected Period')).toBeInTheDocument()

        // Gross sold > 0 and net <= 0 items (two items)
        expect(screen.getByText('Equal Return Boot')).toBeInTheDocument()
        expect(screen.getByText('Exceed Return Loafer')).toBeInTheDocument()
        const noNetBadges = screen.getAllByText('No Net Movement in Selected Period')
        expect(noNetBadges).toHaveLength(2)

        // Positive movement item
        expect(screen.getByText('High Velocity Runner')).toBeInTheDocument()
        expect(screen.getAllByText('Fast Moving').length).toBeGreaterThanOrEqual(1)
      })
    })
  })
})
