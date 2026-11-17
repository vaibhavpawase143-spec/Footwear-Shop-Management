-- ============================================================================
-- V14: Centralized Payment UTR Registry for Global Concurrency-Safe Uniqueness
-- ============================================================================

-- 1. Drop previous cross-table check trigger from V13
DROP TRIGGER IF EXISTS trg_license_payment_req_utr_check ON license_payment_requests;
DROP FUNCTION IF EXISTS check_license_payment_utr_uniqueness();

-- 2. Create centralized UTR registry table
CREATE TABLE IF NOT EXISTS payment_utr_registry (
    normalized_utr VARCHAR(100) PRIMARY KEY,
    original_utr VARCHAR(100) NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    payment_request_id BIGINT,
    payment_transaction_id BIGINT,
    utr_status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_utr_reg_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT,
    CONSTRAINT chk_utr_reg_status CHECK (utr_status IN ('SUBMITTED', 'VERIFIED'))
);

CREATE INDEX IF NOT EXISTS idx_payment_utr_reg_tenant ON payment_utr_registry(tenant_id);
CREATE INDEX IF NOT EXISTS idx_payment_utr_reg_req_id ON payment_utr_registry(payment_request_id);
CREATE INDEX IF NOT EXISTS idx_payment_utr_reg_tx_id ON payment_utr_registry(payment_transaction_id);

-- 3. Backfill existing verified transactions
INSERT INTO payment_utr_registry (normalized_utr, original_utr, tenant_id, payment_request_id, payment_transaction_id, utr_status)
SELECT 
    UPPER(TRIM(transaction_reference)),
    transaction_reference,
    tenant_id,
    license_payment_request_id,
    id,
    'VERIFIED'
FROM license_payment_transactions
ON CONFLICT (normalized_utr) DO NOTHING;

-- 4. Backfill existing pending and approved payment requests
INSERT INTO payment_utr_registry (normalized_utr, original_utr, tenant_id, payment_request_id, utr_status)
SELECT 
    UPPER(TRIM(COALESCE(verified_transaction_reference, transaction_reference))),
    COALESCE(verified_transaction_reference, transaction_reference),
    tenant_id,
    id,
    CASE WHEN payment_request_status = 'APPROVED' THEN 'VERIFIED' ELSE 'SUBMITTED' END
FROM license_payment_requests
WHERE payment_request_status IN ('PENDING', 'APPROVED')
ON CONFLICT (normalized_utr) DO NOTHING;

-- 5. Automated synchronization trigger for license_payment_requests
CREATE OR REPLACE FUNCTION sync_payment_utr_registry_from_request()
RETURNS TRIGGER AS $$
DECLARE
    v_submitted_norm VARCHAR(100);
    v_actual_norm VARCHAR(100);
