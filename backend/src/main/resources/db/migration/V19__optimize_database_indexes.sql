-- =============================================================================
-- V19: ENTERPRISE DATABASE INDEX OPTIMIZATION
-- Database: PostgreSQL 17
-- Module: Phase 1 Index Optimization
-- Description:
--   1. Drops 16 verified redundant non-unique indexes that duplicate UNIQUE constraints.
--   2. Preserves 2 verified partial indexes (idx_license_keys_tenant and idx_product_variants_barcode).
--   3. Upgrades/creates 26 supporting indexes for unindexed foreign keys to eliminate table scan locks.
--   4. Updates PostgreSQL query planner statistics via ANALYZE.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. DROP 16 VERIFIED REDUNDANT NON-UNIQUE INDEXES
-- -----------------------------------------------------------------------------

-- Duplicates uk_bill_customization_tenant (tenant_id)
DROP INDEX IF EXISTS idx_bill_customization_tenant;

-- Duplicates uk_perf_scores_tenant_date (tenant_id, score_date) - reverse scan cost is identical
DROP INDEX IF EXISTS idx_perf_scores_tenant_date;

-- Duplicates critical_incidents_incident_code_key (incident_code)
DROP INDEX IF EXISTS idx_critical_incidents_code;

-- Duplicates gst_invoices_sale_id_key (sale_id)
DROP INDEX IF EXISTS idx_gst_invoices_sale_id;

-- Duplicates historical_data_exports_download_token_key (download_token)
DROP INDEX IF EXISTS idx_hist_export_token;

-- Duplicates uk_license_plans_code (plan_code)
DROP INDEX IF EXISTS idx_license_plans_code;

-- Duplicates uk_product_variants_tenant_sku (tenant_id, sku)
DROP INDEX IF EXISTS idx_product_variants_sku;

-- Duplicates refresh_tokens_token_hash_key (token_hash)
DROP INDEX IF EXISTS idx_refresh_tokens_token_hash;

-- Duplicates uk_sales_tenant_number (tenant_id, sale_number)
DROP INDEX IF EXISTS idx_sales_number;

-- Duplicates uk_sales_public_token (public_access_token)
DROP INDEX IF EXISTS idx_sales_public_token;

-- Duplicates shop_gst_settings_tenant_id_key (tenant_id)
DROP INDEX IF EXISTS idx_shop_gst_settings_tenant;

-- Duplicates staff_invitations_invitation_token_hash_key (invitation_token_hash)
DROP INDEX IF EXISTS idx_staff_invitations_token_hash;

-- Duplicates uk_tenant_licenses_tenant (tenant_id)
DROP INDEX IF EXISTS idx_tenant_licenses_tenant;

-- Duplicates tenant_settings_pkey (tenant_id)
DROP INDEX IF EXISTS idx_tenant_settings_tenant_id;

-- Duplicates tenants_subdomain_key (subdomain)
DROP INDEX IF EXISTS idx_tenants_subdomain;

-- Duplicates uq_users_tenant_email (tenant_id, email)
DROP INDEX IF EXISTS idx_users_tenant_email;


-- -----------------------------------------------------------------------------
-- 2. EXPLICITLY PRESERVED PARTIAL INDEXES (DO NOT DROP)
-- -----------------------------------------------------------------------------
-- DO NOT DROP idx_license_keys_tenant: Counterpart is partial (WHERE key_status IN ('GENERATED', 'ASSIGNED'))
-- DO NOT DROP idx_product_variants_barcode: Counterpart is partial (WHERE barcode IS NOT NULL)


-- -----------------------------------------------------------------------------
-- 3. CREATE SUPPORTING INDEXES FOR UNINDEXED FOREIGN KEYS (26 TOTAL)
-- -----------------------------------------------------------------------------

-- High-traffic POS return & exchange child lines
CREATE INDEX IF NOT EXISTS idx_exchange_items_tenant_variant
    ON exchange_items (tenant_id, replacement_variant_id);

CREATE INDEX IF NOT EXISTS idx_return_items_tenant_variant
    ON return_items (tenant_id, returned_variant_id);

CREATE INDEX IF NOT EXISTS idx_returns_tenant_processed_by
    ON returns (tenant_id, processed_by_id);

-- High-traffic GST line items & credit notes
CREATE INDEX IF NOT EXISTS idx_gst_inv_items_tenant_sale_item
    ON gst_invoice_items (tenant_id, sale_item_id);

CREATE INDEX IF NOT EXISTS idx_gst_cdn_tenant_return
    ON gst_credit_debit_notes (tenant_id, return_id);

