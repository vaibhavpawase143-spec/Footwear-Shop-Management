import { apiClient } from './client'
import type { ApiResponse, PaginatedData } from '@/types'
import type {
  BrandDto,
  CreateBrandRequest,
  UpdateBrandRequest,
  CategoryDto,
  CreateCategoryRequest,
  FootwearSizeSystemDto,
  FootwearSizeDto,
  SizeConversionDto,
  ProductDto,
  CreateProductRequest,
  UpdateProductRequest,
  ProductVariantDto,
  CreateVariantRequest,
  UpdateVariantRequest,
  ProductFilterCriteria
} from '@/types/catalog'

// --- BRANDS ---
export async function fetchBrands(page = 0, size = 20): Promise<PaginatedData<BrandDto>> {
  const response = await apiClient.get<ApiResponse<PaginatedData<BrandDto>>>(`/catalog/brands?page=${page}&size=${size}`)
  return response.data.data
}

export async function fetchActiveBrands(): Promise<BrandDto[]> {
  const response = await apiClient.get<ApiResponse<BrandDto[]>>('/catalog/brands/active')
  return response.data.data
}

export async function createBrand(data: CreateBrandRequest): Promise<BrandDto> {
  const response = await apiClient.post<ApiResponse<BrandDto>>('/catalog/brands', data)
  return response.data.data
}

export async function updateBrand(id: number, data: UpdateBrandRequest): Promise<BrandDto> {
  const response = await apiClient.put<ApiResponse<BrandDto>>(`/catalog/brands/${id}`, data)
  return response.data.data
}

export async function toggleBrandStatus(id: number): Promise<BrandDto> {
  const response = await apiClient.patch<ApiResponse<BrandDto>>(`/catalog/brands/${id}/toggle-status`)
  return response.data.data
}

// --- CATEGORIES ---
export async function fetchCategoryTree(): Promise<CategoryDto[]> {
  const response = await apiClient.get<ApiResponse<CategoryDto[]>>('/catalog/categories')
  return response.data.data
}

export async function fetchAllCategories(): Promise<CategoryDto[]> {
  const response = await apiClient.get<ApiResponse<CategoryDto[]>>('/catalog/categories/all')
  return response.data.data
}

export async function createCategory(data: CreateCategoryRequest): Promise<CategoryDto> {
  const response = await apiClient.post<ApiResponse<CategoryDto>>('/catalog/categories', data)
  return response.data.data
}

export async function toggleCategoryStatus(id: number): Promise<CategoryDto> {
  const response = await apiClient.patch<ApiResponse<CategoryDto>>(`/catalog/categories/${id}/toggle-status`)
  return response.data.data
}

// --- FOOTWEAR SIZE SYSTEMS & CONVERSIONS ---
export async function fetchSizeSystems(): Promise<FootwearSizeSystemDto[]> {
  const response = await apiClient.get<ApiResponse<FootwearSizeSystemDto[]>>('/catalog/sizes/systems')
  return response.data.data
}

export async function fetchSizesForSystem(systemCode = 'EU', gender?: string): Promise<FootwearSizeDto[]> {
  const params = new URLSearchParams()
  params.append('systemCode', systemCode)
  if (gender) params.append('gender', gender)
  const response = await apiClient.get<ApiResponse<FootwearSizeDto[]>>(`/catalog/sizes?${params.toString()}`)
  return response.data.data
}

export async function fetchSizeConversions(fromSystem?: string, sizeValue?: string): Promise<SizeConversionDto[]> {
  const params = new URLSearchParams()
  if (fromSystem) params.append('fromSystem', fromSystem)
  if (sizeValue) params.append('sizeValue', sizeValue)
  const response = await apiClient.get<ApiResponse<SizeConversionDto[]>>(`/catalog/sizes/conversions?${params.toString()}`)
  return response.data.data
}

