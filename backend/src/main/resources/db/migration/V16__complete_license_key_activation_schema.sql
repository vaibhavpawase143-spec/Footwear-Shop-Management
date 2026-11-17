-- ============================================================================
-- V16: Complete License Key Generation, Activation, Renewal & Production Security (Phase 10.4)
-- ============================================================================

-- 1. Enhance license_keys table
ALTER TABLE license_keys
    ADD COLUMN IF NOT EXISTS payment_request_id BIGINT,
    ADD COLUMN IF NOT EXISTS key_mask VARCHAR(50),
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100),
    ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITH TIME ZONE;

-- Add foreign key from license_keys to license_payment_requests
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_license_keys_payment_req'
    ) THEN
        ALTER TABLE license_keys
            ADD CONSTRAINT fk_license_keys_payment_req
            FOREIGN KEY (payment_request_id) REFERENCES license_payment_requests(id) ON DELETE RESTRICT;
    END IF;
END $$;

-- Update key_status check constraint to include EXPIRED and INVALIDATED
ALTER TABLE license_keys DROP CONSTRAINT IF EXISTS chk_license_key_status;
ALTER TABLE license_keys ADD CONSTRAINT chk_license_key_status
    CHECK (key_status IN ('GENERATED', 'ASSIGNED', 'ACTIVATED', 'EXPIRED', 'INVALIDATED', 'REVOKED'));

-- Database constraint: Only one pending key per tenant (GENERATED or ASSIGNED)
DROP INDEX IF EXISTS uk_license_keys_single_pending;
CREATE UNIQUE INDEX uk_license_keys_single_pending 
    ON license_keys (tenant_id) 
    WHERE key_status IN ('GENERATED', 'ASSIGNED');

-- Idempotency key uniqueness
DROP INDEX IF EXISTS uk_license_keys_idempotency;
CREATE UNIQUE INDEX uk_license_keys_idempotency 
    ON license_keys (idempotency_key) 
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_license_keys_payment_req ON license_keys(payment_request_id);
CREATE INDEX IF NOT EXISTS idx_license_keys_expires_at ON license_keys(expires_at);

