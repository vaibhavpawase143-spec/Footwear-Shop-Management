-- ====================================================================
-- Phase 4: Footwear Catalog & Product Management Schema
-- Brands, Categories, Footwear Size Systems, Size Conversions,
-- Products/Articles, and Product Variants with Tenant Scoping
-- ====================================================================

-- 1. Brands Table (Tenant-scoped)
CREATE TABLE IF NOT EXISTS brands (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) NOT NULL,
    description VARCHAR(500),
    logo_url VARCHAR(500),
    website VARCHAR(255),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_brands_tenant_name UNIQUE (tenant_id, name),
    CONSTRAINT uk_brands_tenant_code UNIQUE (tenant_id, code)
);

CREATE INDEX IF NOT EXISTS idx_brands_tenant_id ON brands(tenant_id);
CREATE INDEX IF NOT EXISTS idx_brands_is_active ON brands(tenant_id, is_active);

-- 2. Categories & Subcategories Table (Hierarchical & Tenant-scoped)
CREATE TABLE IF NOT EXISTS categories (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) NOT NULL,
    description VARCHAR(500),
    parent_id BIGINT REFERENCES categories(id) ON DELETE RESTRICT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_categories_tenant_code UNIQUE (tenant_id, code)
);

CREATE INDEX IF NOT EXISTS idx_categories_tenant_id ON categories(tenant_id);
CREATE INDEX IF NOT EXISTS idx_categories_parent_id ON categories(parent_id);
CREATE INDEX IF NOT EXISTS idx_categories_is_active ON categories(tenant_id, is_active);

-- 3. Standard Footwear Size Systems (EU, UK, US_MENS, US_WOMENS, CM)
CREATE TABLE IF NOT EXISTS footwear_size_systems (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    region VARCHAR(50) NOT NULL,
    description VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4. Footwear Sizes per System
CREATE TABLE IF NOT EXISTS footwear_sizes (
    id BIGSERIAL PRIMARY KEY,
    system_id BIGINT NOT NULL REFERENCES footwear_size_systems(id) ON DELETE CASCADE,
    size_value VARCHAR(20) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    gender VARCHAR(20) NOT NULL DEFAULT 'UNISEX',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_footwear_sizes_system_value_gender UNIQUE (system_id, size_value, gender)
);

CREATE INDEX IF NOT EXISTS idx_footwear_sizes_system ON footwear_sizes(system_id);

-- 5. Size Conversion Matrix
CREATE TABLE IF NOT EXISTS size_conversions (
    id BIGSERIAL PRIMARY KEY,
    from_size_id BIGINT NOT NULL REFERENCES footwear_sizes(id) ON DELETE CASCADE,
    to_size_id BIGINT NOT NULL REFERENCES footwear_sizes(id) ON DELETE CASCADE,
    notes VARCHAR(100),
    CONSTRAINT uk_size_conversions_from_to UNIQUE (from_size_id, to_size_id)
);

CREATE INDEX IF NOT EXISTS idx_size_conversions_from ON size_conversions(from_size_id);
CREATE INDEX IF NOT EXISTS idx_size_conversions_to ON size_conversions(to_size_id);

-- 6. Products / Footwear Articles Table (Tenant-scoped)
CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    article_number VARCHAR(100) NOT NULL,
    brand_id BIGINT NOT NULL REFERENCES brands(id) ON DELETE RESTRICT,
    category_id BIGINT NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
    subcategory_id BIGINT REFERENCES categories(id) ON DELETE SET NULL,
    description TEXT,
    gender VARCHAR(20) NOT NULL DEFAULT 'UNISEX',
    images TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_products_tenant_article UNIQUE (tenant_id, article_number)
);

