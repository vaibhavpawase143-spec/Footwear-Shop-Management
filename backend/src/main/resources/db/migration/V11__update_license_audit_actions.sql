-- ============================================================================
-- V11: Update license audit log actions for lifecycle events
-- Adds TRIAL_EXPIRED and GRACE_PERIOD_STARTED to chk_license_audit_action
-- ============================================================================

ALTER TABLE license_audit_logs DROP CONSTRAINT IF EXISTS chk_license_audit_action;

ALTER TABLE license_audit_logs ADD CONSTRAINT chk_license_audit_action CHECK (action IN (
    'TRIAL_STARTED',
    'TRIAL_EXPIRED',
    'GRACE_PERIOD_STARTED',
    'LICENSE_KEY_GENERATED',
    'LICENSE_KEY_ASSIGNED',
    'LICENSE_ACTIVATED',
    'LICENSE_EXTENDED',
    'PAYMENT_SUBMITTED',
    'PAYMENT_APPROVED',
    'PAYMENT_REJECTED',
    'LICENSE_SUSPENDED',
    'LICENSE_REVOKED',
    'LICENSE_EXPIRED'
));

