-- ====================================================================
-- Phase 28: POS / Billing Hardening, Change Tracking & Composite Tenant FKs
-- Enforces composite tenant foreign keys on sale_items, sale_payments,
-- and stock_adjustment_items, and adds change_amount to sales.
-- ====================================================================

-- 1. Add change_amount to sales table
ALTER TABLE sales ADD COLUMN IF NOT EXISTS change_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00;

-- 2. Add composite unique constraint on sales (tenant_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uk_sales_tenant_id'
    ) THEN
        ALTER TABLE sales ADD CONSTRAINT uk_sales_tenant_id UNIQUE (tenant_id, id);
    END IF;
END $$;

-- 3. Add composite foreign key on sale_items -> product_variants(tenant_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_sale_items_tenant_variant'
    ) THEN
        ALTER TABLE sale_items
            ADD CONSTRAINT fk_sale_items_tenant_variant
            FOREIGN KEY (tenant_id, variant_id)
            REFERENCES product_variants(tenant_id, id)
            ON DELETE RESTRICT;
    END IF;
END $$;

-- 4. Add composite foreign key on sale_items -> sales(tenant_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_sale_items_tenant_sale'
    ) THEN
        ALTER TABLE sale_items
            ADD CONSTRAINT fk_sale_items_tenant_sale
            FOREIGN KEY (tenant_id, sale_id)
            REFERENCES sales(tenant_id, id)
            ON DELETE CASCADE;
    END IF;
END $$;

-- 5. Add composite foreign key on sale_payments -> sales(tenant_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_sale_payments_tenant_sale'
    ) THEN
        ALTER TABLE sale_payments
            ADD CONSTRAINT fk_sale_payments_tenant_sale
            FOREIGN KEY (tenant_id, sale_id)
            REFERENCES sales(tenant_id, id)
            ON DELETE CASCADE;
    END IF;
END $$;

-- 6. Add composite unique constraint on stock_adjustments (tenant_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uk_stock_adjustments_tenant_id'
    ) THEN
        ALTER TABLE stock_adjustments ADD CONSTRAINT uk_stock_adjustments_tenant_id UNIQUE (tenant_id, id);
    END IF;
END $$;

-- 7. Add composite foreign key on stock_adjustment_items -> stock_adjustments(tenant_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_stock_adj_items_tenant_adj'
    ) THEN
        ALTER TABLE stock_adjustment_items
            ADD CONSTRAINT fk_stock_adj_items_tenant_adj
            FOREIGN KEY (tenant_id, adjustment_id)
            REFERENCES stock_adjustments(tenant_id, id)
            ON DELETE CASCADE;
    END IF;
END $$;

