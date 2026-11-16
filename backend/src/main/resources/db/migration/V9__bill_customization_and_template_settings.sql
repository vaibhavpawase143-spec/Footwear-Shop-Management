-- ====================================================================
-- Phase 9: Bill Customization & Print Template Settings
-- Multi-tenant footwear invoice customization, store branding,
-- dynamic layout options, field visibility toggles, and snapshot preservation.
-- ====================================================================

-- 1. Create bill_customizations table
CREATE TABLE IF NOT EXISTS bill_customizations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    template_name VARCHAR(100) NOT NULL DEFAULT 'Default Footwear Template',
    logo_url TEXT,
    logo_position VARCHAR(20) NOT NULL DEFAULT 'CENTER',
    logo_size VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    primary_color VARCHAR(20) NOT NULL DEFAULT '#4F46E5',
    font_style VARCHAR(30) NOT NULL DEFAULT 'MODERN',
    font_size VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    text_alignment VARCHAR(20) NOT NULL DEFAULT 'CENTER',
    header_message TEXT,
    footer_message TEXT,
    thank_you_message TEXT DEFAULT 'आमच्या दुकानाला भेट दिल्याबद्दल धन्यवाद! परत या! / Thank you for shopping with us! Visit again!',
    return_policy_text TEXT DEFAULT 'वस्तू बदलून मिळण्याची मुदत ७ दिवस राहील. मूळ पावती व बॉक्स आवश्यक. / Goods once sold can be exchanged within 7 days with original bill and box.',
    show_brand BOOLEAN NOT NULL DEFAULT TRUE,
    show_article_number BOOLEAN NOT NULL DEFAULT TRUE,
    show_sku BOOLEAN NOT NULL DEFAULT TRUE,
    show_size BOOLEAN NOT NULL DEFAULT TRUE,
    show_color BOOLEAN NOT NULL DEFAULT TRUE,
    show_customer_details BOOLEAN NOT NULL DEFAULT TRUE,
    show_tax_breakdown BOOLEAN NOT NULL DEFAULT TRUE,
    show_mrp BOOLEAN NOT NULL DEFAULT TRUE,
    show_discount BOOLEAN NOT NULL DEFAULT TRUE,
    show_return_policy BOOLEAN NOT NULL DEFAULT TRUE,
    qr_position VARCHAR(20) NOT NULL DEFAULT 'TOP_RIGHT',
    qr_size VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    qr_custom_text VARCHAR(255) DEFAULT 'डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill',
    default_paper_size VARCHAR(20) NOT NULL DEFAULT '80MM',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_bill_customization_tenant UNIQUE (tenant_id),
    CONSTRAINT chk_logo_position CHECK (logo_position IN ('LEFT', 'CENTER', 'RIGHT')),
    CONSTRAINT chk_logo_size CHECK (logo_size IN ('SMALL', 'MEDIUM', 'LARGE')),
    CONSTRAINT chk_font_style CHECK (font_style IN ('MODERN', 'CLASSIC', 'MONOSPACE')),
    CONSTRAINT chk_font_size CHECK (font_size IN ('SMALL', 'MEDIUM', 'LARGE')),
    CONSTRAINT chk_text_alignment CHECK (text_alignment IN ('LEFT', 'CENTER')),
    CONSTRAINT chk_qr_position CHECK (qr_position IN ('TOP_RIGHT', 'BOTTOM_CENTER', 'BOTTOM_LEFT', 'BOTTOM_RIGHT')),
    CONSTRAINT chk_qr_size CHECK (qr_size IN ('SMALL', 'MEDIUM', 'LARGE')),
    CONSTRAINT chk_paper_size CHECK (default_paper_size IN ('58MM', '80MM', 'A4'))
);

CREATE INDEX IF NOT EXISTS idx_bill_customization_tenant ON bill_customizations(tenant_id);

-- 2. Add template_snapshot to sales table to preserve historical invoice appearance
ALTER TABLE sales ADD COLUMN IF NOT EXISTS template_snapshot TEXT;

