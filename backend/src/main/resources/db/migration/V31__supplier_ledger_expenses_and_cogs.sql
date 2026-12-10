-- =============================================================================
-- Flyway V31: Supplier Ledger & Payments, Store Expenses & Weighted-Avg COGS
-- =============================================================================

-- 1. Supplier Payable Balance & Ledger
ALTER TABLE suppliers
    ADD COLUMN IF NOT EXISTS current_payable_balance NUMERIC(12, 2) NOT NULL DEFAULT 0.00;

CREATE TABLE IF NOT EXISTS supplier_ledger_entries (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    supplier_id BIGINT NOT NULL REFERENCES suppliers(id) ON DELETE RESTRICT,
    grn_id BIGINT REFERENCES goods_receipt_notes(id) ON DELETE SET NULL,
    entry_type VARCHAR(20) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    balance_before NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    balance_after NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    payment_method VARCHAR(30),
    reference_number VARCHAR(100),
    notes TEXT,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sup_ledger_entry_type CHECK (entry_type IN ('GRN_BILL', 'PAYMENT'))
);

CREATE INDEX IF NOT EXISTS idx_sup_ledger_tenant_supplier ON supplier_ledger_entries(tenant_id, supplier_id, created_at DESC);

CREATE TABLE IF NOT EXISTS supplier_payments (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    voucher_number VARCHAR(100) NOT NULL,
    supplier_id BIGINT NOT NULL REFERENCES suppliers(id) ON DELETE RESTRICT,
    grn_id BIGINT REFERENCES goods_receipt_notes(id) ON DELETE SET NULL,
    location_id BIGINT NOT NULL REFERENCES locations(id),
    amount NUMERIC(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    transaction_reference VARCHAR(100),
    notes TEXT,
    paid_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_supplier_payment_voucher UNIQUE (tenant_id, voucher_number),
    CONSTRAINT chk_supplier_payment_amount CHECK (amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_sup_payments_tenant_supplier ON supplier_payments(tenant_id, supplier_id, created_at DESC);

-- 2. Store Expenses
CREATE TABLE IF NOT EXISTS store_expenses (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    location_id BIGINT NOT NULL REFERENCES locations(id),
    expense_number VARCHAR(80) NOT NULL,
    category VARCHAR(40) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    expense_date DATE NOT NULL DEFAULT CURRENT_DATE,
    payment_method VARCHAR(30) NOT NULL DEFAULT 'CASH',
    description VARCHAR(255) NOT NULL,
    reference_number VARCHAR(100),
    recorded_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_store_expense_number UNIQUE (tenant_id, expense_number),
    CONSTRAINT chk_store_expense_amount CHECK (amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_store_expenses_tenant_date ON store_expenses(tenant_id, expense_date DESC);
CREATE INDEX IF NOT EXISTS idx_store_expenses_tenant_loc_date ON store_expenses(tenant_id, location_id, expense_date DESC);

-- 3. Weighted-Average COGS & Cost Valuation
ALTER TABLE product_variants
    ADD COLUMN IF NOT EXISTS avg_unit_cost NUMERIC(12, 2) NOT NULL DEFAULT 0.00;

ALTER TABLE sale_items
    ADD COLUMN IF NOT EXISTS unit_cost_snapshot NUMERIC(12, 2) NOT NULL DEFAULT 0.00;
