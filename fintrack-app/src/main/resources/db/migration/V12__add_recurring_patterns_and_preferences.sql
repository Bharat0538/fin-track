-- -----------------------------------------------------------------------------
-- Phase 4: Advanced Features Database Migration
-- Contains tables for Recurring spend detection, Notification preferences,
-- and Budget daily drift actuals.
-- -----------------------------------------------------------------------------

-- 1. Recurring Spend Detection (fintrack-personal)
CREATE TABLE IF NOT EXISTS personal.recurring_patterns (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    merchant        VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    average_amount  DECIMAL(15,2) NOT NULL,
    amount_variance DECIMAL(15,2) DEFAULT 0,
    frequency       VARCHAR(20) NOT NULL,
    last_seen_date  DATE NOT NULL,
    next_expected_date DATE,
    occurrence_count INT DEFAULT 1,
    confidence      DECIMAL(5,2) NOT NULL,
    linked_subscription_id UUID,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_recurring_user ON personal.recurring_patterns(user_id, is_active);
CREATE INDEX IF NOT EXISTS idx_recurring_merchant ON personal.recurring_patterns(user_id, normalized_name);

-- 2. Link recurring_patterns to subscriptions.subscriptions
ALTER TABLE subscription.subscriptions
  ADD COLUMN IF NOT EXISTS source_pattern_id UUID REFERENCES personal.recurring_patterns(id),
  ADD COLUMN IF NOT EXISTS converted_from_detection BOOLEAN DEFAULT FALSE;

-- 3. Budget Drift (fintrack-budget)
-- budget.budget_daily_actuals is used to track the cumulative spend day by day
CREATE TABLE IF NOT EXISTS budget.budget_daily_actuals (
    budget_id       UUID NOT NULL REFERENCES budget.budgets(id) ON DELETE CASCADE,
    date            DATE NOT NULL,
    category        VARCHAR(100) NOT NULL,
    cumulative_actual DECIMAL(15,2) NOT NULL,
    running_planned   DECIMAL(15,2) NOT NULL,
    PRIMARY KEY(budget_id, date, category)
);

-- 4. Notification Preferences (fintrack-notification)
CREATE SCHEMA IF NOT EXISTS notification;

CREATE TABLE IF NOT EXISTS notification.user_preferences (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL UNIQUE,
    budget_alert_email      BOOLEAN DEFAULT TRUE,
    budget_alert_push       BOOLEAN DEFAULT TRUE,
    expense_approval_email  BOOLEAN DEFAULT TRUE,
    expense_approval_push   BOOLEAN DEFAULT TRUE,
    invoice_due_email       BOOLEAN DEFAULT TRUE,
    subscription_alert_push BOOLEAN DEFAULT TRUE,
    recurring_detected_push BOOLEAN DEFAULT TRUE,
    digest_frequency        VARCHAR(20) DEFAULT 'WEEKLY',
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);
