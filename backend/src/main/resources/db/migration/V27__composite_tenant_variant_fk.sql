-- ====================================================================
-- Phase 27: Enforce Database-Level Composite Tenant Ownership Integrity
-- Adds composite unique constraint on product_variants(tenant_id, id)
-- and composite foreign keys on inventory, stock_movements, and
-- stock_adjustment_items to guarantee that referenced variants strictly
-- belong to the same tenant at the database schema level.
-- ====================================================================

-- 1. Add composite unique constraint on product_variants(tenant_id, id)
ALTER TABLE product_variants
    ADD CONSTRAINT uk_product_variants_tenant_id UNIQUE (tenant_id, id);

-- 2. Add composite foreign key on inventory
ALTER TABLE inventory
    ADD CONSTRAINT fk_inventory_tenant_variant
    FOREIGN KEY (tenant_id, variant_id)
    REFERENCES product_variants (tenant_id, id)
    ON DELETE RESTRICT;

-- 3. Add composite foreign key on stock_movements
ALTER TABLE stock_movements
    ADD CONSTRAINT fk_stock_movements_tenant_variant
    FOREIGN KEY (tenant_id, variant_id)
    REFERENCES product_variants (tenant_id, id)
    ON DELETE RESTRICT;

-- 4. Add composite foreign key on stock_adjustment_items
ALTER TABLE stock_adjustment_items
    ADD CONSTRAINT fk_stock_adjustment_items_tenant_variant
    FOREIGN KEY (tenant_id, variant_id)
    REFERENCES product_variants (tenant_id, id)
    ON DELETE RESTRICT;

