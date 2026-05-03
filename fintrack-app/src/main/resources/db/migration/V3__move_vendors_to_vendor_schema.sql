-- V3: Move vendors from invoice schema to vendor schema
ALTER TABLE invoice.vendors SET SCHEMA vendor;

-- Update indices for the new schema (Postgres handles table-level indices automatically, but naming might be specific)
-- Check if we need to explicitly rename or recreate FKs if they reference invoice.vendors
-- PurchaseOrder and Invoice reference vendor_id. Since the ID doesn't change and the table is just moved, FKs should remain valid.
