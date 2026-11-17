-- ============================================================================
-- V15: Immutable Plan Price Snapshot for License Payment Requests
-- ============================================================================

-- 1. Add plan_price_snapshot to license_payment_requests
ALTER TABLE license_payment_requests
    ADD COLUMN IF NOT EXISTS plan_price_snapshot NUMERIC(12, 2);

-- 2. Backfill existing payment requests with amount (which matched plan price at creation)
UPDATE license_payment_requests
SET plan_price_snapshot = amount
WHERE plan_price_snapshot IS NULL;

-- 3. Enforce NOT NULL and positive constraint
ALTER TABLE license_payment_requests
    ALTER COLUMN plan_price_snapshot SET NOT NULL;

ALTER TABLE license_payment_requests
    DROP CONSTRAINT IF EXISTS chk_license_payment_req_price_snapshot;

ALTER TABLE license_payment_requests
    ADD CONSTRAINT chk_license_payment_req_price_snapshot CHECK (plan_price_snapshot > 0);

