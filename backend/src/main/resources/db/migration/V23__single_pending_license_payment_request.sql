-- ============================================================================
-- V23: Prevent multiple simultaneous pending payment requests per tenant
-- ============================================================================

CREATE UNIQUE INDEX IF NOT EXISTS uk_license_payment_req_tenant_pending
    ON license_payment_requests (tenant_id)
    WHERE payment_request_status = 'PENDING';

