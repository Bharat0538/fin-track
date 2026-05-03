-- 1. Create schemas for all modules
CREATE SCHEMA IF NOT EXISTS auth;
CREATE SCHEMA IF NOT EXISTS expense;
CREATE SCHEMA IF NOT EXISTS invoice;
CREATE SCHEMA IF NOT EXISTS budget;
CREATE SCHEMA IF NOT EXISTS cashflow;
CREATE SCHEMA IF NOT EXISTS vendor;
CREATE SCHEMA IF NOT EXISTS personal;
CREATE SCHEMA IF NOT EXISTS subscription;
CREATE SCHEMA IF NOT EXISTS savings;
CREATE SCHEMA IF NOT EXISTS split;
CREATE SCHEMA IF NOT EXISTS tax;
CREATE SCHEMA IF NOT EXISTS notification;


-- 2. Auth Schema
CREATE TABLE auth.organizations (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug            VARCHAR(100) UNIQUE NOT NULL,
    industry        VARCHAR(100),
    billing_email   VARCHAR(255) NOT NULL,
    subscription_tier VARCHAR(20) DEFAULT 'FREE',
    max_users       INT DEFAULT 5,
    is_active       BOOLEAN DEFAULT TRUE,
    settings        JSONB DEFAULT '{}',
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE auth.users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID REFERENCES auth.organizations(id) ON DELETE SET NULL,
    email           VARCHAR(255) UNIQUE NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    first_name      VARCHAR(100) NOT NULL,
    last_name       VARCHAR(100) NOT NULL,
    phone           VARCHAR(20),
    avatar_url      VARCHAR(500),
    user_type       VARCHAR(20) NOT NULL DEFAULT 'INDIVIDUAL',
    is_active       BOOLEAN DEFAULT TRUE,
    is_email_verified BOOLEAN DEFAULT FALSE,
    last_login_at   TIMESTAMPTZ,
    timezone        VARCHAR(50) DEFAULT 'UTC',
    currency        VARCHAR(3) DEFAULT 'USD',
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE auth.roles (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(50) UNIQUE NOT NULL,
    description     TEXT,
    permissions     JSONB DEFAULT '[]'
);

CREATE TABLE auth.user_roles (
    user_id         UUID REFERENCES auth.users(id) ON DELETE CASCADE,
    role_id         UUID REFERENCES auth.roles(id) ON DELETE CASCADE,
    org_id          UUID REFERENCES auth.organizations(id) ON DELETE CASCADE,
    assigned_at     TIMESTAMPTZ DEFAULT NOW(),
    assigned_by     UUID REFERENCES auth.users(id),
    PRIMARY KEY (user_id, role_id, org_id)
);

CREATE TABLE auth.refresh_tokens (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(255) UNIQUE NOT NULL,
    device_info     VARCHAR(255),
    ip_address      INET,
    expires_at      TIMESTAMPTZ NOT NULL,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_users_email ON auth.users(email);
CREATE INDEX idx_users_org_id ON auth.users(org_id);
CREATE INDEX idx_refresh_tokens_user_id ON auth.refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_token_hash ON auth.refresh_tokens(token_hash);

CREATE TABLE auth.password_reset_tokens (
    id              BIGSERIAL PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    token           VARCHAR(255) UNIQUE NOT NULL,
    expiry_date     TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_password_reset_tokens_token ON auth.password_reset_tokens(token);


-- 3. Expense Schema
CREATE TABLE expense.expense_policies (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    max_amount      DECIMAL(15,2),
    allowed_categories JSONB DEFAULT '[]',
    requires_receipt_above DECIMAL(15,2) DEFAULT 25.00,
    auto_approve_below DECIMAL(15,2) DEFAULT 10.00,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE expense.expenses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID,
    user_id         UUID NOT NULL,
    policy_id       UUID REFERENCES expense.expense_policies(id),
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) NOT NULL DEFAULT 'USD',
    category        VARCHAR(100) NOT NULL,
    sub_category    VARCHAR(100),
    merchant        VARCHAR(255),
    description     TEXT,
    expense_date    DATE NOT NULL,
    receipt_url     VARCHAR(500),
    receipt_ocr_data JSONB,
    status          VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    reimbursable    BOOLEAN DEFAULT TRUE,
    project_code    VARCHAR(100),
    cost_center     VARCHAR(100),
    tags            JSONB DEFAULT '[]',
    metadata        JSONB DEFAULT '{}',
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE expense.approval_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id      UUID NOT NULL REFERENCES expense.expenses(id),
    approver_id     UUID NOT NULL,
    submitter_id    UUID NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    comments        TEXT,
    decided_at      TIMESTAMPTZ,
    escalated_at    TIMESTAMPTZ,
    escalated_to    UUID,
    sequence_order  INT DEFAULT 1,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE expense.expense_audit_log (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id      UUID NOT NULL,
    actor_id        UUID NOT NULL,
    action          VARCHAR(50) NOT NULL,
    old_values      JSONB,
    new_values      JSONB,
    ip_address      INET,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_expenses_user_id ON expense.expenses(user_id);
CREATE INDEX idx_expenses_org_id ON expense.expenses(org_id);
CREATE INDEX idx_expenses_status ON expense.expenses(status);
CREATE INDEX idx_expenses_date ON expense.expenses(expense_date);
CREATE INDEX idx_expenses_category ON expense.expenses(category);
CREATE INDEX idx_approval_approver ON expense.approval_requests(approver_id, status);


-- 4. Invoice Schema
CREATE TABLE invoice.vendors (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    email           VARCHAR(255),
    phone           VARCHAR(20),
    address         JSONB,
    tax_id          VARCHAR(50),
    payment_terms   INT DEFAULT 30,
    bank_details    JSONB,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE invoice.purchase_orders (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    vendor_id       UUID REFERENCES invoice.vendors(id),
    po_number       VARCHAR(100) UNIQUE NOT NULL,
    total_amount    DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(30) DEFAULT 'OPEN',
    issue_date      DATE NOT NULL,
    expiry_date     DATE,
    description     TEXT,
    line_items      JSONB NOT NULL,
    created_by      UUID NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE invoice.invoices (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    vendor_id       UUID REFERENCES invoice.vendors(id),
    po_id           UUID REFERENCES invoice.purchase_orders(id),
    invoice_number  VARCHAR(100) NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    tax_amount      DECIMAL(15,2) DEFAULT 0,
    total_amount    DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(30) DEFAULT 'RECEIVED',
    invoice_date    DATE NOT NULL,
    due_date        DATE,
    paid_date       DATE,
    document_url    VARCHAR(500),
    ocr_extracted   JSONB,
    ocr_confidence  DECIMAL(5,2),
    line_items      JSONB,
    notes           TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(org_id, invoice_number)
);

CREATE INDEX idx_invoices_org_id ON invoice.invoices(org_id);
CREATE INDEX idx_invoices_vendor_id ON invoice.invoices(vendor_id);
CREATE INDEX idx_invoices_status ON invoice.invoices(status);
CREATE INDEX idx_invoices_due_date ON invoice.invoices(due_date);
CREATE INDEX idx_po_org_id ON invoice.purchase_orders(org_id);


-- 5. Budget Schema
CREATE TABLE budget.budgets (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID,
    user_id         UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    period_type     VARCHAR(20) NOT NULL,
    start_date      DATE NOT NULL,
    end_date        DATE NOT NULL,
    total_amount    DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(20) DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE budget.budget_line_items (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id       UUID NOT NULL REFERENCES budget.budgets(id) ON DELETE CASCADE,
    category        VARCHAR(100) NOT NULL,
    planned_amount  DECIMAL(15,2) NOT NULL,
    actual_amount   DECIMAL(15,2) DEFAULT 0,
    variance        DECIMAL(15,2) GENERATED ALWAYS AS (actual_amount - planned_amount) STORED,
    variance_pct    DECIMAL(8,4) GENERATED ALWAYS AS (
                        CASE WHEN planned_amount = 0 THEN 0
                        ELSE ((actual_amount - planned_amount) / planned_amount) * 100 END
                    ) STORED,
    alert_threshold_pct DECIMAL(5,2) DEFAULT 80.0,
    notes           TEXT
);

CREATE TABLE budget.budget_snapshots (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id       UUID NOT NULL REFERENCES budget.budgets(id),
    snapshot_date   DATE NOT NULL,
    total_spent     DECIMAL(15,2) NOT NULL,
    by_category     JSONB NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(budget_id, snapshot_date)
);

CREATE INDEX idx_budget_user_id ON budget.budgets(user_id);
CREATE INDEX idx_budget_org_id ON budget.budgets(org_id);
CREATE INDEX idx_budget_line_budget_id ON budget.budget_line_items(budget_id);


-- 6. Personal Schema
CREATE TABLE personal.bank_accounts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    account_name    VARCHAR(255) NOT NULL,
    institution     VARCHAR(255),
    account_type    VARCHAR(30) NOT NULL,
    account_number_masked VARCHAR(10),
    currency        VARCHAR(3) DEFAULT 'USD',
    current_balance DECIMAL(15,2),
    balance_as_of   TIMESTAMPTZ,
    is_active       BOOLEAN DEFAULT TRUE,
    color           VARCHAR(7),
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE personal.categories (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID,
    name            VARCHAR(100) NOT NULL,
    parent_id       UUID REFERENCES personal.categories(id),
    icon            VARCHAR(50),
    color           VARCHAR(7),
    type            VARCHAR(20) NOT NULL,
    is_system       BOOLEAN DEFAULT FALSE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE personal.transactions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    account_id      UUID REFERENCES personal.bank_accounts(id),
    category_id     UUID REFERENCES personal.categories(id),
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    type            VARCHAR(20) NOT NULL,
    merchant        VARCHAR(255),
    description     TEXT,
    notes           TEXT,
    transaction_date DATE NOT NULL,
    is_recurring    BOOLEAN DEFAULT FALSE,
    receipt_url     VARCHAR(500),
    tags            VARCHAR(100)[],
    is_excluded_from_budget BOOLEAN DEFAULT FALSE,
    external_ref    VARCHAR(255),
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_txn_user_id ON personal.transactions(user_id);
CREATE INDEX idx_txn_date ON personal.transactions(transaction_date);
CREATE INDEX idx_txn_category ON personal.transactions(category_id);
CREATE INDEX idx_txn_account ON personal.transactions(account_id);


-- 7. Savings Schema
CREATE TABLE savings.savings_goals (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    target_amount   DECIMAL(15,2) NOT NULL,
    current_amount  DECIMAL(15,2) DEFAULT 0,
    target_date     DATE,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(20) DEFAULT 'ACTIVE',
    icon            VARCHAR(50),
    color           VARCHAR(7),
    monthly_target  DECIMAL(15,2),
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE savings.contributions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    goal_id         UUID NOT NULL REFERENCES savings.savings_goals(id) ON DELETE CASCADE,
    amount          DECIMAL(15,2) NOT NULL,
    notes           TEXT,
    contribution_date DATE NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_goals_user_id ON savings.savings_goals(user_id);


-- 8. Split Schema
CREATE TABLE split.groups (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    created_by      UUID NOT NULL,
    invite_code     VARCHAR(20) UNIQUE,
    currency        VARCHAR(3) DEFAULT 'USD',
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE split.group_members (
    group_id        UUID REFERENCES split.groups(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL,
    nickname        VARCHAR(100),
    joined_at       TIMESTAMPTZ DEFAULT NOW(),
    is_active       BOOLEAN DEFAULT TRUE,
    PRIMARY KEY(group_id, user_id)
);

CREATE TABLE split.split_expenses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id        UUID NOT NULL REFERENCES split.groups(id),
    paid_by         UUID NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    description     VARCHAR(500) NOT NULL,
    expense_date    DATE NOT NULL,
    split_type      VARCHAR(20) DEFAULT 'EQUAL',
    receipt_url     VARCHAR(500),
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE split.expense_shares (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id      UUID NOT NULL REFERENCES split.split_expenses(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL,
    amount_owed     DECIMAL(15,2) NOT NULL,
    is_settled      BOOLEAN DEFAULT FALSE,
    settled_at      TIMESTAMPTZ
);

CREATE TABLE split.settlements (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id        UUID REFERENCES split.groups(id),
    from_user       UUID NOT NULL,
    to_user         UUID NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    notes           TEXT,
    settled_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_split_group ON split.split_expenses(group_id);
CREATE INDEX idx_shares_expense ON split.expense_shares(expense_id);
CREATE INDEX idx_shares_user ON split.expense_shares(user_id, is_settled);


-- 9. Tax Schema
CREATE TABLE tax.tax_years (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    org_id          UUID,
    year            INT NOT NULL,
    country         VARCHAR(3) DEFAULT 'US',
    filing_status   VARCHAR(30),
    status          VARCHAR(20) DEFAULT 'IN_PROGRESS',
    notes           TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(user_id, year)
);

CREATE TABLE tax.deductions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tax_year_id     UUID NOT NULL REFERENCES tax.tax_years(id),
    user_id         UUID NOT NULL,
    category        VARCHAR(100) NOT NULL,
    sub_category    VARCHAR(100),
    amount          DECIMAL(15,2) NOT NULL,
    description     TEXT,
    document_url    VARCHAR(500),
    deduction_date  DATE NOT NULL,
    is_verified     BOOLEAN DEFAULT FALSE,
    source_txn_id   UUID,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_deductions_tax_year ON tax.deductions(tax_year_id);
CREATE INDEX idx_deductions_user ON tax.deductions(user_id);


-- 10. Subscription Schema
CREATE TABLE subscription.subscriptions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    provider        VARCHAR(255),
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    billing_cycle   VARCHAR(20) NOT NULL,
    next_billing_date DATE,
    category        VARCHAR(100),
    status          VARCHAR(20) DEFAULT 'ACTIVE',
    auto_detected   BOOLEAN DEFAULT FALSE,
    detection_confidence DECIMAL(5,2),
    source_txn_ids  UUID[],
    notes           TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_sub_user_id ON subscription.subscriptions(user_id);
CREATE INDEX idx_sub_next_billing ON subscription.subscriptions(next_billing_date, status);
