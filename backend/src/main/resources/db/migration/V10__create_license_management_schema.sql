-- ====================================================================
-- Phase 10.1: License Management Database Foundation
-- Multi-tenant footwear SaaS license management schema.
-- Includes license plans, tenant licenses, secure hashed license keys,
-- payment requests, verified payment transactions, and license audit logs.
-- ====================================================================

-- 1. license_plans: Available subscription plans (e.g. YEARLY)
CREATE TABLE IF NOT EXISTS license_plans (
    id BIGSERIAL PRIMARY KEY,
    plan_code VARCHAR(50) NOT NULL,
    plan_name VARCHAR(100) NOT NULL,
    duration_months INTEGER NOT NULL,
    duration_type VARCHAR(20) NOT NULL DEFAULT 'MONTHS',
    price NUMERIC(12, 2), -- Price left configurable; to be configured by Super Admin
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    trial_days INTEGER NOT NULL DEFAULT 7,
    grace_period_days INTEGER NOT NULL DEFAULT 3,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_license_plans_code UNIQUE (plan_code),
    CONSTRAINT chk_license_plans_duration CHECK (duration_months > 0),
    CONSTRAINT chk_license_plans_trial CHECK (trial_days >= 0),
    CONSTRAINT chk_license_plans_grace CHECK (grace_period_days >= 0),
    CONSTRAINT chk_license_plans_price CHECK (price IS NULL OR price >= 0)
);

CREATE INDEX IF NOT EXISTS idx_license_plans_code ON license_plans(plan_code);
CREATE INDEX IF NOT EXISTS idx_license_plans_active ON license_plans(is_active);

-- Seed initial default YEARLY plan (price configurable, not invented)
INSERT INTO license_plans (plan_code, plan_name, duration_months, duration_type, price, currency, trial_days, grace_period_days, is_active)
VALUES ('YEARLY', 'Yearly License', 12, 'MONTHS', NULL, 'INR', 7, 3, TRUE)
ON CONFLICT (plan_code) DO NOTHING;

-- 2. tenant_licenses: Current active license state for each shop tenant
CREATE TABLE IF NOT EXISTS tenant_licenses (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    license_plan_id BIGINT NOT NULL,
    license_status VARCHAR(30) NOT NULL DEFAULT 'TRIAL_ACTIVE',
    trial_started_at TIMESTAMP WITH TIME ZONE,
    trial_expires_at TIMESTAMP WITH TIME ZONE,
    paid_activated_at TIMESTAMP WITH TIME ZONE,
    paid_expires_at TIMESTAMP WITH TIME ZONE,
    grace_period_ends_at TIMESTAMP WITH TIME ZONE,
    activated_by VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_tenant_licenses_tenant UNIQUE (tenant_id),
    CONSTRAINT uk_tenant_licenses_id_tenant UNIQUE (id, tenant_id),
    CONSTRAINT fk_tenant_licenses_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT,
    CONSTRAINT fk_tenant_licenses_plan FOREIGN KEY (license_plan_id) REFERENCES license_plans(id) ON DELETE RESTRICT,
    CONSTRAINT chk_tenant_license_status CHECK (license_status IN ('TRIAL_ACTIVE', 'GRACE_PERIOD', 'ACTIVE', 'EXPIRED', 'SUSPENDED', 'REVOKED'))
);

CREATE INDEX IF NOT EXISTS idx_tenant_licenses_tenant ON tenant_licenses(tenant_id);
CREATE INDEX IF NOT EXISTS idx_tenant_licenses_status ON tenant_licenses(license_status);
CREATE INDEX IF NOT EXISTS idx_tenant_licenses_trial_expires ON tenant_licenses(trial_expires_at);
CREATE INDEX IF NOT EXISTS idx_tenant_licenses_paid_expires ON tenant_licenses(paid_expires_at);
CREATE INDEX IF NOT EXISTS idx_tenant_licenses_grace_ends ON tenant_licenses(grace_period_ends_at);

-- 3. license_keys: Cryptographically hashed license keys bound to tenants
CREATE TABLE IF NOT EXISTS license_keys (
    id BIGSERIAL PRIMARY KEY,
    tenant_license_id BIGINT,
    tenant_id VARCHAR(64),
    key_hash VARCHAR(128) NOT NULL,
    key_prefix VARCHAR(20) NOT NULL,
    key_status VARCHAR(30) NOT NULL DEFAULT 'GENERATED',
    generated_by VARCHAR(100) NOT NULL,
    assigned_at TIMESTAMP WITH TIME ZONE,
    activated_at TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_license_keys_hash UNIQUE (key_hash),
    CONSTRAINT fk_license_keys_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT,
    CONSTRAINT fk_license_keys_tenant_license FOREIGN KEY (tenant_license_id, tenant_id) REFERENCES tenant_licenses(id, tenant_id) ON DELETE RESTRICT,
    CONSTRAINT chk_license_key_status CHECK (key_status IN ('GENERATED', 'ASSIGNED', 'ACTIVATED', 'REVOKED'))
);

