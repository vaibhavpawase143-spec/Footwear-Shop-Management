-- ====================================================================
-- Phase 25: Enforce ON DELETE RESTRICT on Variant Foreign Keys
-- Replaces ON DELETE CASCADE with ON DELETE RESTRICT on inventory,
-- stock_movements, and stock_adjustment_items to guarantee referential
-- integrity and prevent accidental or concurrent loss of audit records.
-- ====================================================================

DO $$
DECLARE
    r RECORD;
BEGIN
    -- 1. Drop existing FK from inventory to product_variants
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.constraint_column_usage ccu ON tc.constraint_name = ccu.constraint_name
        WHERE tc.table_name = 'inventory' AND ccu.table_name = 'product_variants' AND tc.constraint_type = 'FOREIGN KEY'
    ) LOOP
        EXECUTE 'ALTER TABLE inventory DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;

    -- 2. Drop existing FK from stock_movements to product_variants
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.constraint_column_usage ccu ON tc.constraint_name = ccu.constraint_name
        WHERE tc.table_name = 'stock_movements' AND ccu.table_name = 'product_variants' AND tc.constraint_type = 'FOREIGN KEY'
    ) LOOP
        EXECUTE 'ALTER TABLE stock_movements DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;

    -- 3. Drop existing FK from stock_adjustment_items to product_variants
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.constraint_column_usage ccu ON tc.constraint_name = ccu.constraint_name
        WHERE tc.table_name = 'stock_adjustment_items' AND ccu.table_name = 'product_variants' AND tc.constraint_type = 'FOREIGN KEY'
    ) LOOP
        EXECUTE 'ALTER TABLE stock_adjustment_items DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;
END $$;

-- Re-create constraints with ON DELETE RESTRICT
ALTER TABLE inventory
    ADD CONSTRAINT fk_inventory_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE RESTRICT;

ALTER TABLE stock_movements
    ADD CONSTRAINT fk_stock_movements_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE RESTRICT;

ALTER TABLE stock_adjustment_items
    ADD CONSTRAINT fk_stock_adjustment_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE RESTRICT;