CREATE INDEX IF NOT EXISTS idx_gst_cdn_items_tenant
    ON gst_credit_debit_note_items (tenant_id);

CREATE INDEX IF NOT EXISTS idx_purchase_gst_items_tenant
    ON purchase_gst_items (tenant_id);

-- Catalog subcategories & sizing references
CREATE INDEX IF NOT EXISTS idx_products_tenant_subcategory
    ON products (tenant_id, subcategory_id);

CREATE INDEX IF NOT EXISTS idx_product_variants_tenant_size
    ON product_variants (tenant_id, size_id);

CREATE INDEX IF NOT EXISTS idx_product_variants_tenant_size_sys
    ON product_variants (tenant_id, size_system_id);

-- License & subscription relations
CREATE INDEX IF NOT EXISTS idx_license_payment_req_plan
    ON license_payment_requests (requested_plan_id);

CREATE INDEX IF NOT EXISTS idx_tenant_licenses_plan
    ON tenant_licenses (license_plan_id);

-- Replace single-column index on license_keys with composite (tenant_license_id, tenant_id)
DROP INDEX IF EXISTS idx_license_keys_license_id;
CREATE INDEX IF NOT EXISTS idx_license_keys_license_id
    ON license_keys (tenant_license_id, tenant_id);

CREATE INDEX IF NOT EXISTS idx_license_pay_req_license
    ON license_payment_requests (tenant_license_id, tenant_id);

CREATE INDEX IF NOT EXISTS idx_license_regen_new_key
    ON license_key_regenerations (new_license_key_id);

CREATE INDEX IF NOT EXISTS idx_license_regen_old_key
    ON license_key_regenerations (old_license_key_id);

-- Reporting & staff operations
CREATE INDEX IF NOT EXISTS idx_scheduled_reports_tenant_report
    ON scheduled_reports (tenant_id, report_id);

CREATE INDEX IF NOT EXISTS idx_staff_invitations_tenant_invited
    ON staff_invitations (tenant_id, invited_by_user_id);

CREATE INDEX IF NOT EXISTS idx_stock_adj_items_tenant
    ON stock_adjustment_items (tenant_id);

-- Backup & disaster recovery relations
CREATE INDEX IF NOT EXISTS idx_backup_pay_req_plan
    ON backup_payment_requests (plan_id);

CREATE INDEX IF NOT EXISTS idx_backup_subscriptions_plan
    ON backup_subscriptions (plan_id);

CREATE INDEX IF NOT EXISTS idx_backup_restore_logs_backup
    ON backup_restore_logs (backup_id);

CREATE INDEX IF NOT EXISTS idx_backup_restore_logs_tenant
    ON backup_restore_logs (tenant_id);

CREATE INDEX IF NOT EXISTS idx_backup_templates_tenant
    ON backup_templates (tenant_id);

CREATE INDEX IF NOT EXISTS idx_data_cleanup_logs_backup
    ON data_cleanup_logs (pre_backup_id);

CREATE INDEX IF NOT EXISTS idx_hard_reset_logs_backup
    ON hard_reset_logs (pre_reset_backup_id);


-- -----------------------------------------------------------------------------
-- 4. REFRESH POSTGRESQL QUERY PLANNER STATISTICS
-- -----------------------------------------------------------------------------
ANALYZE bill_customizations;
ANALYZE business_performance_scores;
ANALYZE critical_incidents;
ANALYZE gst_invoices;
ANALYZE historical_data_exports;
ANALYZE license_plans;
ANALYZE product_variants;
ANALYZE refresh_tokens;
ANALYZE sales;
ANALYZE shop_gst_settings;
ANALYZE staff_invitations;
ANALYZE tenant_licenses;
ANALYZE tenant_settings;
ANALYZE tenants;
ANALYZE users;
ANALYZE exchange_items;
ANALYZE return_items;
ANALYZE returns;
ANALYZE gst_invoice_items;
ANALYZE gst_credit_debit_notes;
ANALYZE gst_credit_debit_note_items;
ANALYZE products;
ANALYZE license_payment_requests;
ANALYZE scheduled_reports;
ANALYZE backup_payment_requests;
ANALYZE backup_subscriptions;
ANALYZE backup_restore_logs;
ANALYZE backup_templates;
ANALYZE data_cleanup_logs;
ANALYZE hard_reset_logs;
ANALYZE license_key_regenerations;
ANALYZE license_keys;
ANALYZE purchase_gst_items;
ANALYZE stock_adjustment_items;