CREATE INDEX IF NOT EXISTS idx_products_tenant_id ON products(tenant_id);
CREATE INDEX IF NOT EXISTS idx_products_brand_id ON products(brand_id);
CREATE INDEX IF NOT EXISTS idx_products_category_id ON products(category_id);
CREATE INDEX IF NOT EXISTS idx_products_status ON products(tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_products_gender ON products(tenant_id, gender);

-- 7. Product Variants Table (Tenant-scoped: SKU, Barcode, Size, Color, Price)
CREATE TABLE IF NOT EXISTS product_variants (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    size_system_id BIGINT NOT NULL REFERENCES footwear_size_systems(id) ON DELETE RESTRICT,
    size_id BIGINT REFERENCES footwear_sizes(id) ON DELETE RESTRICT,
    size_value VARCHAR(20) NOT NULL,
    color VARCHAR(50) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    barcode VARCHAR(100),
    selling_price NUMERIC(12,2) NOT NULL,
    mrp NUMERIC(12,2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_product_variants_tenant_sku UNIQUE (tenant_id, sku),
    CONSTRAINT uk_product_variants_size_color UNIQUE (tenant_id, product_id, size_value, color),
    CONSTRAINT chk_product_variants_prices CHECK (selling_price >= 0 AND mrp >= selling_price)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_product_variants_tenant_barcode 
    ON product_variants(tenant_id, barcode) 
    WHERE barcode IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_product_variants_product ON product_variants(product_id);
CREATE INDEX IF NOT EXISTS idx_product_variants_tenant ON product_variants(tenant_id);
CREATE INDEX IF NOT EXISTS idx_product_variants_sku ON product_variants(tenant_id, sku);
CREATE INDEX IF NOT EXISTS idx_product_variants_barcode ON product_variants(tenant_id, barcode);

-- ====================================================================
-- Seed Standard Footwear Size Systems and Reference Conversion Matrix
-- ====================================================================
INSERT INTO footwear_size_systems (id, code, name, region, description) VALUES
(1, 'EU', 'European Footwear Sizing (Paris Points)', 'Europe', 'Standard continental European shoe sizing (e.g., 36-47)'),
(2, 'UK', 'United Kingdom Footwear Sizing', 'UK', 'Barleycorn based UK shoe sizing (e.g., 3-12)'),
(3, 'US_MENS', 'US Men Footwear Sizing', 'USA', 'American men shoe sizing scale'),
(4, 'US_WOMENS', 'US Women Footwear Sizing', 'USA', 'American women shoe sizing scale'),
(5, 'CM', 'Mondopoint / Centimeter Sizing', 'International', 'Direct foot length in centimeters')
ON CONFLICT (code) DO NOTHING;

-- Seed Standard Sizes for EU (36 - 46)
INSERT INTO footwear_sizes (system_id, size_value, sort_order, gender) VALUES
(1, '36', 360, 'UNISEX'),
(1, '37', 370, 'UNISEX'),
(1, '38', 380, 'UNISEX'),
(1, '39', 390, 'UNISEX'),
(1, '40', 400, 'UNISEX'),
(1, '41', 410, 'UNISEX'),
(1, '42', 420, 'UNISEX'),
(1, '43', 430, 'UNISEX'),
(1, '44', 440, 'UNISEX'),
(1, '45', 450, 'UNISEX'),
(1, '46', 460, 'UNISEX')
ON CONFLICT (system_id, size_value, gender) DO NOTHING;

-- Seed Standard Sizes for UK (3.5 - 11.5)
INSERT INTO footwear_sizes (system_id, size_value, sort_order, gender) VALUES
(2, '3.5', 35, 'UNISEX'),
(2, '4.5', 45, 'UNISEX'),
(2, '5.5', 55, 'UNISEX'),
(2, '6.5', 65, 'UNISEX'),
(2, '7.0', 70, 'UNISEX'),
(2, '7.5', 75, 'UNISEX'),
(2, '8.0', 80, 'UNISEX'),
(2, '8.5', 85, 'UNISEX'),
(2, '9.5', 95, 'UNISEX'),
(2, '10.5', 105, 'UNISEX'),
(2, '11.5', 115, 'UNISEX')
ON CONFLICT (system_id, size_value, gender) DO NOTHING;

-- Seed Standard Sizes for US_MENS (4.0 - 12.0)
INSERT INTO footwear_sizes (system_id, size_value, sort_order, gender) VALUES
(3, '4.0', 40, 'MEN'),
(3, '5.0', 50, 'MEN'),
(3, '6.0', 60, 'MEN'),
(3, '7.0', 70, 'MEN'),
(3, '7.5', 75, 'MEN'),
(3, '8.0', 80, 'MEN'),
(3, '8.5', 85, 'MEN'),
(3, '9.0', 90, 'MEN'),
(3, '10.0', 100, 'MEN'),
(3, '11.0', 110, 'MEN'),
(3, '12.0', 120, 'MEN')
ON CONFLICT (system_id, size_value, gender) DO NOTHING;

-- Seed Standard Sizes for US_WOMENS (5.5 - 13.5)
INSERT INTO footwear_sizes (system_id, size_value, sort_order, gender) VALUES
(4, '5.5', 55, 'WOMEN'),
(4, '6.5', 65, 'WOMEN'),
(4, '7.5', 75, 'WOMEN'),
(4, '8.5', 85, 'WOMEN'),
(4, '9.0', 90, 'WOMEN'),
(4, '9.5', 95, 'WOMEN'),
(4, '10.0', 100, 'WOMEN'),
(4, '10.5', 105, 'WOMEN'),
(4, '11.5', 115, 'WOMEN'),
(4, '12.5', 125, 'WOMEN'),
(4, '13.5', 135, 'WOMEN')
ON CONFLICT (system_id, size_value, gender) DO NOTHING;

-- Seed Standard Sizes for CM (22.5 - 29.5)
INSERT INTO footwear_sizes (system_id, size_value, sort_order, gender) VALUES
(5, '22.5', 225, 'UNISEX'),
(5, '23.5', 235, 'UNISEX'),
(5, '24.0', 240, 'UNISEX'),
(5, '24.5', 245, 'UNISEX'),
(5, '25.0', 250, 'UNISEX'),
(5, '25.5', 255, 'UNISEX'),
(5, '26.0', 260, 'UNISEX'),
(5, '26.5', 265, 'UNISEX'),
(5, '27.0', 270, 'UNISEX'),
(5, '28.0', 280, 'UNISEX'),
(5, '29.0', 290, 'UNISEX')
ON CONFLICT (system_id, size_value, gender) DO NOTHING;

-- Fix sequence counters for footwear_size_systems
SELECT setval('footwear_size_systems_id_seq', (SELECT MAX(id) FROM footwear_size_systems));

-- Seed Conversion Matrix for EU to UK, US_MENS, and CM
INSERT INTO size_conversions (from_size_id, to_size_id, notes)
SELECT s1.id, s2.id, 'Standard EU 42 to UK 7.5'
FROM footwear_sizes s1, footwear_sizes s2
WHERE s1.size_value = '42' AND s1.system_id = 1
  AND s2.size_value = '7.5' AND s2.system_id = 2
ON CONFLICT (from_size_id, to_size_id) DO NOTHING;

INSERT INTO size_conversions (from_size_id, to_size_id, notes)
SELECT s1.id, s2.id, 'Standard EU 42 to US Men 8.5'
FROM footwear_sizes s1, footwear_sizes s2
WHERE s1.size_value = '42' AND s1.system_id = 1
  AND s2.size_value = '8.5' AND s2.system_id = 3
ON CONFLICT (from_size_id, to_size_id) DO NOTHING;

INSERT INTO size_conversions (from_size_id, to_size_id, notes)
SELECT s1.id, s2.id, 'Standard EU 42 to CM 26.5'
FROM footwear_sizes s1, footwear_sizes s2
WHERE s1.size_value = '42' AND s1.system_id = 1
  AND s2.size_value = '26.5' AND s2.system_id = 5
ON CONFLICT (from_size_id, to_size_id) DO NOTHING;

INSERT INTO size_conversions (from_size_id, to_size_id, notes)
SELECT s1.id, s2.id, 'Standard EU 43 to UK 8.5'
FROM footwear_sizes s1, footwear_sizes s2
WHERE s1.size_value = '43' AND s1.system_id = 1
  AND s2.size_value = '8.5' AND s2.system_id = 2
ON CONFLICT (from_size_id, to_size_id) DO NOTHING;

INSERT INTO size_conversions (from_size_id, to_size_id, notes)
SELECT s1.id, s2.id, 'Standard EU 43 to US Men 9.0'
FROM footwear_sizes s1, footwear_sizes s2
WHERE s1.size_value = '43' AND s1.system_id = 1
  AND s2.size_value = '9.0' AND s2.system_id = 3
ON CONFLICT (from_size_id, to_size_id) DO NOTHING;

INSERT INTO size_conversions (from_size_id, to_size_id, notes)
SELECT s1.id, s2.id, 'Standard EU 43 to CM 27.0'
FROM footwear_sizes s1, footwear_sizes s2
WHERE s1.size_value = '43' AND s1.system_id = 1
  AND s2.size_value = '27.0' AND s2.system_id = 5
ON CONFLICT (from_size_id, to_size_id) DO NOTHING;
