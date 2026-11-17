-- ============================================================================
-- V17__enterprise_reports_import_backup_cleanup.sql
-- Enterprise Modules:
--   1. Reports & Analytics (Performance score, saved reports, scheduled reports, staff permissions)
--   2. Excel Product Import Free (Drafts, Import History)
--   3. Paid Database Backup & Google Drive (Pricing, Subscriptions, Payments, Records, Restore)
--   4. Smart Cleanup & Full Hard Reset (Cleanup logs, Hard reset logs)
-- ============================================================================

-- 1. Business Performance Scores
CREATE TABLE business_performance_scores (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    total_score INT NOT NULL CHECK (total_score >= 0 AND total_score <= 100),
    sales_score INT NOT NULL,
    profit_score INT NOT NULL,
    inventory_score INT NOT NULL,
    customer_score INT NOT NULL,
    expense_score INT NOT NULL,
    previous_score INT,
    score_change NUMERIC(5,2),
    score_date DATE NOT NULL,
    metrics_snapshot TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_perf_scores_tenant_date UNIQUE (tenant_id, score_date)
);

CREATE INDEX idx_perf_scores_tenant_date ON business_performance_scores(tenant_id, score_date DESC);

-- 2. Saved Reports
CREATE TABLE saved_reports (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL,
    query_config TEXT NOT NULL,
    chart_type VARCHAR(30) NOT NULL DEFAULT 'TABLE',
    is_owner_template BOOLEAN NOT NULL DEFAULT FALSE,
    is_global_template BOOLEAN NOT NULL DEFAULT FALSE,
    template_version INT NOT NULL DEFAULT 1,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_saved_reports_tenant ON saved_reports(tenant_id, category);

-- 3. Scheduled Reports
CREATE TABLE scheduled_reports (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    report_id BIGINT REFERENCES saved_reports(id) ON DELETE CASCADE,
    report_name VARCHAR(150) NOT NULL,
    frequency VARCHAR(20) NOT NULL,
    delivery_time_ist VARCHAR(10) NOT NULL DEFAULT '09:00',
    recipient_email VARCHAR(150) NOT NULL,
    export_format VARCHAR(20) NOT NULL DEFAULT 'PDF',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    last_run_at TIMESTAMP WITH TIME ZONE,
    next_run_at TIMESTAMP WITH TIME ZONE,
    last_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    last_error TEXT,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_scheduled_reports_tenant ON scheduled_reports(tenant_id, is_active);

-- 4. Staff Report Permissions
CREATE TABLE staff_report_permissions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    can_view_sales BOOLEAN NOT NULL DEFAULT FALSE,
    can_view_profit BOOLEAN NOT NULL DEFAULT FALSE,
    can_view_expenses BOOLEAN NOT NULL DEFAULT FALSE,
    can_view_purchases BOOLEAN NOT NULL DEFAULT FALSE,
    can_view_collections BOOLEAN NOT NULL DEFAULT FALSE,
    can_export BOOLEAN NOT NULL DEFAULT FALSE,
    can_create_custom BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_staff_report_perm_user UNIQUE (tenant_id, user_id)
);

-- 5. Product Import Drafts
CREATE TABLE product_import_drafts (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    draft_name VARCHAR(150) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    data_json TEXT NOT NULL,
    duplicate_decisions_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    current_editor_username VARCHAR(100),
    lock_acquired_at TIMESTAMP WITH TIME ZONE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    recovery_until TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_import_drafts_tenant ON product_import_drafts(tenant_id, status);

-- 6. Product Import Histories
CREATE TABLE product_import_histories (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    import_number VARCHAR(100) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    imported_by VARCHAR(100) NOT NULL,
    total_products INT NOT NULL DEFAULT 0,
    total_variants INT NOT NULL DEFAULT 0,
    new_products INT NOT NULL DEFAULT 0,
    new_variants INT NOT NULL DEFAULT 0,
    updated_products INT NOT NULL DEFAULT 0,
    skipped_records INT NOT NULL DEFAULT 0,
    failed_records INT NOT NULL DEFAULT 0,
    error_details_json TEXT,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_import_histories_number UNIQUE (tenant_id, import_number)
);

CREATE INDEX idx_import_histories_tenant ON product_import_histories(tenant_id, created_at DESC);

-- 7. Backup Pricing Plans
CREATE TABLE backup_pricing_plans (
    id BIGSERIAL PRIMARY KEY,
    plan_code VARCHAR(50) NOT NULL UNIQUE,
    plan_name VARCHAR(100) NOT NULL,
    price_inr NUMERIC(12,2) NOT NULL,
    billing_cycle VARCHAR(20) NOT NULL,
    storage_limit_bytes BIGINT NOT NULL,
    free_restores_count INT NOT NULL DEFAULT 1,
    extra_restore_price_inr NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    retention_days INT NOT NULL DEFAULT 30,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Seed initial default backup pricing plans
INSERT INTO backup_pricing_plans (plan_code, plan_name, price_inr, billing_cycle, storage_limit_bytes, free_restores_count, extra_restore_price_inr, retention_days, is_active)
VALUES
('ONE_TIME_BASIC', 'One-Time Database Snapshot', 299.00, 'ONE_TIME', 5368709120, 1, 99.00, 30, true),
('BACKUP_MONTHLY_PRO', 'Monthly Cloud Backup Pro (10 GB)', 999.00, 'MONTHLY', 10737418240, 3, 49.00, 60, true),
('BACKUP_YEARLY_ENTERPRISE', 'Yearly Enterprise Cloud Backup (50 GB)', 7999.00, 'YEARLY', 53687091200, 10, 29.00, 365, true);

-- 8. Backup Subscriptions (Tenant Entitlement)
CREATE TABLE backup_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    entitlement_status VARCHAR(30) NOT NULL DEFAULT 'NOT_PURCHASED',
    plan_id BIGINT REFERENCES backup_pricing_plans(id),
    storage_limit_bytes BIGINT NOT NULL DEFAULT 0,
    storage_used_bytes BIGINT NOT NULL DEFAULT 0,
    free_restores_remaining INT NOT NULL DEFAULT 0,
    expires_at TIMESTAMP WITH TIME ZONE,
    last_payment_request_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_backup_subscriptions_tenant UNIQUE (tenant_id)
);

-- 9. Backup Payment Requests
CREATE TABLE backup_payment_requests (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    plan_id BIGINT REFERENCES backup_pricing_plans(id),
    amount NUMERIC(12,2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    transaction_reference VARCHAR(100) NOT NULL,
    verified_transaction_reference VARCHAR(100),
    payment_date DATE NOT NULL,
    screenshot_path VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    verified_by VARCHAR(100),
    verified_at TIMESTAMP WITH TIME ZONE,
    rejection_reason VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_backup_pay_req_tenant ON backup_payment_requests(tenant_id, status);

-- 10. Backup Records
CREATE TABLE backup_records (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    backup_number VARCHAR(100) NOT NULL,
    backup_type VARCHAR(30) NOT NULL,
    data_categories TEXT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    storage_provider VARCHAR(50) NOT NULL DEFAULT 'GOOGLE_DRIVE',
    google_drive_file_id VARCHAR(255),
    encryption_algorithm VARCHAR(50) NOT NULL DEFAULT 'AES-256-GCM',
    checksum_sha256 VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    retry_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    download_token VARCHAR(100),
    token_expires_at TIMESTAMP WITH TIME ZONE,
    is_cloud BOOLEAN NOT NULL DEFAULT TRUE,
    is_test_restore_passed BOOLEAN NOT NULL DEFAULT FALSE,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_backup_records_tenant_number UNIQUE (tenant_id, backup_number)
);

CREATE INDEX idx_backup_records_tenant ON backup_records(tenant_id, created_at DESC);

-- 11. Backup Templates
CREATE TABLE backup_templates (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    data_categories TEXT NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 12. Backup Restore Logs
CREATE TABLE backup_restore_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    backup_id BIGINT NOT NULL REFERENCES backup_records(id) ON DELETE CASCADE,
    restore_mode VARCHAR(20) NOT NULL,
    selected_categories TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    progress_percent INT NOT NULL DEFAULT 0,
    records_restored INT NOT NULL DEFAULT 0,
    is_test_restore BOOLEAN NOT NULL DEFAULT FALSE,
    initiated_by VARCHAR(100) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

-- 13. Staff Backup Permissions
CREATE TABLE staff_backup_permissions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    can_view_history BOOLEAN NOT NULL DEFAULT FALSE,
    can_manual_backup BOOLEAN NOT NULL DEFAULT FALSE,
    can_download BOOLEAN NOT NULL DEFAULT FALSE,
    can_restore BOOLEAN NOT NULL DEFAULT FALSE,
    can_delete BOOLEAN NOT NULL DEFAULT FALSE,
    can_receive_notifications BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_staff_backup_perm_user UNIQUE (tenant_id, user_id)
);

-- 14. Data Cleanup Logs
CREATE TABLE data_cleanup_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    cleanup_type VARCHAR(30) NOT NULL,
    records_cleaned INT NOT NULL DEFAULT 0,
    storage_freed_bytes BIGINT NOT NULL DEFAULT 0,
    pre_backup_id BIGINT REFERENCES backup_records(id),
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    details TEXT,
    initiated_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_cleanup_logs_tenant ON data_cleanup_logs(tenant_id, created_at DESC);

-- 15. Hard Reset Logs
CREATE TABLE hard_reset_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    pre_reset_backup_id BIGINT REFERENCES backup_records(id),
    records_deleted_summary TEXT NOT NULL,
    confirmation_phrase VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    initiated_by VARCHAR(100) NOT NULL,
    admin_notification_sent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_hard_reset_logs_tenant ON hard_reset_logs(tenant_id, created_at DESC);
