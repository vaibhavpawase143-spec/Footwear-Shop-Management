-- ====================================================================
-- Phase 24: Catalog Enhancements, Category Unique Names, and Complete Footwear Size Conversions
-- ISS-CAT-01, ISS-CAT-07
-- ====================================================================

-- 1. Ensure category name is unique per tenant (case-insensitive)
CREATE UNIQUE INDEX IF NOT EXISTS uk_categories_tenant_name_lower 
    ON categories(tenant_id, LOWER(name));

-- 2. Seed Complete Reference Size Conversion Matrix for Adult Footwear (EU 36 - 46)
-- System IDs: 1 = EU, 2 = UK, 3 = US_MENS, 4 = US_WOMENS, 5 = CM

-- Helper DO block to insert standard adult footwear size conversions safely
DO $$
DECLARE
    r RECORD;
    v_eu_id BIGINT;
    v_uk_id BIGINT;
    v_usm_id BIGINT;
    v_usw_id BIGINT;
    v_cm_id BIGINT;
BEGIN
    FOR r IN (
        SELECT '36' AS eu, '3.5' AS uk, '4.0' AS usm, '5.5' AS usw, '22.5' AS cm UNION ALL
        SELECT '37', '4.5', '5.0', '6.5', '23.5' UNION ALL
        SELECT '38', '5.5', '6.0', '7.5', '24.0' UNION ALL
        SELECT '39', '6.5', '7.0', '8.5', '24.5' UNION ALL
        SELECT '40', '7.0', '7.5', '9.0', '25.0' UNION ALL
        SELECT '41', '7.5', '8.0', '9.5', '25.5' UNION ALL
        SELECT '42', '7.5', '8.5', '10.0', '26.5' UNION ALL
        SELECT '43', '8.5', '9.0', '10.5', '27.0' UNION ALL
        SELECT '44', '9.5', '10.0', '11.5', '28.0' UNION ALL
        SELECT '45', '10.5', '11.0', '12.5', '28.0' UNION ALL
        SELECT '46', '11.5', '12.0', '13.5', '29.0'
    ) LOOP
        -- Lookup size IDs
        SELECT id INTO v_eu_id FROM footwear_sizes WHERE system_id = 1 AND size_value = r.eu LIMIT 1;
        SELECT id INTO v_uk_id FROM footwear_sizes WHERE system_id = 2 AND size_value = r.uk LIMIT 1;
        SELECT id INTO v_usm_id FROM footwear_sizes WHERE system_id = 3 AND size_value = r.usm LIMIT 1;
        SELECT id INTO v_usw_id FROM footwear_sizes WHERE system_id = 4 AND size_value = r.usw LIMIT 1;
        SELECT id INTO v_cm_id FROM footwear_sizes WHERE system_id = 5 AND size_value = r.cm LIMIT 1;

        -- Insert EU -> UK
        IF v_eu_id IS NOT NULL AND v_uk_id IS NOT NULL THEN
            INSERT INTO size_conversions (from_size_id, to_size_id, notes)
            VALUES (v_eu_id, v_uk_id, 'Standard EU ' || r.eu || ' to UK ' || r.uk)
            ON CONFLICT (from_size_id, to_size_id) DO NOTHING;
        END IF;

        -- Insert EU -> US_MENS
        IF v_eu_id IS NOT NULL AND v_usm_id IS NOT NULL THEN
            INSERT INTO size_conversions (from_size_id, to_size_id, notes)
            VALUES (v_eu_id, v_usm_id, 'Standard EU ' || r.eu || ' to US Men ' || r.usm)
            ON CONFLICT (from_size_id, to_size_id) DO NOTHING;
        END IF;

        -- Insert EU -> US_WOMENS
        IF v_eu_id IS NOT NULL AND v_usw_id IS NOT NULL THEN
            INSERT INTO size_conversions (from_size_id, to_size_id, notes)
            VALUES (v_eu_id, v_usw_id, 'Standard EU ' || r.eu || ' to US Women ' || r.usw)
            ON CONFLICT (from_size_id, to_size_id) DO NOTHING;
        END IF;

        -- Insert EU -> CM
        IF v_eu_id IS NOT NULL AND v_cm_id IS NOT NULL THEN
            INSERT INTO size_conversions (from_size_id, to_size_id, notes)
            VALUES (v_eu_id, v_cm_id, 'Standard EU ' || r.eu || ' to CM ' || r.cm)
            ON CONFLICT (from_size_id, to_size_id) DO NOTHING;
        END IF;
    END LOOP;
END $$;

