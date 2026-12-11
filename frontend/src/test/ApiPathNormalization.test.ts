import { describe, it, expect, vi, afterEach } from 'vitest'
import { apiClient } from '../api/client'
import { billingApi } from '../api/billing'
import { returnsApi } from '../api/returns'

describe('API Path Normalization (No duplicate /api/v1)', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('billingApi uses /billing/customization without /api/v1 prefix', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue({
      data: { success: true, data: { shopName: 'Test Shop' } },
    })
    await billingApi.getCustomization()
    expect(getSpy).toHaveBeenCalledWith('/billing/customization')
  })

  it('returnsApi uses /returns without /api/v1 prefix', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue({
      data: { success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0 } },
    })
    await returnsApi.getReturns()
    expect(getSpy).toHaveBeenCalledWith('/returns', { params: undefined })
  })

  it('apiClient request interceptor strips duplicate /api/v1 prefix when baseURL ends with /api/v1', () => {
    const handlers = (apiClient.interceptors.request as unknown as { handlers: Array<{ fulfilled: (cfg: Record<string, unknown>) => Record<string, unknown> }> }).handlers
    const interceptor = handlers.find((h) => typeof h?.fulfilled === 'function')
    expect(interceptor).toBeDefined()

    const result = interceptor!.fulfilled({
      baseURL: 'https://footwear-shop-management.onrender.com/api/v1',
      url: '/api/v1/billing/customization',
      headers: {},
    })
    expect(result.url).toBe('/billing/customization')
  })
})
