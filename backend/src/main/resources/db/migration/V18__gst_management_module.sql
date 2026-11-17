-- ====================================================================
-- Phase 18: Complete GST Management Module Schema
-- Supporting Regular, Composition & Unregistered Registration Types,
-- Category & Product HSN/Rate Overrides, Inclusive/Exclusive Calculations,
-- FY-based Gapless Invoicing, Credit/Debit Notes, Purchase GST & ITC,
-- OCR Staging, GST Reports (GSTR-1, GSTR-3B, GSTR-2B), and Audit Logs.
-- ====================================================================

-- 1. Shop GST Settings (Tenant-scoped 1:1)
CREATE TABLE IF NOT EXISTS shop_gst_settings (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL UNIQUE REFERENCES tenants(id) ON DELETE CASCADE,
    registration_type VARCHAR(30) NOT NULL DEFAULT 'UNREGISTERED', -- REGULAR, COMPOSITION, UNREGISTERED
    gstin VARCHAR(15),
    legal_business_name VARCHAR(200),
    trade_name VARCHAR(200),
    state_code VARCHAR(2) NOT NULL DEFAULT '27', -- 2-digit Indian State Code (e.g. 27 for Maharashtra)
    state_name VARCHAR(100) NOT NULL DEFAULT 'Maharashtra',
    tax_calculation_mode VARCHAR(20) NOT NULL DEFAULT 'INCLUSIVE', -- INCLUSIVE, EXCLUSIVE
    composition_tax_rate NUMERIC(5, 2) NOT NULL DEFAULT 1.00, -- e.g. 1% for traders
    effective_date DATE NOT NULL DEFAULT CURRENT_DATE,
    gst_certificate_url VARCHAR(500),
    is_gst_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    einvoice_applicable BOOLEAN NOT NULL DEFAULT FALSE, -- Documented limitation: no live IRN API
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_registration_type CHECK (registration_type IN ('REGULAR', 'COMPOSITION', 'UNREGISTERED')),
    CONSTRAINT chk_tax_mode CHECK (tax_calculation_mode IN ('INCLUSIVE', 'EXCLUSIVE'))
);

CREATE INDEX IF NOT EXISTS idx_shop_gst_settings_tenant ON shop_gst_settings(tenant_id);