CREATE INDEX IF NOT EXISTS idx_license_keys_tenant ON license_keys(tenant_id);
CREATE INDEX IF NOT EXISTS idx_license_keys_status ON license_keys(key_status);
CREATE INDEX IF NOT EXISTS idx_license_keys_prefix ON license_keys(key_prefix);
CREATE INDEX IF NOT EXISTS idx_license_keys_license_id ON license_keys(tenant_license_id);

-- 4. license_payment_requests: Renewal payment requests submitted by shop owners
CREATE TABLE IF NOT EXISTS license_payment_requests (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    tenant_license_id BIGINT NOT NULL,
    requested_plan_id BIGINT NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    payment_method VARCHAR(30) NOT NULL DEFAULT 'UPI',
    transaction_reference VARCHAR(100) NOT NULL,
    payment_request_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by VARCHAR(100),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    rejection_reason VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_license_payment_req_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT,
    CONSTRAINT fk_license_payment_req_license FOREIGN KEY (tenant_license_id, tenant_id) REFERENCES tenant_licenses(id, tenant_id) ON DELETE RESTRICT,
    CONSTRAINT fk_license_payment_req_plan FOREIGN KEY (requested_plan_id) REFERENCES license_plans(id) ON DELETE RESTRICT,
    CONSTRAINT chk_license_payment_req_status CHECK (payment_request_status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT chk_license_payment_req_amount CHECK (amount > 0),
    CONSTRAINT chk_license_payment_req_method CHECK (payment_method IN ('UPI', 'BANK_TRANSFER'))
);

CREATE INDEX IF NOT EXISTS idx_license_payment_req_tenant ON license_payment_requests(tenant_id);
CREATE INDEX IF NOT EXISTS idx_license_payment_req_status ON license_payment_requests(payment_request_status);
CREATE INDEX IF NOT EXISTS idx_license_payment_req_tx_ref ON license_payment_requests(tenant_id, transaction_reference);
CREATE INDEX IF NOT EXISTS idx_license_payment_req_submitted ON license_payment_requests(submitted_at);

-- 5. license_payment_transactions: Verified permanent payment audit records
CREATE TABLE IF NOT EXISTS license_payment_transactions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    license_payment_request_id BIGINT,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    payment_method VARCHAR(30) NOT NULL,
    transaction_reference VARCHAR(100) NOT NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'VERIFIED',
    verified_by VARCHAR(100) NOT NULL,
    verified_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_license_payment_tx_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE RESTRICT,
    CONSTRAINT fk_license_payment_tx_request FOREIGN KEY (license_payment_request_id) REFERENCES license_payment_requests(id) ON DELETE RESTRICT,
    CONSTRAINT chk_license_payment_tx_amount CHECK (amount > 0),
    CONSTRAINT chk_license_payment_tx_status CHECK (verification_status IN ('VERIFIED')),
    CONSTRAINT chk_license_payment_tx_method CHECK (payment_method IN ('UPI', 'BANK_TRANSFER')),
    CONSTRAINT uk_license_payment_tx_ref UNIQUE (payment_method, transaction_reference)
);

CREATE INDEX IF NOT EXISTS idx_license_payment_tx_tenant ON license_payment_transactions(tenant_id);
CREATE INDEX IF NOT EXISTS idx_license_payment_tx_verified_at ON license_payment_transactions(verified_at);
CREATE INDEX IF NOT EXISTS idx_license_payment_tx_request_id ON license_payment_transactions(license_payment_request_id);

-- 6. license_audit_logs: Permanent audit trail of all license status transitions and actions
CREATE TABLE IF NOT EXISTS license_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64),
    license_id BIGINT,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    performed_by VARCHAR(100) NOT NULL,
    details TEXT,
    ip_address VARCHAR(45),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_license_audit_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE SET NULL,
    CONSTRAINT chk_license_audit_action CHECK (action IN (
        'TRIAL_STARTED',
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
    ))
);

CREATE INDEX IF NOT EXISTS idx_license_audit_tenant ON license_audit_logs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_license_audit_license ON license_audit_logs(license_id);
CREATE INDEX IF NOT EXISTS idx_license_audit_action ON license_audit_logs(action);
CREATE INDEX IF NOT EXISTS idx_license_audit_created ON license_audit_logs(created_at);