-- 2. Create license_key_regenerations table
CREATE TABLE IF NOT EXISTS license_key_regenerations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    old_license_key_id BIGINT NOT NULL,
    new_license_key_id BIGINT NOT NULL,
    old_key_mask VARCHAR(50) NOT NULL,
    new_key_mask VARCHAR(50) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    regenerated_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_license_regen_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT,
    CONSTRAINT fk_license_regen_old_key FOREIGN KEY (old_license_key_id) REFERENCES license_keys(id) ON DELETE RESTRICT,
    CONSTRAINT fk_license_regen_new_key FOREIGN KEY (new_license_key_id) REFERENCES license_keys(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_license_regen_tenant ON license_key_regenerations(tenant_id);
CREATE INDEX IF NOT EXISTS idx_license_regen_created ON license_key_regenerations(created_at);

-- 3. Create license_activation_attempts and license_activation_locks tables
CREATE TABLE IF NOT EXISTS license_activation_attempts (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    ip_address VARCHAR(45) NOT NULL,
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    success BOOLEAN NOT NULL DEFAULT FALSE,
    failure_reason VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_license_act_att_tenant ON license_activation_attempts(tenant_id, attempted_at);
CREATE INDEX IF NOT EXISTS idx_license_act_att_ip ON license_activation_attempts(ip_address, attempted_at);

CREATE TABLE IF NOT EXISTS license_activation_locks (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    ip_address VARCHAR(45) NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 5,
    locked_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_until TIMESTAMP WITH TIME ZONE NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    unlocked_at TIMESTAMP WITH TIME ZONE,
    unlocked_by VARCHAR(100),
    unlock_reason VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_license_locks_tenant ON license_activation_locks(tenant_id, is_active);
CREATE INDEX IF NOT EXISTS idx_license_locks_ip ON license_activation_locks(ip_address, is_active);
CREATE INDEX IF NOT EXISTS idx_license_locks_until ON license_activation_locks(locked_until);

-- 4. Create license_notifications table
CREATE TABLE IF NOT EXISTS license_notifications (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    recipient_email VARCHAR(150),
    notification_type VARCHAR(50) NOT NULL,
    channel VARCHAR(20) NOT NULL CHECK (channel IN ('DASHBOARD', 'EMAIL')),
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'READ')),
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    sent_at TIMESTAMP WITH TIME ZONE,
    read_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_license_notif_tenant ON license_notifications(tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_license_notif_created ON license_notifications(created_at);

-- 5. Create historical_data_exports table
CREATE TABLE IF NOT EXISTS historical_data_exports (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    shop_name VARCHAR(150) NOT NULL,
    requested_by VARCHAR(100) NOT NULL,
    export_category VARCHAR(50) NOT NULL,
    file_format VARCHAR(10) NOT NULL CHECK (file_format IN ('CSV', 'XLSX', 'PDF')),
    start_date DATE,
    end_date DATE,
    file_path VARCHAR(500),
    file_size_bytes BIGINT,
    record_count INTEGER,
    checksum_sha256 VARCHAR(64),
    download_token VARCHAR(100) NOT NULL UNIQUE,
    token_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'READY', 'DOWNLOADED', 'EXPIRED', 'FAILED')),
    error_message VARCHAR(500),
    ip_address VARCHAR(45),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_historical_export_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_hist_export_tenant ON historical_data_exports(tenant_id);
CREATE INDEX IF NOT EXISTS idx_hist_export_token ON historical_data_exports(download_token);
CREATE INDEX IF NOT EXISTS idx_hist_export_expires ON historical_data_exports(token_expires_at);

-- 6. Create critical_incidents and incident_evidences tables
CREATE TABLE IF NOT EXISTS critical_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_code VARCHAR(50) NOT NULL UNIQUE,
    severity VARCHAR(10) NOT NULL CHECK (severity IN ('P1', 'P2', 'P3', 'P4')),
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED', 'SLA_BREACHED')),
    affected_tenants TEXT,
    root_cause_analysis TEXT,
    solution TEXT,
    technical_changes TEXT,
    testing_evidence TEXT,
    rollback_details TEXT,
    reported_by VARCHAR(100) NOT NULL,
    assigned_to VARCHAR(100),
    resolved_by VARCHAR(100),
    resolution_approved_by VARCHAR(100),
    sla_deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    escalated_at TIMESTAMP WITH TIME ZONE,
    reported_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_critical_incidents_code ON critical_incidents(incident_code);
CREATE INDEX IF NOT EXISTS idx_critical_incidents_severity ON critical_incidents(severity);
CREATE INDEX IF NOT EXISTS idx_critical_incidents_status ON critical_incidents(status);
CREATE INDEX IF NOT EXISTS idx_critical_incidents_sla ON critical_incidents(sla_deadline);

CREATE TABLE IF NOT EXISTS incident_evidences (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    checksum_sha256 VARCHAR(64) NOT NULL,
    uploaded_by VARCHAR(100) NOT NULL,
    uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_incident_evidences_incident FOREIGN KEY (incident_id) REFERENCES critical_incidents(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_incident_evidences_inc ON incident_evidences(incident_id);

-- 7. Update license_audit_logs action check constraint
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
    'LICENSE_EXPIRED',
    'LICENSE_KEY_REGENERATED',
    'ACTIVATION_LOCKED',
    'ACTIVATION_UNLOCKED',
    'ACTIVATION_FAILED',
    'DATA_EXPORT_REQUESTED',
    'DATA_EXPORT_COMPLETED',
    'INCIDENT_REPORTED',
    'INCIDENT_RESOLVED',
    'SECURITY_ALERT'
));

