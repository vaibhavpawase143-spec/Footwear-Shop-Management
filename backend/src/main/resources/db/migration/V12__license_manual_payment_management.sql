-- ============================================================================
-- V12: Manual UPI Payment Management for License System (Phase 10.3)
-- ============================================================================

-- 1. Create platform payment configuration table
CREATE TABLE IF NOT EXISTS platform_payment_configs (
    id BIGSERIAL PRIMARY KEY,
    upi_id VARCHAR(100) NOT NULL,
    account_holder_name VARCHAR(100) NOT NULL,
    bank_account_number VARCHAR(50),
    ifsc_code VARCHAR(20),
    bank_name VARCHAR(100),
    payment_instructions TEXT,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_platform_payment_configs_active ON platform_payment_configs(is_active);

-- 2. Seed default platform payment config (clean demo placeholders, no real accounts)
INSERT INTO platform_payment_configs (
    upi_id, 
    account_holder_name, 
    bank_account_number, 
    ifsc_code, 
    bank_name, 
    payment_instructions, 
    is_active
) VALUES (
    'platform@upi',
    'Footwear SaaS Platform',
    '98765432101234',
    'SBIN0001234',
    'State Bank of India',
    'Scan the QR code or transfer the exact annual plan amount via Google Pay, PhonePe, Paytm, or Bank Transfer. Enter the 12-digit UTR/transaction reference below with your payment date.',
    true
) ON CONFLICT DO NOTHING;

-- 3. Enhance license_payment_requests table
ALTER TABLE license_payment_requests
    ADD COLUMN IF NOT EXISTS payment_app VARCHAR(50) DEFAULT 'GOOGLE_PAY',
    ADD COLUMN IF NOT EXISTS payment_date DATE,
    ADD COLUMN IF NOT EXISTS screenshot_path VARCHAR(500),
    ADD COLUMN IF NOT EXISTS remarks VARCHAR(500);

-- Update existing rows if any
UPDATE license_payment_requests 
SET payment_date = CURRENT_DATE 
WHERE payment_date IS NULL;

-- Payment app constraint
ALTER TABLE license_payment_requests DROP CONSTRAINT IF EXISTS chk_license_payment_req_app;
ALTER TABLE license_payment_requests ADD CONSTRAINT chk_license_payment_req_app
    CHECK (payment_app IN ('GOOGLE_PAY', 'PHONEPE', 'PAYTM', 'BANK_TRANSFER', 'OTHER'));

-- Prevent duplicate transaction references for active/approved requests
CREATE UNIQUE INDEX IF NOT EXISTS uk_license_payment_req_active_tx_ref 
    ON license_payment_requests(transaction_reference) 
    WHERE payment_request_status IN ('PENDING', 'APPROVED');
