-- =============================================================================
-- V29: Multi-Store, Warehouse & Inter-Location Stock Transfers (Option B)
-- =============================================================================

-- 1. Locations (STORE / WAREHOUSE)
CREATE TABLE locations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    location_type VARCHAR(20) NOT NULL CHECK (location_type IN ('STORE', 'WAREHOUSE')),
    address VARCHAR(255),
    city VARCHAR(100),
    state VARCHAR(100),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_locations_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uk_locations_tenant_code UNIQUE (tenant_id, code)
);

CREATE UNIQUE INDEX uk_locations_tenant_default
    ON locations (tenant_id)
    WHERE is_default = TRUE;

CREATE INDEX idx_locations_tenant_active
    ON locations (tenant_id, is_active);

-- Backfill one default 'MAIN' STORE per existing tenant
INSERT INTO locations (tenant_id, code, name, location_type, is_default, is_active)
SELECT t.id, 'MAIN', 'Main Store', 'STORE', TRUE, TRUE
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM locations l WHERE l.tenant_id = t.id AND l.is_default = TRUE
);

-- 2. Stock Transfers (PENDING -> IN_TRANSIT -> RECEIVED / CANCELLED)
CREATE TABLE stock_transfers (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    transfer_number VARCHAR(50) NOT NULL,
    source_location_id BIGINT NOT NULL,
    destination_location_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'IN_TRANSIT', 'RECEIVED', 'CANCELLED')),
    notes VARCHAR(500),
    created_by VARCHAR(100) NOT NULL,
    dispatched_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_stock_transfers_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uk_stock_transfers_tenant_number UNIQUE (tenant_id, transfer_number),
    CONSTRAINT chk_stock_transfers_distinct_locations CHECK (source_location_id <> destination_location_id),
    CONSTRAINT fk_stock_transfers_source_loc FOREIGN KEY (tenant_id, source_location_id) REFERENCES locations(tenant_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_transfers_dest_loc FOREIGN KEY (tenant_id, destination_location_id) REFERENCES locations(tenant_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_stock_transfers_tenant_status
    ON stock_transfers (tenant_id, status, created_at DESC);

CREATE TABLE stock_transfer_items (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    transfer_id BIGINT NOT NULL,
    variant_id BIGINT NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    CONSTRAINT fk_stock_transfer_items_transfer FOREIGN KEY (tenant_id, transfer_id) REFERENCES stock_transfers(tenant_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_stock_transfer_items_variant FOREIGN KEY (tenant_id, variant_id) REFERENCES product_variants(tenant_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_stock_transfer_items_transfer
    ON stock_transfer_items (tenant_id, transfer_id);

-- 3. Staff Location Permissions (Optional per-location staff restriction)
CREATE TABLE staff_location_permissions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    location_id BIGINT NOT NULL,
    can_sell BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_inventory BOOLEAN NOT NULL DEFAULT TRUE,
    can_view_reports BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_staff_location_perm UNIQUE (tenant_id, user_id, location_id),
    CONSTRAINT fk_staff_loc_perm_location FOREIGN KEY (tenant_id, location_id) REFERENCES locations(tenant_id, id) ON DELETE CASCADE
);

-- 4. Location-scoped Inventory (replace uk_inventory_tenant_variant)
ALTER TABLE inventory ADD COLUMN location_id BIGINT;

UPDATE inventory i
SET location_id = l.id
FROM locations l
WHERE l.tenant_id = i.tenant_id AND l.is_default = TRUE AND i.location_id IS NULL;

ALTER TABLE inventory ALTER COLUMN location_id SET NOT NULL;
ALTER TABLE inventory DROP CONSTRAINT IF EXISTS uk_inventory_tenant_variant;
ALTER TABLE inventory ADD CONSTRAINT uk_inventory_tenant_location_variant UNIQUE (tenant_id, location_id, variant_id);
ALTER TABLE inventory ADD CONSTRAINT fk_inventory_tenant_location FOREIGN KEY (tenant_id, location_id) REFERENCES locations(tenant_id, id) ON DELETE RESTRICT;
CREATE INDEX idx_inventory_tenant_location ON inventory (tenant_id, location_id);

-- 5. Location-scoped Stock Movements (replace uk_stock_movements_tenant_variant_opening)
ALTER TABLE stock_movements ADD COLUMN location_id BIGINT;

UPDATE stock_movements sm
SET location_id = l.id
FROM locations l
WHERE l.tenant_id = sm.tenant_id AND l.is_default = TRUE AND sm.location_id IS NULL;

ALTER TABLE stock_movements ALTER COLUMN location_id SET NOT NULL;
DROP INDEX IF EXISTS uk_stock_movements_tenant_variant_opening;
CREATE UNIQUE INDEX uk_stock_movements_tenant_location_variant_opening
    ON stock_movements (tenant_id, location_id, variant_id)
    WHERE ((movement_type)::text = 'OPENING_STOCK'::text);
ALTER TABLE stock_movements ADD CONSTRAINT fk_stock_movements_tenant_location FOREIGN KEY (tenant_id, location_id) REFERENCES locations(tenant_id, id) ON DELETE RESTRICT;
CREATE INDEX idx_stock_movements_tenant_location ON stock_movements (tenant_id, location_id, created_at DESC);

-- 6. Location-scoped Sales (preserving all existing sales rows)
ALTER TABLE sales ADD COLUMN location_id BIGINT;

UPDATE sales s
SET location_id = l.id
FROM locations l
WHERE l.tenant_id = s.tenant_id AND l.is_default = TRUE AND s.location_id IS NULL;

ALTER TABLE sales ALTER COLUMN location_id SET NOT NULL;
ALTER TABLE sales ADD CONSTRAINT fk_sales_tenant_location FOREIGN KEY (tenant_id, location_id) REFERENCES locations(tenant_id, id) ON DELETE RESTRICT;
CREATE INDEX idx_sales_tenant_location_created ON sales (tenant_id, location_id, created_at);

-- 7. Location-scoped Returns (processed_location_id = counter store processing return/exchange)
ALTER TABLE returns ADD COLUMN processed_location_id BIGINT;

UPDATE returns r
SET processed_location_id = l.id
FROM locations l
WHERE l.tenant_id = r.tenant_id AND l.is_default = TRUE AND r.processed_location_id IS NULL;

ALTER TABLE returns ALTER COLUMN processed_location_id SET NOT NULL;
ALTER TABLE returns ADD CONSTRAINT fk_returns_tenant_location FOREIGN KEY (tenant_id, processed_location_id) REFERENCES locations(tenant_id, id) ON DELETE RESTRICT;
CREATE INDEX idx_returns_tenant_location_created ON returns (tenant_id, processed_location_id, created_at DESC);

-- 8. Backward-compatible default location resolution for legacy single-store inserts
CREATE OR REPLACE FUNCTION resolve_default_location_id(p_tenant_id VARCHAR)
RETURNS BIGINT AS $$
DECLARE
    v_loc_id BIGINT;
BEGIN
    SELECT id INTO v_loc_id
    FROM locations
    WHERE tenant_id = p_tenant_id AND is_default = TRUE
    LIMIT 1;

    IF v_loc_id IS NULL THEN
        INSERT INTO locations (tenant_id, code, name, location_type, is_default, is_active)
        VALUES (p_tenant_id, 'MAIN', 'Main Store', 'STORE', TRUE, TRUE)
        ON CONFLICT (tenant_id, code) DO UPDATE SET is_default = TRUE
        RETURNING id INTO v_loc_id;
    END IF;

    RETURN v_loc_id;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION trg_set_default_location_id()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.location_id IS NULL THEN
        NEW.location_id := resolve_default_location_id(NEW.tenant_id);
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION trg_set_default_processed_location_id()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.processed_location_id IS NULL THEN
        NEW.processed_location_id := resolve_default_location_id(NEW.tenant_id);
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_inventory_default_location BEFORE INSERT ON inventory FOR EACH ROW EXECUTE FUNCTION trg_set_default_location_id();
CREATE TRIGGER trg_stock_movements_default_location BEFORE INSERT ON stock_movements FOR EACH ROW EXECUTE FUNCTION trg_set_default_location_id();
CREATE TRIGGER trg_sales_default_location BEFORE INSERT ON sales FOR EACH ROW EXECUTE FUNCTION trg_set_default_location_id();
CREATE TRIGGER trg_returns_default_location BEFORE INSERT ON returns FOR EACH ROW EXECUTE FUNCTION trg_set_default_processed_location_id();

