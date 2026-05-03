CREATE SCHEMA IF NOT EXISTS vendor;

CREATE TABLE vendor.vendor_spend (
    id UUID PRIMARY KEY,
    org_id UUID NOT NULL,
    vendor_id UUID NOT NULL,
    source_id UUID NOT NULL,
    source_type VARCHAR(255) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    spend_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);
