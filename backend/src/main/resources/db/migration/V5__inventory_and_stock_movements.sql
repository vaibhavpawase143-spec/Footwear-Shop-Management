-- ====================================================================
-- Phase 5: Size-wise Inventory, Stock Movements & Stock Adjustments Schema
-- Enforcing tenant isolation, variant references, non-negative quantities,
-- and comprehensive audit movement tracking.
-- ====================================================================

-- 1. Inventory Balance Table (Tenant-scoped per variant)
CREATE TABLE IF NOT EXISTS inventory (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    quantity INT NOT NULL DEFAULT 0,
    low_stock_threshold INT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_inventory_tenant_variant UNIQUE (tenant_id, variant_id),
    CONSTRAINT chk_inventory_quantity_nonnegative CHECK (quantity >= 0)
);

CREATE INDEX IF NOT EXISTS idx_inventory_tenant_id ON inventory(tenant_id);
CREATE INDEX IF NOT EXISTS idx_inventory_variant_id ON inventory(variant_id);
CREATE INDEX IF NOT EXISTS idx_inventory_quantity ON inventory(tenant_id, quantity);

-- 2. Stock Movements Audit Ledger
CREATE TABLE IF NOT EXISTS stock_movements (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    movement_type VARCHAR(50) NOT NULL,
    quantity INT NOT NULL,
    balance_before INT NOT NULL,
    balance_after INT NOT NULL,
    reason VARCHAR(255) NOT NULL,
    reference_number VARCHAR(100),
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_stock_movements_tenant_variant ON stock_movements(tenant_id, variant_id);
CREATE INDEX IF NOT EXISTS idx_stock_movements_type ON stock_movements(tenant_id, movement_type);
CREATE INDEX IF NOT EXISTS idx_stock_movements_created_at ON stock_movements(tenant_id, created_at);

-- 3. Stock Adjustments Table
CREATE TABLE IF NOT EXISTS stock_adjustments (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    adjustment_number VARCHAR(100) NOT NULL,
    adjustment_type VARCHAR(50) NOT NULL,
    reason VARCHAR(255) NOT NULL,
    notes TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_stock_adjustments_tenant_number UNIQUE (tenant_id, adjustment_number)
);

CREATE INDEX IF NOT EXISTS idx_stock_adjustments_tenant ON stock_adjustments(tenant_id);
CREATE INDEX IF NOT EXISTS idx_stock_adjustments_status ON stock_adjustments(tenant_id, status);

-- 4. Stock Adjustment Items Table
CREATE TABLE IF NOT EXISTS stock_adjustment_items (
    id BIGSERIAL PRIMARY KEY,
    adjustment_id BIGINT NOT NULL REFERENCES stock_adjustments(id) ON DELETE CASCADE,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    system_quantity INT NOT NULL,
    physical_quantity INT NOT NULL,
    difference_quantity INT NOT NULL,
    notes VARCHAR(255),
    CONSTRAINT uk_stock_adjustment_items_unique UNIQUE (adjustment_id, variant_id)
);

CREATE INDEX IF NOT EXISTS idx_stock_adjustment_items_adj ON stock_adjustment_items(adjustment_id);
CREATE INDEX IF NOT EXISTS idx_stock_adjustment_items_variant ON stock_adjustment_items(variant_id);

