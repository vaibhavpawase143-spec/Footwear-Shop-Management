-- ====================================================================
-- Phase 3: Tenant Management, Shop Profiles, Settings & Staff Invitations
-- ====================================================================

-- 1. Extend tenants table with shop profile fields
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS phone VARCHAR(50);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS email VARCHAR(255);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS address VARCHAR(255);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS city VARCHAR(100);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS state VARCHAR(100);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS postal_code VARCHAR(20);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS country VARCHAR(100);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS currency VARCHAR(10) NOT NULL DEFAULT 'USD';
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS timezone VARCHAR(50) NOT NULL DEFAULT 'UTC';
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS logo_url VARCHAR(500);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS business_registration_no VARCHAR(100);
ALTER TABLE tenants ADD COLUMN IF NOT EXISTS tax_number VARCHAR(100);

-- 2. Tenant Settings Table
CREATE TABLE IF NOT EXISTS tenant_settings (
    tenant_id VARCHAR(64) PRIMARY KEY REFERENCES tenants(id) ON DELETE CASCADE,
    allow_staff_discount BOOLEAN NOT NULL DEFAULT FALSE,
    max_discount_percentage NUMERIC(5,2) NOT NULL DEFAULT 15.00,
    low_stock_alert_threshold INT NOT NULL DEFAULT 5,
    enable_loyalty_points BOOLEAN NOT NULL DEFAULT TRUE,
    default_tax_rate NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    receipt_header_message VARCHAR(255),
    receipt_footer_message VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tenant_settings_tenant_id ON tenant_settings(tenant_id);

-- 3. Staff Invitations Table
CREATE TABLE IF NOT EXISTS staff_invitations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    role_name VARCHAR(50) NOT NULL DEFAULT 'ROLE_STAFF',
    invitation_token_hash VARCHAR(64) NOT NULL UNIQUE,
    invited_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    accepted_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_staff_invitations_tenant_id ON staff_invitations(tenant_id);
CREATE INDEX IF NOT EXISTS idx_staff_invitations_email ON staff_invitations(tenant_id, email);
CREATE INDEX IF NOT EXISTS idx_staff_invitations_token_hash ON staff_invitations(invitation_token_hash);
CREATE INDEX IF NOT EXISTS idx_staff_invitations_status ON staff_invitations(status);