-- 2. Shop GST Registration Transition History
CREATE TABLE IF NOT EXISTS shop_gst_history (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    old_registration_type VARCHAR(30),
    new_registration_type VARCHAR(30) NOT NULL,
    old_gstin VARCHAR(15),
    new_gstin VARCHAR(15),
    effective_date DATE NOT NULL,
    reason VARCHAR(255),
    changed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_shop_gst_history_tenant ON shop_gst_history(tenant_id);

-- 3. Configurable GST Rates (Platform defaults + Tenant custom rates)
CREATE TABLE IF NOT EXISTS gst_rates (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) REFERENCES tenants(id) ON DELETE CASCADE, -- NULL for platform defaults
    rate_code VARCHAR(30) NOT NULL, -- GST_0, GST_5, GST_12, GST_18, GST_28, GST_CUSTOM
    rate_percentage NUMERIC(5, 2) NOT NULL,
    cgst_rate NUMERIC(5, 2) NOT NULL,
    sgst_rate NUMERIC(5, 2) NOT NULL,
    igst_rate NUMERIC(5, 2) NOT NULL,
    description VARCHAR(200),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gst_rates_tenant ON gst_rates(tenant_id);

-- Seed platform default rates
INSERT INTO gst_rates (tenant_id, rate_code, rate_percentage, cgst_rate, sgst_rate, igst_rate, description, is_active)
SELECT NULL, 'GST_0', 0.00, 0.00, 0.00, 0.00, 'Nil / Exempt Rate (0%)', TRUE
WHERE NOT EXISTS (SELECT 1 FROM gst_rates WHERE tenant_id IS NULL AND rate_code = 'GST_0');

INSERT INTO gst_rates (tenant_id, rate_code, rate_percentage, cgst_rate, sgst_rate, igst_rate, description, is_active)
SELECT NULL, 'GST_5', 5.00, 2.50, 2.50, 5.00, 'Footwear <= Rs 1000 Standard GST (5%)', TRUE
WHERE NOT EXISTS (SELECT 1 FROM gst_rates WHERE tenant_id IS NULL AND rate_code = 'GST_5');

INSERT INTO gst_rates (tenant_id, rate_code, rate_percentage, cgst_rate, sgst_rate, igst_rate, description, is_active)
SELECT NULL, 'GST_12', 12.00, 6.00, 6.00, 12.00, 'Footwear Standard GST (12%)', TRUE
WHERE NOT EXISTS (SELECT 1 FROM gst_rates WHERE tenant_id IS NULL AND rate_code = 'GST_12');

INSERT INTO gst_rates (tenant_id, rate_code, rate_percentage, cgst_rate, sgst_rate, igst_rate, description, is_active)
SELECT NULL, 'GST_18', 18.00, 9.00, 9.00, 18.00, 'Footwear Premium / Accessories GST (18%)', TRUE
WHERE NOT EXISTS (SELECT 1 FROM gst_rates WHERE tenant_id IS NULL AND rate_code = 'GST_18');

INSERT INTO gst_rates (tenant_id, rate_code, rate_percentage, cgst_rate, sgst_rate, igst_rate, description, is_active)
SELECT NULL, 'GST_28', 28.00, 14.00, 14.00, 28.00, 'Luxury / Specialized Footwear GST (28%)', TRUE
WHERE NOT EXISTS (SELECT 1 FROM gst_rates WHERE tenant_id IS NULL AND rate_code = 'GST_28');

-- 4. Category-Wise GST Defaults (HSN & Rate)
CREATE TABLE IF NOT EXISTS gst_category_settings (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    category_id BIGINT NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    hsn_code VARCHAR(20) NOT NULL DEFAULT '6403', -- Footwear standard chapter 64
    gst_rate NUMERIC(5, 2) NOT NULL DEFAULT 12.00,
    description VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_gst_category_tenant UNIQUE (tenant_id, category_id)
);

CREATE INDEX IF NOT EXISTS idx_gst_cat_tenant ON gst_category_settings(tenant_id);

-- 5. Product-Wise GST Overrides (HSN, Rate & Tax Calculation Mode)
CREATE TABLE IF NOT EXISTS gst_product_settings (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    hsn_code_override VARCHAR(20),
    gst_rate_override NUMERIC(5, 2),
    tax_mode_override VARCHAR(20) DEFAULT 'INHERIT_SHOP', -- INHERIT_SHOP, INCLUSIVE, EXCLUSIVE
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_gst_product_tenant UNIQUE (tenant_id, product_id)
);

CREATE INDEX IF NOT EXISTS idx_gst_prod_tenant ON gst_product_settings(tenant_id);

-- 6. Rate & HSN Change Audit History
CREATE TABLE IF NOT EXISTS gst_rate_history (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    entity_type VARCHAR(30) NOT NULL, -- CATEGORY, PRODUCT, SHOP_SETTING
    entity_id BIGINT,
    old_hsn_code VARCHAR(20),
    new_hsn_code VARCHAR(20),
    old_rate NUMERIC(5, 2),
    new_rate NUMERIC(5, 2),
    changed_by VARCHAR(100) NOT NULL,
    effective_from TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gst_rate_history_tenant ON gst_rate_history(tenant_id);

-- 7. GST Invoice Sequences (Financial Year based gapless numbering)
CREATE TABLE IF NOT EXISTS gst_invoice_sequences (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    invoice_type VARCHAR(30) NOT NULL, -- TAX_INVOICE, BILL_OF_SUPPLY, NON_GST_INVOICE
    financial_year VARCHAR(20) NOT NULL, -- e.g. 2026-27
    last_number BIGINT NOT NULL DEFAULT 0,
    prefix VARCHAR(20) NOT NULL, -- e.g. TAX, BOS, NGI
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_gst_inv_seq_tenant_type_fy UNIQUE (tenant_id, invoice_type, financial_year)
);

CREATE INDEX IF NOT EXISTS idx_gst_inv_seq_tenant ON gst_invoice_sequences(tenant_id);

-- 8. GST Invoices (Snapshot linked to Sales)
CREATE TABLE IF NOT EXISTS gst_invoices (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    sale_id BIGINT REFERENCES sales(id) ON DELETE RESTRICT,
    invoice_number VARCHAR(100) NOT NULL,
    invoice_type VARCHAR(30) NOT NULL, -- TAX_INVOICE, BILL_OF_SUPPLY, NON_GST_INVOICE
    financial_year VARCHAR(20) NOT NULL,
    seller_gstin VARCHAR(15),
    seller_legal_name VARCHAR(200),
    seller_state_code VARCHAR(2) NOT NULL DEFAULT '27',
    seller_state_name VARCHAR(100) NOT NULL DEFAULT 'Maharashtra',
    buyer_name VARCHAR(100),
    buyer_phone VARCHAR(50),
    buyer_gstin VARCHAR(15), -- Null for B2C, 15 chars for B2B
    place_of_supply_state_code VARCHAR(2) NOT NULL DEFAULT '27',
    place_of_supply_state_name VARCHAR(100) NOT NULL DEFAULT 'Maharashtra',
    supply_type VARCHAR(20) NOT NULL DEFAULT 'INTRA_STATE', -- INTRA_STATE (CGST+SGST), INTER_STATE (IGST)
    tax_calculation_mode VARCHAR(20) NOT NULL DEFAULT 'INCLUSIVE',
    total_taxable_value NUMERIC(12, 2) NOT NULL,
    total_cgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_sgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_igst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_tax_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    round_off_amount NUMERIC(6, 2) NOT NULL DEFAULT 0.00,
    grand_total NUMERIC(12, 2) NOT NULL,
    verification_qr_data TEXT,
    upi_payment_qr_data TEXT,
    is_cancelled BOOLEAN NOT NULL DEFAULT FALSE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    cancellation_reason VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_gst_invoices_tenant_number UNIQUE (tenant_id, invoice_number),
    CONSTRAINT chk_gst_inv_type CHECK (invoice_type IN ('TAX_INVOICE', 'BILL_OF_SUPPLY', 'NON_GST_INVOICE')),
    CONSTRAINT chk_gst_supply_type CHECK (supply_type IN ('INTRA_STATE', 'INTER_STATE'))
);

CREATE INDEX IF NOT EXISTS idx_gst_invoices_tenant ON gst_invoices(tenant_id);
CREATE INDEX IF NOT EXISTS idx_gst_invoices_sale_id ON gst_invoices(sale_id);
CREATE INDEX IF NOT EXISTS idx_gst_invoices_created_at ON gst_invoices(tenant_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_gst_invoices_pos ON gst_invoices(tenant_id, place_of_supply_state_code);
CREATE INDEX IF NOT EXISTS idx_gst_invoices_fy ON gst_invoices(tenant_id, financial_year);

-- 9. GST Invoice Items (Line-by-line HSN, taxable value, and tax components)
CREATE TABLE IF NOT EXISTS gst_invoice_items (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    gst_invoice_id BIGINT NOT NULL REFERENCES gst_invoices(id) ON DELETE CASCADE,
    sale_item_id BIGINT REFERENCES sale_items(id) ON DELETE RESTRICT,
    hsn_code VARCHAR(20) NOT NULL DEFAULT '6403',
    product_name VARCHAR(200) NOT NULL,
    article_number VARCHAR(100) NOT NULL,
    size_value VARCHAR(20),
    color VARCHAR(50),
    uqc VARCHAR(10) NOT NULL DEFAULT 'PRS', -- UQC code: PRS for Pairs
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(12, 2) NOT NULL,
    mrp NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    taxable_value NUMERIC(12, 2) NOT NULL,
    gst_rate NUMERIC(5, 2) NOT NULL,
    cgst_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    cgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    sgst_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    sgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    igst_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    igst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    item_total NUMERIC(12, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gst_inv_items_invoice ON gst_invoice_items(gst_invoice_id);
CREATE INDEX IF NOT EXISTS idx_gst_inv_items_tenant ON gst_invoice_items(tenant_id);
CREATE INDEX IF NOT EXISTS idx_gst_inv_items_hsn ON gst_invoice_items(tenant_id, hsn_code);

-- 10. Credit / Debit Note Sequences
CREATE TABLE IF NOT EXISTS gst_credit_debit_note_sequences (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    note_type VARCHAR(20) NOT NULL, -- CREDIT_NOTE, DEBIT_NOTE
    financial_year VARCHAR(20) NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    prefix VARCHAR(20) NOT NULL, -- CN, DN
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_gst_cdn_seq_tenant_type_fy UNIQUE (tenant_id, note_type, financial_year)
);

CREATE INDEX IF NOT EXISTS idx_gst_cdn_seq_tenant ON gst_credit_debit_note_sequences(tenant_id);

-- 11. GST Credit and Debit Notes (Linked to Original Invoice / Returns)
CREATE TABLE IF NOT EXISTS gst_credit_debit_notes (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    note_number VARCHAR(100) NOT NULL,
    note_type VARCHAR(20) NOT NULL, -- CREDIT_NOTE, DEBIT_NOTE
    financial_year VARCHAR(20) NOT NULL,
    original_gst_invoice_id BIGINT NOT NULL REFERENCES gst_invoices(id) ON DELETE RESTRICT,
    original_invoice_number VARCHAR(100) NOT NULL,
    original_invoice_date TIMESTAMP WITH TIME ZONE NOT NULL,
    return_id BIGINT REFERENCES returns(id) ON DELETE SET NULL,
    reason VARCHAR(100) NOT NULL, -- SALES_RETURN, POST_SALE_DISCOUNT, DEFICIENCY_IN_SERVICE, CORRECTION_IN_INVOICE, OTHER
    buyer_name VARCHAR(100),
    buyer_gstin VARCHAR(15),
    place_of_supply_state_code VARCHAR(2) NOT NULL DEFAULT '27',
    supply_type VARCHAR(20) NOT NULL DEFAULT 'INTRA_STATE',
    total_taxable_value NUMERIC(12, 2) NOT NULL,
    cgst_adjustment NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    sgst_adjustment NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    igst_adjustment NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_adjustment_amount NUMERIC(12, 2) NOT NULL,
    notes TEXT,
    issued_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_gst_cdn_tenant_number UNIQUE (tenant_id, note_number),
    CONSTRAINT chk_gst_note_type CHECK (note_type IN ('CREDIT_NOTE', 'DEBIT_NOTE'))
);

CREATE INDEX IF NOT EXISTS idx_gst_cdn_tenant ON gst_credit_debit_notes(tenant_id);
CREATE INDEX IF NOT EXISTS idx_gst_cdn_orig_inv ON gst_credit_debit_notes(original_gst_invoice_id);
CREATE INDEX IF NOT EXISTS idx_gst_cdn_created_at ON gst_credit_debit_notes(tenant_id, created_at DESC);

-- 12. GST Credit / Debit Note Items
CREATE TABLE IF NOT EXISTS gst_credit_debit_note_items (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    note_id BIGINT NOT NULL REFERENCES gst_credit_debit_notes(id) ON DELETE CASCADE,
    hsn_code VARCHAR(20) NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 1,
    taxable_value NUMERIC(12, 2) NOT NULL,
    gst_rate NUMERIC(5, 2) NOT NULL,
    cgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    sgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    igst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_item_adjustment NUMERIC(12, 2) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_gst_cdn_items_note ON gst_credit_debit_note_items(note_id);

-- 13. Purchase GST and ITC Tracking Master Table
CREATE TABLE IF NOT EXISTS purchase_gst_entries (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    purchase_number VARCHAR(100) NOT NULL,
    supplier_name VARCHAR(200) NOT NULL,
    supplier_gstin VARCHAR(15) NOT NULL,
    supplier_state_code VARCHAR(2) NOT NULL DEFAULT '27',
    supplier_invoice_number VARCHAR(100) NOT NULL,
    supplier_invoice_date DATE NOT NULL,
    place_of_supply_state_code VARCHAR(2) NOT NULL DEFAULT '27',
    supply_type VARCHAR(20) NOT NULL DEFAULT 'INTRA_STATE',
    total_taxable_value NUMERIC(12, 2) NOT NULL,
    total_cgst NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_sgst NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_igst NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_invoice_amount NUMERIC(12, 2) NOT NULL,
    itc_eligibility VARCHAR(50) NOT NULL DEFAULT 'ELIGIBLE', -- ELIGIBLE, INELIGIBLE_COMPOSITION_UNREGISTERED, BLOCKED_SEC_17_5
    eligible_cgst NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    eligible_sgst NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    eligible_igst NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    uploaded_invoice_document_url VARCHAR(500),
    ocr_extracted_json TEXT,
    is_verified_by_owner BOOLEAN NOT NULL DEFAULT FALSE,
    verified_by VARCHAR(100),
    verified_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED', -- DRAFT_OCR, CONFIRMED, REJECTED, CANCELLED
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_purchase_gst_tenant_number UNIQUE (tenant_id, purchase_number),
    CONSTRAINT chk_itc_eligibility CHECK (itc_eligibility IN ('ELIGIBLE', 'INELIGIBLE_COMPOSITION_UNREGISTERED', 'BLOCKED_SEC_17_5'))
);

CREATE INDEX IF NOT EXISTS idx_purchase_gst_tenant ON purchase_gst_entries(tenant_id);
CREATE INDEX IF NOT EXISTS idx_purchase_gst_supplier_gstin ON purchase_gst_entries(tenant_id, supplier_gstin);
CREATE INDEX IF NOT EXISTS idx_purchase_gst_inv_date ON purchase_gst_entries(tenant_id, supplier_invoice_date);

-- 14. Purchase GST Item Breakdown
CREATE TABLE IF NOT EXISTS purchase_gst_items (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    purchase_entry_id BIGINT NOT NULL REFERENCES purchase_gst_entries(id) ON DELETE CASCADE,
    hsn_code VARCHAR(20) NOT NULL DEFAULT '6403',
    item_description VARCHAR(200) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 1,
    taxable_value NUMERIC(12, 2) NOT NULL,
    gst_rate NUMERIC(5, 2) NOT NULL,
    cgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    sgst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    igst_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_item_amount NUMERIC(12, 2) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_purchase_gst_items_entry ON purchase_gst_items(purchase_entry_id);

-- 15. Staff GST Permissions
CREATE TABLE IF NOT EXISTS staff_gst_permissions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    can_create_invoices BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_purchases BOOLEAN NOT NULL DEFAULT FALSE,
    can_view_reports BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_staff_gst_perm_tenant_user UNIQUE (tenant_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_staff_gst_perm_tenant ON staff_gst_permissions(tenant_id);

-- 16. GST Audit Logs (Immutable audit trail for all GST financial transactions)
CREATE TABLE IF NOT EXISTS gst_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL, -- GST_SETTINGS_UPDATE, RATE_CHANGE, INVOICE_GENERATED, INVOICE_CANCELLED, CREDIT_NOTE_ISSUED, PURCHASE_CONFIRMED, RETURN_EXPORTED
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100),
    details_json TEXT,
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gst_audit_tenant ON gst_audit_logs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_gst_audit_action ON gst_audit_logs(tenant_id, action_type);
CREATE INDEX IF NOT EXISTS idx_gst_audit_created ON gst_audit_logs(tenant_id, created_at DESC);
