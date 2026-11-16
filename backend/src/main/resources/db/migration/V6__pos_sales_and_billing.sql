-- ====================================================================
-- Phase 6: Point of Sale (POS), Billing, Sales & Digital Receipts Schema
-- Enforcing tenant isolation, salesperson tracking, immutable item snapshots,
-- sale number uniqueness, and strict Cash/UPI payment records.
-- ====================================================================

-- 1. Tenant Sale Sequence Table
CREATE TABLE IF NOT EXISTS sale_sequences (
    tenant_id VARCHAR(64) PRIMARY KEY REFERENCES tenants(id) ON DELETE CASCADE,
    last_number BIGINT NOT NULL DEFAULT 0,
    prefix VARCHAR(20) NOT NULL DEFAULT 'INV'
);

-- 2. Sales / Invoices Table (Tenant-scoped)
CREATE TABLE IF NOT EXISTS sales (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    sale_number VARCHAR(100) NOT NULL,
    idempotency_key VARCHAR(100),
    salesperson_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    salesperson_name VARCHAR(100) NOT NULL,
    customer_name VARCHAR(100),
    customer_phone VARCHAR(50),
    subtotal NUMERIC(12,2) NOT NULL,
    tax_rate NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    discount_percentage NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    grand_total NUMERIC(12,2) NOT NULL,
    payment_status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sales_tenant_number UNIQUE (tenant_id, sale_number),
    CONSTRAINT uk_sales_tenant_idempotency UNIQUE (tenant_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_sales_tenant ON sales(tenant_id);
CREATE INDEX IF NOT EXISTS idx_sales_number ON sales(tenant_id, sale_number);
CREATE INDEX IF NOT EXISTS idx_sales_created_at ON sales(tenant_id, created_at);
CREATE INDEX IF NOT EXISTS idx_sales_salesperson ON sales(tenant_id, salesperson_id);
CREATE INDEX IF NOT EXISTS idx_sales_customer_phone ON sales(tenant_id, customer_phone);

-- 3. Sale Items Table (Immutable snapshot of footwear products, sizes, prices)
CREATE TABLE IF NOT EXISTS sale_items (
    id BIGSERIAL PRIMARY KEY,
    sale_id BIGINT NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES product_variants(id) ON DELETE RESTRICT,
    product_name VARCHAR(200) NOT NULL,
    article_number VARCHAR(100) NOT NULL,
    brand_name VARCHAR(100),
    size_system VARCHAR(20) NOT NULL,
    size_value VARCHAR(20) NOT NULL,
    color VARCHAR(50) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    barcode VARCHAR(100),
    unit_price NUMERIC(12,2) NOT NULL,
    mrp NUMERIC(12,2) NOT NULL,
    quantity INT NOT NULL,
    discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    item_total NUMERIC(12,2) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_sale_items_sale_id ON sale_items(sale_id);
CREATE INDEX IF NOT EXISTS idx_sale_items_tenant ON sale_items(tenant_id);
CREATE INDEX IF NOT EXISTS idx_sale_items_variant ON sale_items(variant_id);

-- 4. Sale Payments Table (Cash & UPI Only)
CREATE TABLE IF NOT EXISTS sale_payments (
    id BIGSERIAL PRIMARY KEY,
    sale_id BIGINT NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    payment_method VARCHAR(30) NOT NULL,
    amount NUMERIC(12,2) NOT NULL,
    upi_reference VARCHAR(100),
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_payment_method_supported CHECK (payment_method IN ('CASH', 'UPI'))
);

CREATE INDEX IF NOT EXISTS idx_sale_payments_sale_id ON sale_payments(sale_id);
CREATE INDEX IF NOT EXISTS idx_sale_payments_tenant ON sale_payments(tenant_id);
CREATE INDEX IF NOT EXISTS idx_sale_payments_method ON sale_payments(tenant_id, payment_method);
