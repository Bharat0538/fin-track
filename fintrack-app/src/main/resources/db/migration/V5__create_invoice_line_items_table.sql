CREATE TABLE IF NOT EXISTS invoice.invoice_line_items (
    id UUID PRIMARY KEY,
    invoice_id UUID NOT NULL,
    description VARCHAR(255) NOT NULL,
    quantity DECIMAL(19, 2) NOT NULL,
    unit_price DECIMAL(19, 2) NOT NULL,
    total_price DECIMAL(19, 2) NOT NULL,
    CONSTRAINT fk_invoice_line_item_invoice FOREIGN KEY (invoice_id) REFERENCES invoice.invoices (id) ON DELETE CASCADE
);

-- Drop the jsonb column as we have moved to the new table
ALTER TABLE invoice.invoices DROP COLUMN line_items;
