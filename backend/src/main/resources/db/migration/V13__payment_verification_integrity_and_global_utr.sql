-- ============================================================================
-- V13: Payment Verification Integrity & Global UTR Uniqueness (Phase 10.3 Remediation)
-- ============================================================================

-- 1. Enhance license_payment_requests with verification snapshot fields
ALTER TABLE license_payment_requests
    ADD COLUMN IF NOT EXISTS verified_amount NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS verified_transaction_reference VARCHAR(100),
    ADD COLUMN IF NOT EXISTS verification_notes VARCHAR(500);

-- Strengthen case-insensitive, trimmed uniqueness on active/approved payment requests
DROP INDEX IF EXISTS uk_license_payment_req_active_tx_ref;
CREATE UNIQUE INDEX uk_license_payment_req_active_tx_ref 
    ON license_payment_requests (UPPER(TRIM(transaction_reference))) 
    WHERE payment_request_status IN ('PENDING', 'APPROVED');

-- 2. Enhance license_payment_transactions with actual payment date and notes
ALTER TABLE license_payment_transactions
    ADD COLUMN IF NOT EXISTS payment_date DATE,
    ADD COLUMN IF NOT EXISTS notes VARCHAR(500);

-- Backfill existing payment transactions with current date if null
UPDATE license_payment_transactions
SET payment_date = CURRENT_DATE
WHERE payment_date IS NULL;

-- Strengthen global uniqueness across all verified transactions (case-insensitive & trimmed)
CREATE UNIQUE INDEX IF NOT EXISTS uk_license_payment_tx_global_utr
    ON license_payment_transactions (UPPER(TRIM(transaction_reference)));

-- 3. Cross-Table Trigger: Prevent inserting or updating payment requests with already-verified transaction references
CREATE OR REPLACE FUNCTION check_license_payment_utr_uniqueness()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.payment_request_status IN ('PENDING', 'APPROVED') THEN
        IF EXISTS (
            SELECT 1 FROM license_payment_transactions 
            WHERE UPPER(TRIM(transaction_reference)) = UPPER(TRIM(NEW.transaction_reference))
              AND (license_payment_request_id IS NULL OR license_payment_request_id <> NEW.id)
        ) THEN
            RAISE EXCEPTION 'Transaction reference % has already been verified into a permanent ledger transaction for another request', NEW.transaction_reference
            USING ERRCODE = 'unique_violation';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_license_payment_req_utr_check ON license_payment_requests;
CREATE TRIGGER trg_license_payment_req_utr_check
    BEFORE INSERT OR UPDATE OF transaction_reference, payment_request_status
    ON license_payment_requests
    FOR EACH ROW
    EXECUTE FUNCTION check_license_payment_utr_uniqueness();
