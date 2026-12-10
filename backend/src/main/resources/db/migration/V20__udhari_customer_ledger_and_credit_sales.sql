-- ====================================================================
-- Phase 20: Udhari, Customer Ledger, Credit Sales & Partial Payments
-- Complete Indian Retail Khata Book / Ledger System for Footwear Shops.
-- Enables credit sales, partial upfront payments, customer directory,
-- payment collection receipts, and outstanding balance tracking.
-- ====================================================================

-- 1. Customers Table (Per-tenant customer directory with credit tracking)
CREATE TABLE IF NOT EXISTS customers (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(50) NOT NULL,
    email VARCHAR(100),
    address TEXT,
    city VARCHAR(100),
    credit_limit NUMERIC(12, 2) DEFAULT 0.00,
    current_balance NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_customers_tenant_phone UNIQUE (tenant_id, phone)
);

CREATE INDEX IF NOT EXISTS idx_customers_tenant ON customers(tenant_id);
CREATE INDEX IF NOT EXISTS idx_customers_phone ON customers(tenant_id, phone);
CREATE INDEX IF NOT EXISTS idx_customers_balance ON customers(tenant_id, current_balance);

-- 2. Customer Ledger Entries Table (Immutable double-entry transaction trail)
CREATE TABLE IF NOT EXISTS customer_ledger_entries (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    customer_id BIGINT NOT NULL REFERENCES customers(id) ON DELETE RESTRICT,
    sale_id BIGINT REFERENCES sales(id) ON DELETE SET NULL,
    entry_type VARCHAR(20) NOT NULL, -- 'DEBIT' (Credit Sale / Amount Owed), 'CREDIT' (Payment Received)
    amount NUMERIC(12, 2) NOT NULL,
    balance_before NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    balance_after NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    payment_method VARCHAR(30), -- 'CASH', 'UPI', 'CREDIT_SALE'
    reference_number VARCHAR(100), -- Sale Invoice number or Receipt number
    notes TEXT,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ledger_entry_type CHECK (entry_type IN ('DEBIT', 'CREDIT'))
);

CREATE INDEX IF NOT EXISTS idx_cust_ledger_tenant ON customer_ledger_entries(tenant_id);
CREATE INDEX IF NOT EXISTS idx_cust_ledger_customer ON customer_ledger_entries(tenant_id, customer_id);
CREATE INDEX IF NOT EXISTS idx_cust_ledger_sale ON customer_ledger_entries(sale_id);
CREATE INDEX IF NOT EXISTS idx_cust_ledger_created ON customer_ledger_entries(tenant_id, created_at DESC);

-- 3. Customer Payment Receipts Table (For Udhari / Khata settlements)
CREATE TABLE IF NOT EXISTS customer_payments (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    receipt_number VARCHAR(100) NOT NULL,
    customer_id BIGINT NOT NULL REFERENCES customers(id) ON DELETE RESTRICT,
    amount NUMERIC(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL, -- 'CASH', 'UPI'
    transaction_reference VARCHAR(100), -- UPI Ref / UTR
    notes TEXT,
    received_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_customer_payments_receipt UNIQUE (tenant_id, receipt_number)
);

CREATE INDEX IF NOT EXISTS idx_cust_payments_tenant ON customer_payments(tenant_id);
CREATE INDEX IF NOT EXISTS idx_cust_payments_customer ON customer_payments(tenant_id, customer_id);
CREATE INDEX IF NOT EXISTS idx_cust_payments_created ON customer_payments(tenant_id, created_at DESC);

-- 4. Customer Payment Sequence Table (Gapless receipt numbering per tenant)
CREATE TABLE IF NOT EXISTS customer_payment_sequences (
    tenant_id VARCHAR(64) PRIMARY KEY REFERENCES tenants(id) ON DELETE CASCADE,
    last_number BIGINT NOT NULL DEFAULT 0,
    prefix VARCHAR(20) NOT NULL DEFAULT 'RCT'
);

-- 5. Extend sales table to support customer linkage and credit / partial amounts
ALTER TABLE sales ADD COLUMN IF NOT EXISTS customer_id BIGINT REFERENCES customers(id) ON DELETE SET NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS paid_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS due_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS due_date DATE;

-- Backfill existing sales paid_amount with grand_total and due_amount with 0.00
UPDATE sales SET paid_amount = grand_total WHERE paid_amount = 0.00 AND grand_total > 0;

CREATE INDEX IF NOT EXISTS idx_sales_customer ON sales(tenant_id, customer_id);
CREATE INDEX IF NOT EXISTS idx_sales_due_amount ON sales(tenant_id, due_amount);
CREATE INDEX IF NOT EXISTS idx_sales_payment_status ON sales(tenant_id, payment_status);

