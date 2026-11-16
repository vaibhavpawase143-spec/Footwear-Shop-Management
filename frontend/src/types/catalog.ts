/**
 * Catalog & Footwear Domain Types and API Contracts
 */

export interface BrandDto {
  id: number
  name: string
  code: string
  description?: string
  logoUrl?: string
  website?: string
  isActive: boolean
  createdAt: string
  updatedAt: string
}

export interface CreateBrandRequest {
  name: string
  code: string
  description?: string
  logoUrl?: string
  website?: string
}

export interface UpdateBrandRequest {
  name?: string
  code?: string
  description?: string
  logoUrl?: string
  website?: string
  isActive?: boolean
}

export interface CategoryDto {
  id: number
  name: string
  code: string
  description?: string
  parentId?: number
  parentName?: string
  isActive: boolean
  subcategories?: CategoryDto[]
  createdAt: string
  updatedAt: string
}

export interface CreateCategoryRequest {
  name: string
  code: string
  description?: string
  parentId?: number
}

export interface FootwearSizeSystemDto {
  id: number
  code: string
  name: string
  region: string
  description?: string
  sizes?: FootwearSizeDto[]
}

export interface FootwearSizeDto {
  id: number
  systemId: number
  systemCode: string
  sizeValue: string
  sortOrder: number
  gender: string
}

export interface SizeConversionDto {
  id: number
  fromSizeId: number
  fromSystemCode: string
  fromSizeValue: string
  toSizeId: number
  toSystemCode: string
  toSizeValue: string
  notes?: string
}

export interface ProductVariantDto {
  id: number
  productId: number
  productName: string
  articleNumber: string
  brandName?: string
  sizeSystemId: number
  sizeSystemCode: string
  sizeId?: number
  sizeValue: string
  color: string
  sku: string
  barcode?: string
  sellingPrice: number
  mrp: number
  status: string
  createdAt: string
  updatedAt: string
}

export interface CreateVariantRequest {
  sizeSystemId: number
  sizeId?: number
  sizeValue: string
  color: string
  sku: string
  barcode?: string
  sellingPrice: number
  mrp: number
  status?: string
}

export interface UpdateVariantRequest {
  sizeSystemId?: number
  sizeId?: number
  sizeValue?: string
  color?: string
  sku?: string
  barcode?: string
  sellingPrice?: number
  mrp?: number
  status?: string
}

export interface ProductDto {
  id: number
  name: string
  articleNumber: string
  brandId: number
  brandName?: string
  categoryId: number
  categoryName?: string
  subcategoryId?: number
  subcategoryName?: string
  description?: string
  gender: string
  images?: string
  status: string
  variantCount: number
  variants?: ProductVariantDto[]
  createdAt: string
  updatedAt: string
}

export interface CreateProductRequest {
  name: string
  articleNumber: string
  brandId: number
  categoryId: number
  subcategoryId?: number
  description?: string
  gender: string
  images?: string
  status?: string
}

export interface UpdateProductRequest {
  name?: string
  articleNumber?: string
  brandId?: number
  categoryId?: number
  subcategoryId?: number
  description?: string
  gender?: string
  images?: string
  status?: string
}

export interface ProductFilterCriteria {
  keyword?: string
  brandId?: number
  categoryId?: number
  gender?: string
  status?: string
  minPrice?: number
  maxPrice?: number
}

