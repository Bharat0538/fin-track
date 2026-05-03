CREATE SCHEMA IF NOT EXISTS subscription;

CREATE TABLE subscription.subscription_expenses (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    org_id UUID,
    source_id UUID NOT NULL,
    merchant VARCHAR(255) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    currency VARCHAR(10),
    expense_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);
