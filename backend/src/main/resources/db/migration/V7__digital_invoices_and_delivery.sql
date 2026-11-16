-- ====================================================================
-- Phase 7: Digital Invoices, Public Token Access, QR Delivery & WhatsApp Sharing
-- Secure token access for customers, QR code delivery, WhatsApp sharing audit,
-- and PDF invoice generation.
-- ====================================================================

-- 1. Add public_access_token to sales table
ALTER TABLE sales ADD COLUMN IF NOT EXISTS public_access_token VARCHAR(64);

-- 2. Backfill any existing records with random unique token
UPDATE sales 
SET public_access_token = md5(random()::text || clock_timestamp()::text || id::text) 
WHERE public_access_token IS NULL;

-- 3. Enforce NOT NULL and UNIQUE constraint
ALTER TABLE sales ALTER COLUMN public_access_token SET NOT NULL;
ALTER TABLE sales ADD CONSTRAINT uk_sales_public_token UNIQUE (public_access_token);
CREATE INDEX IF NOT EXISTS idx_sales_public_token ON sales(public_access_token);

-- 4. Create Invoice Delivery Logs Table
CREATE TABLE IF NOT EXISTS invoice_delivery_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    sale_id BIGINT NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    channel VARCHAR(30) NOT NULL,
    recipient_phone VARCHAR(50),
    initiated_by VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'INITIATED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_delivery_channel CHECK (channel IN ('WHATSAPP_LINK', 'QR_SCAN', 'PDF_DOWNLOAD'))
);

CREATE INDEX IF NOT EXISTS idx_delivery_logs_tenant ON invoice_delivery_logs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_delivery_logs_sale ON invoice_delivery_logs(sale_id);
CREATE INDEX IF NOT EXISTS idx_delivery_logs_created_at ON invoice_delivery_logs(tenant_id, created_at);