// --- PRODUCTS ---
export async function searchProducts(
  criteria?: ProductFilterCriteria,
  page = 0,
  size = 20
): Promise<PaginatedData<ProductDto>> {
  const params = new URLSearchParams()
  params.append('page', page.toString())
  params.append('size', size.toString())

  if (criteria?.keyword) params.append('keyword', criteria.keyword)
  if (criteria?.brandId) params.append('brandId', criteria.brandId.toString())
  if (criteria?.categoryId) params.append('categoryId', criteria.categoryId.toString())
  if (criteria?.gender) params.append('gender', criteria.gender)
  if (criteria?.status) params.append('status', criteria.status)
  if (criteria?.minPrice) params.append('minPrice', criteria.minPrice.toString())
  if (criteria?.maxPrice) params.append('maxPrice', criteria.maxPrice.toString())

  const response = await apiClient.get<ApiResponse<PaginatedData<ProductDto>>>(`/catalog/products?${params.toString()}`)
  return response.data.data
}

export async function fetchProduct(id: number): Promise<ProductDto> {
  const response = await apiClient.get<ApiResponse<ProductDto>>(`/catalog/products/${id}`)
  return response.data.data
}

export async function createProduct(data: CreateProductRequest): Promise<ProductDto> {
  const response = await apiClient.post<ApiResponse<ProductDto>>('/catalog/products', data)
  return response.data.data
}

export async function updateProduct(id: number, data: UpdateProductRequest): Promise<ProductDto> {
  const response = await apiClient.put<ApiResponse<ProductDto>>(`/catalog/products/${id}`, data)
  return response.data.data
}

export async function deleteProduct(id: number): Promise<void> {
  await apiClient.delete(`/catalog/products/${id}`)
}

export async function archiveProduct(id: number): Promise<ProductDto> {
  const response = await apiClient.post<ApiResponse<ProductDto>>(`/catalog/products/${id}/archive`)
  return response.data.data
}

export async function reactivateProduct(id: number): Promise<ProductDto> {
  const response = await apiClient.post<ApiResponse<ProductDto>>(`/catalog/products/${id}/reactivate`)
  return response.data.data
}

// --- PRODUCT VARIANTS ---
export async function fetchVariantsForProduct(productId: number): Promise<ProductVariantDto[]> {
  const response = await apiClient.get<ApiResponse<ProductVariantDto[]>>(`/catalog/variants/products/${productId}`)
  return response.data.data
}

export async function addVariant(productId: number, data: CreateVariantRequest): Promise<ProductVariantDto> {
  const response = await apiClient.post<ApiResponse<ProductVariantDto>>(`/catalog/variants/products/${productId}`, data)
  return response.data.data
}

export async function updateVariant(id: number, data: UpdateVariantRequest): Promise<ProductVariantDto> {
  const response = await apiClient.put<ApiResponse<ProductVariantDto>>(`/catalog/variants/${id}`, data)
  return response.data.data
}

export async function deleteVariant(id: number): Promise<void> {
  await apiClient.delete(`/catalog/variants/${id}`)
}

export async function archiveVariant(id: number): Promise<ProductVariantDto> {
  const response = await apiClient.post<ApiResponse<ProductVariantDto>>(`/catalog/variants/${id}/archive`)
  return response.data.data
}

export async function reactivateVariant(id: number): Promise<ProductVariantDto> {
  const response = await apiClient.post<ApiResponse<ProductVariantDto>>(`/catalog/variants/${id}/reactivate`)
  return response.data.data
}

export async function lookupVariant(params: { barcode?: string; sku?: string }): Promise<ProductVariantDto> {
  const query = new URLSearchParams()
  if (params.barcode) query.append('barcode', params.barcode)
  if (params.sku) query.append('sku', params.sku)
  const response = await apiClient.get<ApiResponse<ProductVariantDto>>(`/catalog/variants/lookup?${query.toString()}`)
  return response.data.data
}

