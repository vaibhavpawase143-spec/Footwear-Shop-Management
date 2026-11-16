-- ====================================================================
-- Phase 8: Returns & Exchange Management Schema
-- Immutable transaction records for returns and shoe size exchanges,
-- condition assessment (resalable vs damaged/defective), stock adjustments,
-- refund / additional payment recording, and sequence generation.
-- ====================================================================

-- 1. Return Sequences Table (Tenant-scoped gapless return numbers)
CREATE TABLE IF NOT EXISTS return_sequences (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    last_number BIGINT NOT NULL DEFAULT 0,
    prefix VARCHAR(20) NOT NULL DEFAULT 'RET',
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_return_sequences_tenant UNIQUE (tenant_id)
);

-- 2. Returns and Exchanges Master Table
CREATE TABLE IF NOT EXISTS returns (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    return_number VARCHAR(100) NOT NULL,
    return_type VARCHAR(30) NOT NULL,
    sale_id BIGINT NOT NULL REFERENCES sales(id) ON DELETE RESTRICT,
    original_sale_number VARCHAR(100) NOT NULL,
    processed_by_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    processed_by_name VARCHAR(100) NOT NULL,
    customer_name VARCHAR(100),
    customer_phone VARCHAR(50),
    total_return_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    replacement_total_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    net_refund_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    additional_payment_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    refund_payment_method VARCHAR(30),
    refund_payment_reference VARCHAR(100),
    additional_payment_method VARCHAR(30),
    additional_payment_reference VARCHAR(100),
    reason VARCHAR(255) NOT NULL,
    notes TEXT,
    idempotency_key VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_return_type CHECK (return_type IN ('RETURN', 'EXCHANGE')),
    CONSTRAINT chk_refund_method CHECK (refund_payment_method IS NULL OR refund_payment_method IN ('CASH', 'UPI', 'NONE')),
    CONSTRAINT chk_additional_payment_method CHECK (additional_payment_method IS NULL OR additional_payment_method IN ('CASH', 'UPI', 'NONE')),
    CONSTRAINT uk_returns_tenant_number UNIQUE (tenant_id, return_number),
    CONSTRAINT uk_returns_tenant_idempotency UNIQUE (tenant_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_returns_tenant ON returns(tenant_id);
CREATE INDEX IF NOT EXISTS idx_returns_sale_id ON returns(sale_id);
CREATE INDEX IF NOT EXISTS idx_returns_type ON returns(tenant_id, return_type);
CREATE INDEX IF NOT EXISTS idx_returns_created_at ON returns(tenant_id, created_at DESC);

-- 3. Return Items Table (Items handed back by customer)
CREATE TABLE IF NOT EXISTS return_items (
    id BIGSERIAL PRIMARY KEY,
    return_id BIGINT NOT NULL REFERENCES returns(id) ON DELETE CASCADE,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    sale_item_id BIGINT NOT NULL REFERENCES sale_items(id) ON DELETE RESTRICT,
    returned_variant_id BIGINT NOT NULL REFERENCES product_variants(id) ON DELETE RESTRICT,
    product_name VARCHAR(200) NOT NULL,
    article_number VARCHAR(100) NOT NULL,
    brand_name VARCHAR(100),
    size_system VARCHAR(20) NOT NULL,
    size_value VARCHAR(20) NOT NULL,
    color VARCHAR(50) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(12, 2) NOT NULL,
    total_refund_amount NUMERIC(12, 2) NOT NULL,
    item_condition VARCHAR(30) NOT NULL,
    restocked BOOLEAN NOT NULL DEFAULT FALSE,
    condition_notes VARCHAR(255),
    CONSTRAINT chk_item_condition CHECK (item_condition IN ('RESALABLE', 'DAMAGED', 'DEFECTIVE'))
);

CREATE INDEX IF NOT EXISTS idx_return_items_return ON return_items(return_id);
CREATE INDEX IF NOT EXISTS idx_return_items_sale_item ON return_items(sale_item_id);
CREATE INDEX IF NOT EXISTS idx_return_items_tenant ON return_items(tenant_id);

-- 4. Exchange Items Table (New replacement footwear items handed to customer)
CREATE TABLE IF NOT EXISTS exchange_items (
    id BIGSERIAL PRIMARY KEY,
    return_id BIGINT NOT NULL REFERENCES returns(id) ON DELETE CASCADE,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    replacement_variant_id BIGINT NOT NULL REFERENCES product_variants(id) ON DELETE RESTRICT,
    product_name VARCHAR(200) NOT NULL,
    article_number VARCHAR(100) NOT NULL,
    brand_name VARCHAR(100),
    size_system VARCHAR(20) NOT NULL,
    size_value VARCHAR(20) NOT NULL,
    color VARCHAR(50) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(12, 2) NOT NULL,
    total_price NUMERIC(12, 2) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_exchange_items_return ON exchange_items(return_id);
CREATE INDEX IF NOT EXISTS idx_exchange_items_tenant ON exchange_items(tenant_id);

