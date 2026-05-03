-- Analytics Schema and Views (Read-Only)
-- These views aggregate data across modules for the dashboards and analytics endpoints.

CREATE SCHEMA IF NOT EXISTS analytics;

-- 1. Monthly expense and income summary by user (Personal Finance)
CREATE OR REPLACE VIEW analytics.user_monthly_summary AS
SELECT
    t.user_id,
    DATE_TRUNC('month', t.transaction_date) AS month_date,
    SUM(CASE WHEN t.type = 'INCOME' THEN t.amount ELSE 0 END) AS total_income,
    SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount ELSE 0 END) AS total_expense,
    SUM(CASE WHEN t.type = 'INCOME' THEN t.amount
             WHEN t.type = 'EXPENSE' THEN -t.amount ELSE 0 END) AS net_cashflow,
    COUNT(CASE WHEN t.type = 'EXPENSE' THEN 1 END) AS expense_count
FROM personal.transactions t
GROUP BY t.user_id, DATE_TRUNC('month', t.transaction_date);

-- 2. Monthly expense trends broken down by category (Personal Finance)
CREATE OR REPLACE VIEW analytics.monthly_expense_trend AS
SELECT
    t.user_id,
    DATE_TRUNC('month', t.transaction_date) AS month_date,
    c.name AS category_name,
    c.id AS category_id,
    c.color AS category_color,
    c.icon AS category_icon,
    SUM(t.amount) AS total_amount,
    COUNT(*) AS transaction_count
FROM personal.transactions t
JOIN category.categories c ON c.id = t.category_id
WHERE t.type = 'EXPENSE'
  AND NOT t.is_excluded_from_budget
GROUP BY t.user_id, DATE_TRUNC('month', t.transaction_date), c.id, c.name, c.color, c.icon;

-- 3. Top merchants by spend frequency and amount (Personal Finance)
CREATE OR REPLACE VIEW analytics.top_merchants AS
SELECT
    user_id,
    merchant,
    COUNT(*) AS frequency,
    SUM(amount) AS total_spent,
    AVG(amount) AS avg_amount,
    MAX(transaction_date) AS last_seen
FROM personal.transactions
WHERE type = 'EXPENSE'
  AND merchant IS NOT NULL
GROUP BY user_id, merchant;

-- 4. Budget health summary (Cross-module: personal/org vs budget)
CREATE OR REPLACE VIEW analytics.budget_health AS
SELECT
    b.id AS budget_id,
    b.user_id,
    b.org_id,
    b.name,
    b.start_date,
    b.end_date,
    COALESCE(SUM(li.planned_amount), 0) AS total_planned,
    COALESCE(SUM(li.actual_amount), 0) AS total_actual,
    CASE
        WHEN COALESCE(SUM(li.planned_amount), 0) = 0 THEN 0
        ELSE ROUND((SUM(li.actual_amount) / SUM(li.planned_amount)) * 100, 2)
    END AS utilization_pct,
    CASE
        WHEN COALESCE(SUM(li.planned_amount), 0) = 0 THEN 'ON_TRACK'
        WHEN SUM(li.actual_amount) > SUM(li.planned_amount) THEN 'OVER_BUDGET'
        WHEN (SUM(li.actual_amount) / SUM(li.planned_amount)) >= 0.8 THEN 'NEAR_LIMIT'
        ELSE 'ON_TRACK'
    END AS health_status
FROM budget.budgets b
LEFT JOIN budget.budget_line_items li ON li.budget_id = b.id
WHERE b.status = 'ACTIVE'
GROUP BY b.id, b.user_id, b.org_id, b.name, b.start_date, b.end_date;

-- 5. Organization Expense Summary by Category (Corporate)
CREATE OR REPLACE VIEW analytics.org_expense_summary AS
SELECT
    e.org_id,
    e.category_id,
    c.name AS category_name,
    c.color AS category_color,
    c.icon AS category_icon,
    DATE_TRUNC('month', e.expense_date) AS month_date,
    SUM(e.amount) AS total_amount,
    COUNT(*) AS expense_count,
    AVG(e.amount) AS avg_amount
FROM expense.expenses e
LEFT JOIN category.categories c ON c.id = e.category_id
WHERE e.status IN ('APPROVED', 'REIMBURSED')
GROUP BY e.org_id, e.category_id, c.name, c.color, c.icon, DATE_TRUNC('month', e.expense_date);
