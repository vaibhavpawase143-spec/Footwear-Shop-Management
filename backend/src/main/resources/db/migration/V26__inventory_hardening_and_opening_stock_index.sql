-- ====================================================================
-- Phase 26: Inventory Hardening & Opening Stock Unique Constraint
-- Enforces that at most one OPENING_STOCK movement can exist per variant
-- per tenant at the database level.
-- ====================================================================

CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_movements_tenant_variant_opening 
    ON stock_movements (tenant_id, variant_id) 
    WHERE movement_type = 'OPENING_STOCK';

