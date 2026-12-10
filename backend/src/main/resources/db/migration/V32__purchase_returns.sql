-- =============================================================================
-- Flyway V32: Purchase Returns to Suppliers
-- =============================================================================

ALTER TABLE supplier_ledger_entries
    DROP CONSTRAINT IF EXISTS chk_sup_ledger_entry_type;

ALTER TABLE supplier_ledger_entries
    ADD CONSTRAINT chk_sup_ledger_entry_type
        CHECK (entry_type IN ('GRN_BILL', 'PAYMENT', 'PURCHASE_RETURN'));

CREATE TABLE IF NOT EXISTS purchase_returns (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    return_number VARCHAR(80) NOT NULL,
    supplier_id BIGINT NOT NULL REFERENCES suppliers(id) ON DELETE RESTRICT,
    grn_id BIGINT REFERENCES goods_receipt_notes(id) ON DELETE SET NULL,
    location_id BIGINT NOT NULL REFERENCES locations(id),
    return_date DATE NOT NULL DEFAULT CURRENT_DATE,
    total_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    reason VARCHAR(255) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_purchase_return_number UNIQUE (tenant_id, return_number)
);

CREATE INDEX IF NOT EXISTS idx_purchase_returns_tenant_loc ON purchase_returns(tenant_id, location_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_purchase_returns_supplier ON purchase_returns(tenant_id, supplier_id);

CREATE TABLE IF NOT EXISTS purchase_return_items (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    purchase_return_id BIGINT NOT NULL REFERENCES purchase_returns(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES product_variants(id),
    return_qty INTEGER NOT NULL,
    unit_cost NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    line_total NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    CONSTRAINT chk_purchase_return_qty CHECK (return_qty > 0)
);

CREATE INDEX IF NOT EXISTS idx_purchase_return_items_ret ON purchase_return_items(purchase_return_id);