BEGIN
    -- Handle INSERT
    IF TG_OP = 'INSERT' THEN
        IF NEW.payment_request_status IN ('PENDING', 'APPROVED') THEN
            v_submitted_norm := UPPER(TRIM(NEW.transaction_reference));
            INSERT INTO payment_utr_registry (
                normalized_utr, original_utr, tenant_id, payment_request_id, utr_status, created_at, updated_at
            ) VALUES (
                v_submitted_norm, NEW.transaction_reference, NEW.tenant_id, NEW.id,
                CASE WHEN NEW.payment_request_status = 'APPROVED' THEN 'VERIFIED' ELSE 'SUBMITTED' END,
                CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
            );
        END IF;
        RETURN NEW;
    END IF;

    -- Handle UPDATE
    IF TG_OP = 'UPDATE' THEN
        -- If transitioned to REJECTED or CANCELLED, release UTR immediately
        IF NEW.payment_request_status IN ('REJECTED', 'CANCELLED') THEN
            DELETE FROM payment_utr_registry WHERE payment_request_id = NEW.id;
            RETURN NEW;
        END IF;

        -- If transitioned to APPROVED
        IF NEW.payment_request_status = 'APPROVED' THEN
            v_submitted_norm := UPPER(TRIM(NEW.transaction_reference));
            v_actual_norm := UPPER(TRIM(COALESCE(NEW.verified_transaction_reference, NEW.transaction_reference)));

            IF v_submitted_norm = v_actual_norm THEN
                -- Same UTR: update status to VERIFIED in-place
                UPDATE payment_utr_registry
                SET utr_status = 'VERIFIED',
                    original_utr = COALESCE(NEW.verified_transaction_reference, NEW.transaction_reference),
                    updated_at = CURRENT_TIMESTAMP
                WHERE payment_request_id = NEW.id;

                IF NOT FOUND THEN
                    INSERT INTO payment_utr_registry (
                        normalized_utr, original_utr, tenant_id, payment_request_id, utr_status, created_at, updated_at
                    ) VALUES (
                        v_actual_norm, COALESCE(NEW.verified_transaction_reference, NEW.transaction_reference),
                        NEW.tenant_id, NEW.id, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                    );
                END IF;
            ELSE
                -- Admin verified a different UTR: remove submitted typo, register actual verified UTR
                DELETE FROM payment_utr_registry WHERE payment_request_id = NEW.id;
                INSERT INTO payment_utr_registry (
                    normalized_utr, original_utr, tenant_id, payment_request_id, utr_status, created_at, updated_at
                ) VALUES (
                    v_actual_norm, NEW.verified_transaction_reference,
                    NEW.tenant_id, NEW.id, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                );
            END IF;
            RETURN NEW;
        END IF;

        -- If reference was updated while still PENDING
        IF NEW.payment_request_status = 'PENDING' AND (OLD.transaction_reference IS DISTINCT FROM NEW.transaction_reference) THEN
            DELETE FROM payment_utr_registry WHERE payment_request_id = NEW.id;
            v_submitted_norm := UPPER(TRIM(NEW.transaction_reference));
            INSERT INTO payment_utr_registry (
                normalized_utr, original_utr, tenant_id, payment_request_id, utr_status, created_at, updated_at
            ) VALUES (
                v_submitted_norm, NEW.transaction_reference, NEW.tenant_id, NEW.id, 'SUBMITTED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
            );
            RETURN NEW;
        END IF;

        RETURN NEW;
    END IF;

    -- Handle DELETE
    IF TG_OP = 'DELETE' THEN
        DELETE FROM payment_utr_registry WHERE payment_request_id = OLD.id;
        RETURN OLD;
    END IF;

    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_payment_utr_reg_requests ON license_payment_requests;
CREATE TRIGGER trg_sync_payment_utr_reg_requests
    AFTER INSERT OR UPDATE OR DELETE ON license_payment_requests
    FOR EACH ROW
    EXECUTE FUNCTION sync_payment_utr_registry_from_request();

-- 6. Automated synchronization trigger for license_payment_transactions
CREATE OR REPLACE FUNCTION sync_payment_utr_registry_from_transaction()
RETURNS TRIGGER AS $$
DECLARE
    v_tx_norm VARCHAR(100);
BEGIN
    IF TG_OP = 'INSERT' THEN
        v_tx_norm := UPPER(TRIM(NEW.transaction_reference));
        UPDATE payment_utr_registry
        SET payment_transaction_id = NEW.id,
            utr_status = 'VERIFIED',
            updated_at = CURRENT_TIMESTAMP
        WHERE normalized_utr = v_tx_norm;

        IF NOT FOUND THEN
            INSERT INTO payment_utr_registry (
                normalized_utr, original_utr, tenant_id, payment_request_id, payment_transaction_id, utr_status, created_at, updated_at
            ) VALUES (
                v_tx_norm, NEW.transaction_reference, NEW.tenant_id, NEW.license_payment_request_id, NEW.id, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
            );
        END IF;
        RETURN NEW;
    END IF;

    IF TG_OP = 'DELETE' THEN
        DELETE FROM payment_utr_registry WHERE payment_transaction_id = OLD.id;
        RETURN OLD;
    END IF;

    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_sync_payment_utr_reg_transactions ON license_payment_transactions;
CREATE TRIGGER trg_sync_payment_utr_reg_transactions
    AFTER INSERT OR DELETE ON license_payment_transactions
    FOR EACH ROW
    EXECUTE FUNCTION sync_payment_utr_registry_from_transaction();

