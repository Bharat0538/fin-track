# FinTrack — Gap Analysis, Improvement Roadmap & Extended System Design
### Based on Codex Analysis + Original System Design Review

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Gap Analysis — Current State vs Target State](#2-gap-analysis)
3. [Phased Roadmap](#3-phased-roadmap)
4. [Phase 1 — Critical Fixes](#4-phase-1--critical-fixes)
5. [Phase 2 — Analytics & Intelligence](#5-phase-2--analytics--intelligence)
6. [Phase 3 — Governance & Data Quality](#6-phase-3--governance--data-quality)
7. [Phase 4 — Advanced Features](#7-phase-4--advanced-features)
8. [New Database Schemas](#8-new-database-schemas)
9. [New & Updated OpenAPI Specs](#9-new--updated-openapi-specs)
10. [Event Payload Improvements](#10-event-payload-improvements)
11. [Individual (INDIVIDUAL) Flow Improvements](#11-individual-flow-improvements)
12. [Organization Flow Improvements](#12-organization-flow-improvements)
13. [Architecture Improvements](#13-architecture-improvements)

---

## 1. Executive Summary

The Codex analysis identified that FinTrack has a **working skeleton but a hollow core** — UI actions exist but don't wire to backend, budgets don't reflect real spending, and the two user types (INDIVIDUAL vs ORGANIZATION) receive identical experiences despite needing fundamentally different product surfaces.

The gaps fall into four severity tiers:

| Tier | Count | Description |
|------|-------|-------------|
| **P0 — Broken** | 5 | System behaves incorrectly, data is wrong or stale |
| **P1 — Incomplete** | 7 | Feature exists but cannot complete a user workflow |
| **P2 — Missing** | 9 | Feature is needed but not started |
| **P3 — Enhancement** | 6 | Works but could be significantly better |

---

## 2. Gap Analysis

### 2.1 Complete Gap Register

| ID | Area | Gap | Severity | Codex Source |
|----|------|-----|----------|--------------|
| G-01 | Budget | Actual spend never auto-updates from transactions | P0 | §2.4 |
| G-02 | Budget | Transaction events missing category/date in payload | P0 | §2.4 |
| G-03 | Budget | Expense approval uses `LocalDate.now()` not expense date | P0 | §2.4 |
| G-04 | Budget | Transaction deletion does not reverse budget consumption | P0 | §2.4 |
| G-05 | Category | Expenses use free-text categories — no canonical taxonomy | P0 | §4.3 |
| G-06 | Auth | `accountType` not explicitly modeled in signup/auth flow | P1 | §1.3 |
| G-07 | Navigation | Same nav shown to INDIVIDUAL and ORGANIZATION users | P1 | §3.1 |
| G-08 | Dashboard | Static placeholder metrics, not real data | P1 | §3.2 |
| G-09 | Budget | No edit or delete capability post-creation | P1 | §2.2 |
| G-10 | Budget | No health status (On Track / Near Limit / Over Budget) | P1 | §2.3 |
| G-11 | Personal | Transaction form submits no category — budget never tracks | P1 | §2.5 |
| G-12 | Budget | Manual actual-amount editing is the only update path | P1 | §4.4 |
| G-13 | Analytics | No expense analytics endpoints (category, trend, merchant) | P2 | §7.1 |
| G-14 | Analytics | No budget health report endpoint | P2 | §7.1 |
| G-15 | Analytics | No subscription recurring summary endpoint | P2 | §7.1 |
| G-16 | Recurring | No recurring spend detection for transactions/expenses | P2 | §6.2 |
| G-17 | Budget | No budget ownership model (PERSONAL/TEAM/DEPT/ORG) | P2 | §4.2 |
| G-18 | Category | No shared canonical category system across modules | P2 | §4.1 |
| G-19 | Reporting | No chart-ready aggregation endpoints for frontend | P2 | §6.4 |
| G-20 | Invoice | Invoice payment endpoint references nonexistent route | P2 | §1.2 |
| G-21 | Subscription | Response contract mismatch (list vs paginated) | P2 | §1.2 |
| G-22 | Analytics | No top-merchant/vendor intelligence | P3 | §6.3 |
| G-23 | Analytics | No spend trend line (actual vs planned) | P3 | §6.4 |
| G-24 | Recurring | No conversion from detected recurring → tracked subscription | P3 | §6.2 |
| G-25 | Budget | No budget drift visualization data | P3 | §6.4 |
| G-26 | Org | No department-level budget ownership | P3 | §4.2 |
| G-27 | Events | Events too thin — downstream consumers re-fetch unnecessarily | P3 | §7.2 |

---

### 2.2 Root Cause Summary

```
┌─────────────────────────────────────────────────────────┐
│              THREE SYSTEMIC ROOT CAUSES                 │
│                                                         │
│  1. EVENT PAYLOADS ARE THIN                             │
│     Events fire but don't carry enough context.         │
│     Budget listener can't update without re-fetching.   │
│     Fix: enrich every domain event with business data.  │
│                                                         │
│  2. NO CANONICAL CATEGORY SYSTEM                        │
│     Free-text categories in expenses break analytics,   │
│     budget attribution, and recurring detection.        │
│     Fix: introduce category master + expense mapping.   │
│                                                         │
│  3. PRODUCT SURFACE NOT DIFFERENTIATED BY USER TYPE     │
│     INDIVIDUAL and ORGANIZATION users see same screens. │
│     Metrics, navigation, and workflows must diverge.    │
│     Fix: accountType-aware routing + scoped dashboards. │
└─────────────────────────────────────────────────────────┘
```

---

## 3. Phased Roadmap

```
TIMELINE OVERVIEW
─────────────────────────────────────────────────────────────────────────
 PHASE 1   │ PHASE 2       │ PHASE 3              │ PHASE 4
 Week 1-2  │ Week 3-5      │ Week 6-8             │ Week 9-12
           │               │                      │
 Critical  │ Analytics     │ Governance &         │ Advanced
 Fixes     │ & Intelligence│ Data Quality         │ Features
           │               │                      │
 P0 bugs   │ Report APIs   │ Category master      │ Recurring detect
 Auth model│ Dashboard v2  │ Budget ownership     │ Dept budgets
 Budget    │ Spend trends  │ Event enrichment     │ Forecast ML
 event fix │ Top merchants │ Category mapping     │ Export/Reports
─────────────────────────────────────────────────────────────────────────
```

---

## 4. Phase 1 — Critical Fixes

### Fixes: G-01, G-02, G-03, G-04, G-06, G-07, G-08, G-09, G-10, G-11, G-12, G-20, G-21

---

### 4.1 Fix G-02 + G-03 + G-04: Enrich Transaction & Expense Events

#### Problem
`TransactionCreatedEvent` lacked `category`, `transactionDate`, and `isExcludedFromBudget`.
`ExpenseApprovedEvent` used `LocalDate.now()` instead of the actual expense date.
`TransactionDeletedEvent` carried no financial data — budget reversal was impossible.

#### Fix: Updated Event Classes

```java
// fintrack-common: TransactionCreatedEvent.java
public class TransactionCreatedEvent extends ApplicationEvent {
    private final UUID transactionId;
    private final UUID userId;
    private final UUID orgId;           // null for individuals
    private final UUID accountId;
    private final UUID categoryId;      // ← ADDED
    private final String categoryName;  // ← ADDED (denormalized for speed)
    private final BigDecimal amount;
    private final TransactionType type; // INCOME | EXPENSE | TRANSFER
    private final LocalDate transactionDate;  // ← ADDED (was missing)
    private final boolean excludedFromBudget; // ← ADDED
}

// fintrack-common: TransactionDeletedEvent.java
public class TransactionDeletedEvent extends ApplicationEvent {
    private final UUID transactionId;
    private final UUID userId;
    private final UUID orgId;
    private final UUID categoryId;      // ← ADDED
    private final String categoryName;  // ← ADDED
    private final BigDecimal amount;    // ← ADDED (needed for reversal)
    private final TransactionType type; // ← ADDED
    private final LocalDate transactionDate; // ← ADDED
}

// fintrack-common: ExpenseApprovedEvent.java
public class ExpenseApprovedEvent extends ApplicationEvent {
    private final UUID expenseId;
    private final UUID userId;
    private final UUID orgId;
    private final String category;
    private final BigDecimal amount;
    private final LocalDate expenseDate;   // ← FIX: was LocalDate.now()
    private final UUID approvedBy;
}
```

---

### 4.2 Fix G-01 + G-04: Budget Event Listener — Correct Logic

```java
// fintrack-budget: BudgetEventListener.java

@Component
@RequiredArgsConstructor
public class BudgetEventListener {

    private final BudgetLineItemRepository lineItemRepository;
    private final BudgetRepository budgetRepository;

    @EventListener
    @Transactional
    public void onTransactionCreated(TransactionCreatedEvent event) {
        if (event.isExcludedFromBudget()) return;
        if (event.getType() != TransactionType.EXPENSE) return;

        findActiveBudgetLineItem(event.getUserId(), event.getCategoryName(), event.getTransactionDate())
            .ifPresent(item -> {
                item.setActualAmount(item.getActualAmount().add(event.getAmount()));
                lineItemRepository.save(item);
                publishAlertIfNeeded(item);
            });
    }

    @EventListener
    @Transactional
    public void onTransactionDeleted(TransactionDeletedEvent event) {
        if (event.getType() != TransactionType.EXPENSE) return;

        findActiveBudgetLineItem(event.getUserId(), event.getCategoryName(), event.getTransactionDate())
            .ifPresent(item -> {
                // Clamp at zero — never go negative
                BigDecimal newActual = item.getActualAmount()
                    .subtract(event.getAmount())
                    .max(BigDecimal.ZERO);
                item.setActualAmount(newActual);
                lineItemRepository.save(item);
            });
    }

    @EventListener
    @Transactional
    public void onExpenseApproved(ExpenseApprovedEvent event) {
        findActiveBudgetLineItem(event.getUserId(), event.getCategory(), event.getExpenseDate())
            .ifPresent(item -> {
                item.setActualAmount(item.getActualAmount().add(event.getAmount()));
                lineItemRepository.save(item);
                publishAlertIfNeeded(item);
            });
    }

    private Optional<BudgetLineItem> findActiveBudgetLineItem(
            UUID userId, String categoryName, LocalDate date) {

        return budgetRepository
            .findActiveByUserAndDate(userId, date)          // date within budget period
            .stream()
            .flatMap(budget -> lineItemRepository
                .findByBudgetAndCategoryIgnoreCase(budget.getId(), categoryName)
                .stream())
            .findFirst();
    }

    private void publishAlertIfNeeded(BudgetLineItem item) {
        double utilization = item.getActualAmount()
            .divide(item.getPlannedAmount(), 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100))
            .doubleValue();

        if (utilization >= item.getAlertThresholdPct()) {
            eventPublisher.publishEvent(new BudgetAlertEvent(
                item.getBudget().getId(),
                item.getBudget().getUserId(),
                item.getCategory(),
                utilization
            ));
        }
    }
}
```

---

### 4.3 Fix G-06: Auth — Explicit AccountType Model

#### Updated RegisterRequest DTO

```java
public class RegisterRequest {
    @NotBlank
    @Email
    private String email;

    @NotBlank
    @Size(min = 8)
    private String password;

    @NotBlank
    private String firstName;

    @NotBlank
    private String lastName;

    private String phone;

    @NotNull
    private AccountType accountType;   // INDIVIDUAL | ORGANIZATION

    // Required only when accountType = ORGANIZATION
    private String orgName;
    private String industry;
    private String jobTitle;
}

public enum AccountType {
    INDIVIDUAL,
    ORGANIZATION
}
```

#### Updated AuthResponse DTO

```java
public class AuthResponse {
    private String accessToken;
    private String refreshToken;
    private long expiresIn;
    private String tokenType = "Bearer";
    private UserProfileResponse user;

    public static class UserProfileResponse {
        private UUID id;
        private String email;
        private String firstName;
        private String lastName;
        private AccountType accountType;   // ← ADDED — drives frontend routing
        private UUID orgId;
        private String orgName;
        private List<String> roles;
        private String currency;
        private String timezone;
    }
}
```

#### JWT Payload Addition

```json
{
  "sub": "user-uuid",
  "email": "user@example.com",
  "accountType": "INDIVIDUAL",
  "orgId": null,
  "roles": ["INDIVIDUAL"],
  "iat": 1700000000,
  "exp": 1700003600
}
```

---

## 5. Phase 2 — Analytics & Intelligence

### Fixes: G-13, G-14, G-15, G-19, G-22, G-23, G-25

---

### 5.1 New Analytics Module: `fintrack-analytics`

A new shared analytics module provides aggregated, chart-ready data for both INDIVIDUAL and ORGANIZATION surfaces. It reads from other modules' schemas via read-only queries (never writes cross-module).

```
fintrack-analytics/
└── src/main/java/
    ├── controller/
    │   ├── ExpenseAnalyticsController.java
    │   ├── BudgetAnalyticsController.java
    │   └── SubscriptionAnalyticsController.java
    ├── service/
    │   ├── ExpenseAnalyticsService.java
    │   ├── BudgetHealthService.java
    │   └── RecurringSpendService.java
    └── dto/
        ├── CategoryBreakdownResponse.java
        ├── MonthlyTrendResponse.java
        ├── BudgetHealthResponse.java
        └── TopMerchantResponse.java
```

---

### 5.2 New Analytics DB Views (Read-Only)

```sql
-- Analytics views — read across schemas safely
-- These live in an 'analytics' schema, owned by fintrack-analytics module

CREATE SCHEMA analytics;

-- Monthly expense trend by user
CREATE OR REPLACE VIEW analytics.monthly_expense_trend AS
SELECT
    t.user_id,
    DATE_TRUNC('month', t.transaction_date) AS month,
    c.name AS category,
    SUM(t.amount) AS total_amount,
    COUNT(*) AS transaction_count
FROM personal.transactions t
LEFT JOIN personal.categories c ON c.id = t.category_id
WHERE t.type = 'EXPENSE'
  AND NOT t.is_excluded_from_budget
GROUP BY t.user_id, DATE_TRUNC('month', t.transaction_date), c.name;

-- Top merchants by user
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

-- Budget health view
CREATE OR REPLACE VIEW analytics.budget_health AS
SELECT
    b.id AS budget_id,
    b.user_id,
    b.org_id,
    b.name,
    b.start_date,
    b.end_date,
    SUM(li.planned_amount) AS total_planned,
    SUM(li.actual_amount) AS total_actual,
    CASE
        WHEN SUM(li.planned_amount) = 0 THEN 0
        ELSE ROUND((SUM(li.actual_amount) / SUM(li.planned_amount)) * 100, 2)
    END AS utilization_pct,
    CASE
        WHEN SUM(li.actual_amount) > SUM(li.planned_amount) THEN 'OVER_BUDGET'
        WHEN (SUM(li.actual_amount) / NULLIF(SUM(li.planned_amount), 0)) >= 0.8 THEN 'NEAR_LIMIT'
        ELSE 'ON_TRACK'
    END AS health_status
FROM budget.budgets b
JOIN budget.budget_line_items li ON li.budget_id = b.id
WHERE b.status = 'ACTIVE'
GROUP BY b.id, b.user_id, b.org_id, b.name, b.start_date, b.end_date;

-- Org expense analytics view
CREATE OR REPLACE VIEW analytics.org_expense_summary AS
SELECT
    e.org_id,
    e.category,
    DATE_TRUNC('month', e.expense_date) AS month,
    SUM(e.amount) AS total_amount,
    COUNT(*) AS count,
    AVG(e.amount) AS avg_amount
FROM expense.expenses e
WHERE e.status IN ('APPROVED', 'REIMBURSED')
GROUP BY e.org_id, e.category, DATE_TRUNC('month', e.expense_date);
```

---

## 6. Phase 3 — Governance & Data Quality

### Fixes: G-05, G-17, G-18, G-27

---

### 6.1 Fix G-05 + G-18: Canonical Category System

This is the most impactful single fix. Both personal transactions and organization expenses need to reference a shared category taxonomy.

#### New Table: `category.categories` (shared schema)

```sql
CREATE SCHEMA category;

-- Master category taxonomy (system + user-defined)
CREATE TABLE category.categories (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id        UUID,                                  -- NULL = system/global
    owner_type      VARCHAR(20),                           -- NULL | USER | ORGANIZATION
    name            VARCHAR(100) NOT NULL,
    slug            VARCHAR(100) NOT NULL,                 -- normalized: 'food-dining'
    parent_id       UUID REFERENCES category.categories(id),
    type            VARCHAR(20) NOT NULL,                  -- INCOME | EXPENSE | TRANSFER
    icon            VARCHAR(50),
    color           VARCHAR(7),
    is_system       BOOLEAN DEFAULT FALSE,
    is_active       BOOLEAN DEFAULT TRUE,
    display_order   INT DEFAULT 0,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(owner_id, slug)
);

-- System category seed data
INSERT INTO category.categories (id, name, slug, type, icon, color, is_system) VALUES
  -- EXPENSE categories
  (gen_random_uuid(), 'Food & Dining',      'food-dining',      'EXPENSE', 'utensils',      '#FF6B6B', true),
  (gen_random_uuid(), 'Transportation',     'transportation',   'EXPENSE', 'car',           '#4ECDC4', true),
  (gen_random_uuid(), 'Housing',            'housing',          'EXPENSE', 'home',          '#45B7D1', true),
  (gen_random_uuid(), 'Healthcare',         'healthcare',       'EXPENSE', 'heart',         '#96CEB4', true),
  (gen_random_uuid(), 'Entertainment',      'entertainment',    'EXPENSE', 'tv',            '#FFEAA7', true),
  (gen_random_uuid(), 'Shopping',           'shopping',         'EXPENSE', 'shopping-bag',  '#DDA0DD', true),
  (gen_random_uuid(), 'Travel',             'travel',           'EXPENSE', 'plane',         '#98D8C8', true),
  (gen_random_uuid(), 'Education',          'education',        'EXPENSE', 'book',          '#F7DC6F', true),
  (gen_random_uuid(), 'Business',           'business',         'EXPENSE', 'briefcase',     '#85C1E9', true),
  (gen_random_uuid(), 'Utilities',          'utilities',        'EXPENSE', 'zap',           '#A9DFBF', true),
  (gen_random_uuid(), 'Subscriptions',      'subscriptions',    'EXPENSE', 'refresh-cw',    '#F8C471', true),
  (gen_random_uuid(), 'Office Supplies',    'office-supplies',  'EXPENSE', 'paperclip',     '#AED6F1', true),
  (gen_random_uuid(), 'Meals & Entertain',  'meals-entertain',  'EXPENSE', 'coffee',        '#F1948A', true),
  -- INCOME categories
  (gen_random_uuid(), 'Salary',             'salary',           'INCOME',  'dollar-sign',   '#82E0AA', true),
  (gen_random_uuid(), 'Freelance',          'freelance',        'INCOME',  'code',          '#76D7C4', true),
  (gen_random_uuid(), 'Investment',         'investment',       'INCOME',  'trending-up',   '#85C1E9', true),
  (gen_random_uuid(), 'Other Income',       'other-income',     'INCOME',  'plus-circle',   '#D2B4DE', true);

-- Category aliases (handle synonyms: 'Food' → 'food-dining')
CREATE TABLE category.category_aliases (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES category.categories(id),
    alias       VARCHAR(100) NOT NULL,
    alias_slug  VARCHAR(100) NOT NULL,
    created_at  TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(alias_slug)
);

INSERT INTO category.category_aliases (category_id, alias, alias_slug) VALUES
  ((SELECT id FROM category.categories WHERE slug='food-dining'), 'Food', 'food'),
  ((SELECT id FROM category.categories WHERE slug='food-dining'), 'Dining', 'dining'),
  ((SELECT id FROM category.categories WHERE slug='food-dining'), 'Restaurants', 'restaurants'),
  ((SELECT id FROM category.categories WHERE slug='transportation'), 'Transport', 'transport'),
  ((SELECT id FROM category.categories WHERE slug='transportation'), 'Commute', 'commute');
```

#### Migration: Link existing expense free-text to canonical categories

```sql
-- Add category_id to expense.expenses (nullable for migration period)
ALTER TABLE expense.expenses
  ADD COLUMN category_id UUID REFERENCES category.categories(id);

-- Backfill via alias matching
UPDATE expense.expenses e
SET category_id = ca.category_id
FROM category.category_aliases ca
WHERE LOWER(e.category) = ca.alias_slug;

-- Backfill direct slug matches
UPDATE expense.expenses e
SET category_id = c.id
FROM category.categories c
WHERE e.category_id IS NULL
  AND LOWER(REPLACE(e.category, ' ', '-')) = c.slug;
```

---

### 6.2 Fix G-17: Budget Ownership Model

```sql
-- Add ownership_type to budget.budgets
ALTER TABLE budget.budgets
  ADD COLUMN ownership_type VARCHAR(20) DEFAULT 'PERSONAL';
  -- PERSONAL | TEAM | DEPARTMENT | ORGANIZATION

-- Add department support
CREATE TABLE budget.departments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id      UUID NOT NULL,
    name        VARCHAR(255) NOT NULL,
    head_user_id UUID,
    parent_id   UUID REFERENCES budget.departments(id),
    created_at  TIMESTAMPTZ DEFAULT NOW()
);

ALTER TABLE budget.budgets
  ADD COLUMN department_id UUID REFERENCES budget.departments(id);
```

---

### 6.3 Fix G-16: Recurring Spend Detection

#### New Table

```sql
CREATE TABLE personal.recurring_patterns (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    merchant        VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,           -- lowercase, stripped
    average_amount  DECIMAL(15,2) NOT NULL,
    amount_variance DECIMAL(15,2) DEFAULT 0,
    frequency       VARCHAR(20) NOT NULL,             -- WEEKLY | MONTHLY | QUARTERLY | ANNUAL
    last_seen_date  DATE NOT NULL,
    next_expected_date DATE,
    occurrence_count INT DEFAULT 1,
    confidence      DECIMAL(5,2) NOT NULL,            -- 0-100
    linked_subscription_id UUID,                     -- if converted
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_recurring_user ON personal.recurring_patterns(user_id, is_active);
CREATE INDEX idx_recurring_merchant ON personal.recurring_patterns(user_id, normalized_name);
```

#### Detection Algorithm (Service Logic)

```java
// RecurringSpendDetectionService.java
// Runs nightly via @Scheduled or triggered after N new transactions

@Service
public class RecurringSpendDetectionService {

    // Step 1: Group transactions by normalized merchant name per user
    // Step 2: For groups with 2+ occurrences, calculate interval median
    // Step 3: Classify frequency (WEEKLY ≈ 7d, MONTHLY ≈ 28-31d, etc.)
    // Step 4: Calculate amount variance — low variance = high confidence
    // Step 5: Save/update recurring_patterns
    // Step 6: Publish SubscriptionDetectedEvent if confidence >= 80

    public void detectForUser(UUID userId) {
        List<Transaction> recent = transactionRepo
            .findByUserIdAndTypeAndDateAfter(userId, EXPENSE, LocalDate.now().minusMonths(6));

        Map<String, List<Transaction>> byMerchant = recent.stream()
            .filter(t -> t.getMerchant() != null)
            .collect(groupingBy(t -> normalize(t.getMerchant())));

        byMerchant.forEach((merchant, txns) -> {
            if (txns.size() < 2) return;
            analyzePattern(userId, merchant, txns);
        });
    }

    private String normalize(String merchant) {
        return merchant.toLowerCase()
            .replaceAll("[^a-z0-9\\s]", "")
            .replaceAll("\\s+", " ")
            .trim();
    }
}
```

---

## 7. Phase 4 — Advanced Features

### Fixes: G-24, G-25, G-26

---

### 7.1 Subscription Conversion from Recurring Pattern

```sql
-- Link recurring_patterns → subscriptions.subscriptions
ALTER TABLE subscription.subscriptions
  ADD COLUMN source_pattern_id UUID REFERENCES personal.recurring_patterns(id),
  ADD COLUMN converted_from_detection BOOLEAN DEFAULT FALSE;
```

### 7.2 Budget Drift Chart Data

The backend provides per-day cumulative actual vs planned data for budget period:

```sql
-- budget.budget_daily_actuals (materialized for performance)
CREATE TABLE budget.budget_daily_actuals (
    budget_id       UUID NOT NULL REFERENCES budget.budgets(id),
    date            DATE NOT NULL,
    category        VARCHAR(100) NOT NULL,
    cumulative_actual DECIMAL(15,2) NOT NULL,
    running_planned  DECIMAL(15,2) NOT NULL,          -- prorated planned by date
    PRIMARY KEY(budget_id, date, category)
);
```

---

## 8. New Database Schemas

### 8.1 Analytics Schema (Summary)

```sql
CREATE SCHEMA analytics;

-- Materialized for performance — refreshed nightly or on-demand
CREATE MATERIALIZED VIEW analytics.user_monthly_summary AS
SELECT
    user_id,
    DATE_TRUNC('month', transaction_date) AS month,
    SUM(CASE WHEN type='INCOME'  THEN amount ELSE 0 END) AS total_income,
    SUM(CASE WHEN type='EXPENSE' THEN amount ELSE 0 END) AS total_expense,
    SUM(CASE WHEN type='INCOME'  THEN amount
             WHEN type='EXPENSE' THEN -amount ELSE 0 END) AS net_cashflow,
    COUNT(CASE WHEN type='EXPENSE' THEN 1 END) AS expense_count
FROM personal.transactions
GROUP BY user_id, DATE_TRUNC('month', transaction_date);

CREATE UNIQUE INDEX ON analytics.user_monthly_summary(user_id, month);

-- Refresh command (called from @Scheduled)
-- REFRESH MATERIALIZED VIEW CONCURRENTLY analytics.user_monthly_summary;
```

### 8.2 Notification Preferences Schema

```sql
CREATE TABLE notification.user_preferences (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL UNIQUE,
    budget_alert_email      BOOLEAN DEFAULT TRUE,
    budget_alert_push       BOOLEAN DEFAULT TRUE,
    expense_approval_email  BOOLEAN DEFAULT TRUE,
    expense_approval_push   BOOLEAN DEFAULT TRUE,
    invoice_due_email       BOOLEAN DEFAULT TRUE,
    subscription_alert_push BOOLEAN DEFAULT TRUE,
    recurring_detected_push BOOLEAN DEFAULT TRUE,
    digest_frequency        VARCHAR(20) DEFAULT 'WEEKLY', -- DAILY | WEEKLY | NEVER
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);
```

---

## 9. New & Updated OpenAPI Specs

### 9.1 Analytics API (New)

```yaml
openapi: 3.0.3
info:
  title: FinTrack Analytics API
  version: 1.0.0

paths:

  /analytics/expenses/category-breakdown:
    get:
      summary: Expense breakdown by category for a period
      description: Returns category-wise totals and percentages. Used for pie charts.
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: period
          in: query
          required: true
          schema:
            type: string
            enum: [CURRENT_MONTH, LAST_MONTH, LAST_3_MONTHS, LAST_6_MONTHS, CURRENT_YEAR, CUSTOM]
        - name: fromDate
          in: query
          schema: { type: string, format: date }
          description: Required when period=CUSTOM
        - name: toDate
          in: query
          schema: { type: string, format: date }
          description: Required when period=CUSTOM
        - name: type
          in: query
          schema:
            type: string
            enum: [PERSONAL, ORGANIZATION]
            default: PERSONAL
      responses:
        '200':
          description: Category breakdown
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/CategoryBreakdownResponse'

  /analytics/expenses/monthly-trend:
    get:
      summary: Monthly income vs expense trend (last N months)
      description: Returns monthly totals for bar/line charts. Includes net cashflow.
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: months
          in: query
          schema: { type: integer, default: 6, minimum: 1, maximum: 24 }
      responses:
        '200':
          description: Monthly trend data
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/MonthlyTrendResponse'

  /analytics/expenses/top-merchants:
    get:
      summary: Top merchants by spend frequency and amount
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: limit
          in: query
          schema: { type: integer, default: 10, maximum: 50 }
        - name: period
          in: query
          schema: { type: string, enum: [CURRENT_MONTH, LAST_3_MONTHS, LAST_6_MONTHS, CURRENT_YEAR] }
      responses:
        '200':
          description: Top merchant list
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/TopMerchantsResponse'

  /analytics/budgets/health:
    get:
      summary: Budget health summary for all active budgets
      description: Used for dashboard budget cards and alert badges.
      tags: [Analytics]
      security: [BearerAuth: []]
      responses:
        '200':
          description: Budget health list
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/BudgetHealthResponse'

  /analytics/budgets/{id}/drift:
    get:
      summary: Day-by-day cumulative actual vs planned for a budget period
      description: Used for budget drift line charts.
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: id
          in: path
          required: true
          schema: { type: string, format: uuid }
      responses:
        '200':
          description: Budget drift data
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/BudgetDriftResponse'

  /analytics/subscriptions/summary:
    get:
      summary: Subscription cost summary (monthly + annual estimates)
      tags: [Analytics]
      security: [BearerAuth: []]
      responses:
        '200':
          description: Subscription summary
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/SubscriptionSummaryResponse'

  /analytics/recurring/detected:
    get:
      summary: Detected recurring spending patterns
      description: Recurring charges found by pattern detection engine.
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: minConfidence
          in: query
          schema: { type: number, default: 70.0 }
        - name: frequency
          in: query
          schema: { type: string, enum: [WEEKLY, MONTHLY, QUARTERLY, ANNUAL] }
      responses:
        '200':
          description: Recurring patterns list
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/RecurringPatternsResponse'

  /analytics/recurring/{patternId}/convert-to-subscription:
    post:
      summary: Convert detected recurring pattern to tracked subscription
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: patternId
          in: path
          required: true
          schema: { type: string, format: uuid }
      requestBody:
        content:
          application/json:
            schema:
              type: object
              properties:
                name:       { type: string }
                category:   { type: string }
                notes:      { type: string }
      responses:
        '201':
          description: Subscription created from pattern

  /analytics/org/expense-summary:
    get:
      summary: Organization expense summary (ORGANIZATION accounts only)
      tags: [Analytics]
      security: [BearerAuth: []]
      parameters:
        - name: period
          in: query
          schema: { type: string, enum: [CURRENT_MONTH, LAST_MONTH, LAST_3_MONTHS, CURRENT_YEAR] }
        - name: groupBy
          in: query
          schema: { type: string, enum: [CATEGORY, EMPLOYEE, DEPARTMENT, MONTH] }
      responses:
        '200':
          description: Org expense summary

components:
  schemas:

    CategoryBreakdownResponse:
      type: object
      properties:
        period:
          type: object
          properties:
            from: { type: string, format: date }
            to:   { type: string, format: date }
        totalExpense: { type: number }
        categories:
          type: array
          items:
            type: object
            properties:
              categoryId:   { type: string, format: uuid }
              categoryName: { type: string }
              slug:         { type: string }
              amount:       { type: number }
              percentage:   { type: number, description: "0-100" }
              count:        { type: integer }
              color:        { type: string }
              icon:         { type: string }

    MonthlyTrendResponse:
      type: object
      properties:
        months:
          type: array
          items:
            type: object
            properties:
              month:         { type: string, example: "2024-03" }
              totalIncome:   { type: number }
              totalExpense:  { type: number }
              netCashflow:   { type: number }
              expenseCount:  { type: integer }
              savingsRate:   { type: number, description: "savings as % of income" }

    TopMerchantsResponse:
      type: object
      properties:
        merchants:
          type: array
          items:
            type: object
            properties:
              merchant:      { type: string }
              totalSpent:    { type: number }
              frequency:     { type: integer }
              avgAmount:     { type: number }
              lastSeenDate:  { type: string, format: date }
              isRecurring:   { type: boolean }
              category:      { type: string }

    BudgetHealthResponse:
      type: object
      properties:
        budgets:
          type: array
          items:
            type: object
            properties:
              budgetId:       { type: string, format: uuid }
              name:           { type: string }
              healthStatus:   { type: string, enum: [ON_TRACK, NEAR_LIMIT, OVER_BUDGET] }
              totalPlanned:   { type: number }
              totalActual:    { type: number }
              totalRemaining: { type: number }
              utilizationPct: { type: number }
              daysRemaining:  { type: integer }
              categories:
                type: array
                items:
                  type: object
                  properties:
                    category:       { type: string }
                    planned:        { type: number }
                    actual:         { type: number }
                    remaining:      { type: number }
                    utilizationPct: { type: number }
                    status:         { type: string, enum: [ON_TRACK, NEAR_LIMIT, OVER_BUDGET] }

    BudgetDriftResponse:
      type: object
      properties:
        budgetId:   { type: string, format: uuid }
        budgetName: { type: string }
        startDate:  { type: string, format: date }
        endDate:    { type: string, format: date }
        dataPoints:
          type: array
          items:
            type: object
            properties:
              date:              { type: string, format: date }
              cumulativePlanned: { type: number }
              cumulativeActual:  { type: number }
              variance:          { type: number }

    SubscriptionSummaryResponse:
      type: object
      properties:
        totalMonthlyEstimate:  { type: number }
        totalAnnualEstimate:   { type: number }
        activeCount:           { type: integer }
        pausedCount:           { type: integer }
        cancelledThisYear:     { type: integer }
        upcomingRenewals:
          type: array
          items:
            type: object
            properties:
              subscriptionId: { type: string, format: uuid }
              name:           { type: string }
              amount:         { type: number }
              billingCycle:   { type: string }
              nextBillingDate: { type: string, format: date }
              daysUntilRenewal: { type: integer }
        byCycle:
          type: object
          properties:
            monthly:   { type: number }
            quarterly: { type: number }
            annual:    { type: number }

    RecurringPatternsResponse:
      type: object
      properties:
        patterns:
          type: array
          items:
            type: object
            properties:
              patternId:       { type: string, format: uuid }
              merchant:        { type: string }
              averageAmount:   { type: number }
              frequency:       { type: string, enum: [WEEKLY, MONTHLY, QUARTERLY, ANNUAL] }
              confidence:      { type: number }
              occurrenceCount: { type: integer }
              lastSeenDate:    { type: string, format: date }
              nextExpectedDate: { type: string, format: date }
              isLinkedToSubscription: { type: boolean }
              suggestedCategory: { type: string }
```

---

### 9.2 Category API (New)

```yaml
paths:

  /categories:
    get:
      summary: List all categories (system + user-defined)
      tags: [Categories]
      security: [BearerAuth: []]
      parameters:
        - name: type
          in: query
          schema: { type: string, enum: [INCOME, EXPENSE, TRANSFER, ALL], default: ALL }
        - name: includeSystem
          in: query
          schema: { type: boolean, default: true }
      responses:
        '200':
          description: Category tree
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/CategoryListResponse'

    post:
      summary: Create custom category
      tags: [Categories]
      security: [BearerAuth: []]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [name, type]
              properties:
                name:     { type: string }
                type:     { type: string, enum: [INCOME, EXPENSE, TRANSFER] }
                parentId: { type: string, format: uuid }
                icon:     { type: string }
                color:    { type: string }

  /categories/{id}:
    put:
      summary: Update custom category (user-owned only)
      tags: [Categories]
    delete:
      summary: Delete custom category (user-owned only)
      tags: [Categories]

components:
  schemas:
    CategoryListResponse:
      type: object
      properties:
        categories:
          type: array
          items:
            type: object
            properties:
              id:         { type: string, format: uuid }
              name:       { type: string }
              slug:       { type: string }
              type:       { type: string }
              icon:       { type: string }
              color:      { type: string }
              isSystem:   { type: boolean }
              children:
                type: array
                items: { $ref: '#/components/schemas/CategoryItem' }
```

---

### 9.3 Dashboard API (New — replaces placeholder)

```yaml
paths:

  /dashboard/individual:
    get:
      summary: Individual user dashboard metrics
      description: All numbers needed for the INDIVIDUAL overview page in one call.
      tags: [Dashboard]
      security: [BearerAuth: []]
      parameters:
        - name: month
          in: query
          schema: { type: string, example: "2024-03" }
          description: Defaults to current month
      responses:
        '200':
          description: Individual dashboard
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/IndividualDashboardResponse'

  /dashboard/organization:
    get:
      summary: Organization dashboard metrics
      description: All numbers needed for the ORGANIZATION overview page in one call.
      tags: [Dashboard]
      security: [BearerAuth: []]
      parameters:
        - name: month
          in: query
          schema: { type: string, example: "2024-03" }
      responses:
        '200':
          description: Organization dashboard
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/OrgDashboardResponse'

components:
  schemas:
    IndividualDashboardResponse:
      type: object
      properties:
        month: { type: string, example: "2024-03" }
        totalBalance:
          type: object
          properties:
            amount:   { type: number }
            currency: { type: string }
            change:   { type: number, description: "vs last month" }
        income:
          type: object
          properties:
            amount:      { type: number }
            changeVsLastMonth: { type: number }
        expenses:
          type: object
          properties:
            amount:      { type: number }
            changeVsLastMonth: { type: number }
        savingsRate:    { type: number, description: "savings as % of income" }
        activeSubscriptions:
          type: object
          properties:
            count:          { type: integer }
            monthlyTotal:   { type: number }
        topCategories:
          type: array
          maxItems: 5
          items:
            type: object
            properties:
              name:       { type: string }
              amount:     { type: number }
              percentage: { type: number }
              icon:       { type: string }
              color:      { type: string }
        budgetSummary:
          type: object
          properties:
            activeBudgets:   { type: integer }
            onTrack:         { type: integer }
            nearLimit:       { type: integer }
            overBudget:      { type: integer }
        recentTransactions:
          type: array
          maxItems: 5
          items:
            type: object
            properties:
              id:          { type: string, format: uuid }
              merchant:    { type: string }
              amount:      { type: number }
              category:    { type: string }
              date:        { type: string, format: date }
              type:        { type: string }

    OrgDashboardResponse:
      type: object
      properties:
        month: { type: string }
        cashPosition:
          type: object
          properties:
            total:       { type: number }
            inflow:      { type: number }
            outflow:     { type: number }
        pendingApprovals:
          type: object
          properties:
            count:          { type: integer }
            totalAmount:    { type: number }
            oldestPendingDays: { type: integer }
        outstandingInvoices:
          type: object
          properties:
            count:          { type: integer }
            totalAmount:    { type: number }
            overdueScount:  { type: integer }
            overdueAmount:  { type: number }
        budgetsNearLimit:
          type: array
          items:
            type: object
            properties:
              budgetId:       { type: string, format: uuid }
              name:           { type: string }
              utilizationPct: { type: number }
              status:         { type: string }
        topExpenseCategories:
          type: array
          maxItems: 5
          items:
            type: object
            properties:
              category:   { type: string }
              amount:     { type: number }
              percentage: { type: number }
        recentExpenses:
          type: array
          maxItems: 5
          items:
            type: object
            properties:
              id:       { type: string, format: uuid }
              amount:   { type: number }
              category: { type: string }
              employee: { type: string }
              status:   { type: string }
              date:     { type: string, format: date }
```

---

### 9.4 Updated Subscription API (Fix G-21)

The subscription list endpoint was returning inconsistent shape. Corrected contract:

```yaml
paths:
  /subscriptions:
    get:
      summary: List subscriptions (paginated)
      tags: [Subscriptions]
      security: [BearerAuth: []]
      parameters:
        - name: status
          in: query
          schema: { type: string, enum: [ACTIVE, CANCELLED, PAUSED, ALL], default: ALL }
        - name: page
          in: query
          schema: { type: integer, default: 0 }
        - name: size
          in: query
          schema: { type: integer, default: 20 }
      responses:
        '200':
          description: Paginated subscription list
          content:
            application/json:
              schema:
                type: object
                properties:
                  success: { type: boolean }
                  data:
                    type: array
                    items:
                      $ref: '#/components/schemas/SubscriptionResponse'
                  pagination:
                    $ref: '#/components/schemas/PaginationMeta'

components:
  schemas:
    SubscriptionResponse:
      type: object
      properties:
        id:              { type: string, format: uuid }
        name:            { type: string }             # ← was merchantName (FIXED)
        provider:        { type: string }
        amount:          { type: number }
        currency:        { type: string }
        billingCycle:    { type: string }
        nextBillingDate: { type: string, format: date }
        category:        { type: string }
        status:          { type: string }
        autoDetected:    { type: boolean }            # ← was isCustom (FIXED, inverted)
        detectionConfidence: { type: number, nullable: true }
        notes:           { type: string, nullable: true }
        createdAt:       { type: string, format: date-time }
```

---

### 9.5 Updated Invoice Payment API (Fix G-20)

```yaml
paths:
  /invoices/{id}/pay:
    post:
      summary: Mark invoice as paid and record payment details
      tags: [Invoices]
      security: [BearerAuth: []]
      parameters:
        - name: id
          in: path
          required: true
          schema: { type: string, format: uuid }
      requestBody:
        required: true
        content:
          application/json:
            schema:
              type: object
              required: [paidDate, amount]
              properties:
                paidDate:          { type: string, format: date }
                amount:            { type: number }
                paymentReference:  { type: string }
                paymentMethod:     { type: string, enum: [BANK_TRANSFER, CHEQUE, CREDIT_CARD, CASH, OTHER] }
                notes:             { type: string }
      responses:
        '200':
          description: Invoice marked as paid
          content:
            application/json:
              schema:
                type: object
                properties:
                  id:         { type: string, format: uuid }
                  status:     { type: string, example: "PAID" }
                  paidDate:   { type: string, format: date }
                  paidAmount: { type: number }
        '404':
          description: Invoice not found
        '422':
          description: Invoice not in payable state (e.g., already PAID or DISPUTED)
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ErrorResponse'
```

---

### 9.6 Notification Preferences API (New)

```yaml
paths:
  /notifications/preferences:
    get:
      summary: Get notification preferences
      tags: [Notifications]
      security: [BearerAuth: []]
      responses:
        '200':
          description: Current preferences

    put:
      summary: Update notification preferences
      tags: [Notifications]
      security: [BearerAuth: []]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              properties:
                budgetAlertEmail:      { type: boolean }
                budgetAlertPush:       { type: boolean }
                expenseApprovalEmail:  { type: boolean }
                expenseApprovalPush:   { type: boolean }
                invoiceDueEmail:       { type: boolean }
                subscriptionAlertPush: { type: boolean }
                recurringDetectedPush: { type: boolean }
                digestFrequency:       { type: string, enum: [DAILY, WEEKLY, NEVER] }
      responses:
        '200':
          description: Preferences updated
```

---

## 10. Event Payload Improvements

### Complete Enriched Event Catalog

All events must carry sufficient context so listeners **never need to re-fetch** the originating entity.

```java
// Rule: Every event includes userId, orgId, entityId, plus
//       all fields a budget/notification listener would need.

// ─── TRANSACTION EVENTS ────────────────────────────────────────────
TransactionCreatedEvent {
    UUID transactionId;
    UUID userId;
    UUID orgId;                  // null for individuals
    UUID accountId;
    UUID categoryId;             // ← ADDED
    String categoryName;         // ← ADDED (denormalized)
    BigDecimal amount;
    TransactionType type;        // INCOME | EXPENSE | TRANSFER
    LocalDate transactionDate;   // ← ADDED (was missing, used LocalDate.now())
    String merchant;             // ← ADDED
    boolean excludedFromBudget;  // ← ADDED
}

TransactionDeletedEvent {
    UUID transactionId;
    UUID userId;
    UUID orgId;
    UUID categoryId;             // ← ADDED
    String categoryName;         // ← ADDED
    BigDecimal amount;           // ← ADDED (for reversal)
    TransactionType type;        // ← ADDED
    LocalDate transactionDate;   // ← ADDED
}

TransactionCategoryChangedEvent {   // ← NEW (for re-attribution)
    UUID transactionId;
    UUID userId;
    UUID oldCategoryId;
    String oldCategoryName;
    UUID newCategoryId;
    String newCategoryName;
    BigDecimal amount;
    LocalDate transactionDate;
}

// ─── EXPENSE EVENTS ────────────────────────────────────────────────
ExpenseSubmittedEvent {
    UUID expenseId;
    UUID userId;
    UUID orgId;
    String category;
    UUID categoryId;             // ← ADDED
    BigDecimal amount;
    String currency;
    LocalDate expenseDate;
    boolean reimbursable;
}

ExpenseApprovedEvent {
    UUID expenseId;
    UUID userId;
    UUID orgId;
    String category;
    UUID categoryId;             // ← ADDED
    BigDecimal amount;
    LocalDate expenseDate;       // ← FIX: was LocalDate.now()
    UUID approvedBy;
}

ExpenseRejectedEvent {
    UUID expenseId;
    UUID userId;
    UUID orgId;
    String reason;
    UUID rejectedBy;
}

// ─── BUDGET EVENTS ─────────────────────────────────────────────────
BudgetAlertEvent {
    UUID budgetId;
    UUID userId;
    UUID orgId;
    String budgetName;           // ← ADDED
    String category;
    double utilizationPct;
    BigDecimal plannedAmount;    // ← ADDED
    BigDecimal actualAmount;     // ← ADDED
    BudgetHealthStatus status;   // ON_TRACK | NEAR_LIMIT | OVER_BUDGET
}

// ─── INVOICE EVENTS ────────────────────────────────────────────────
InvoiceCreatedEvent {
    UUID invoiceId;
    UUID orgId;
    UUID vendorId;
    String vendorName;           // ← ADDED
    BigDecimal amount;
    LocalDate dueDate;           // ← ADDED
    String invoiceNumber;        // ← ADDED
}

InvoiceDueEvent {
    UUID invoiceId;
    UUID orgId;
    String vendorName;
    BigDecimal amount;
    LocalDate dueDate;
    int daysUntilDue;
}

InvoicePaidEvent {
    UUID invoiceId;
    UUID orgId;
    BigDecimal amount;
    LocalDate paidDate;
}

// ─── SAVINGS EVENTS ────────────────────────────────────────────────
SavingsGoalReachedEvent {
    UUID goalId;
    UUID userId;
    String goalName;             // ← ADDED
    BigDecimal targetAmount;     // ← ADDED
}

SavingsContributionAddedEvent { // ← NEW
    UUID goalId;
    UUID userId;
    BigDecimal amount;
    BigDecimal newTotal;
    BigDecimal progressPct;
}

// ─── SUBSCRIPTION / RECURRING EVENTS ──────────────────────────────
SubscriptionDetectedEvent {
    UUID patternId;              // recurring_patterns.id
    UUID userId;
    String merchant;
    BigDecimal averageAmount;
    String frequency;
    double confidence;
}

RecurringPaymentDueEvent {      // ← NEW (upcoming renewal alert)
    UUID subscriptionId;
    UUID userId;
    String name;
    BigDecimal amount;
    LocalDate nextBillingDate;
    int daysUntilDue;
}
```

---

## 11. Individual (INDIVIDUAL) Flow Improvements

### 11.1 Complete Personal Finance Workflow

```
USER ONBOARDING FLOW (INDIVIDUAL)
────────────────────────────────────────────────────────────
 Step 1: Register with accountType=INDIVIDUAL
 Step 2: Add bank account(s)
         POST /personal/accounts
 Step 3: Set monthly budget
         POST /budgets  {periodType: MONTHLY, lineItems: [...]}
 Step 4: Record first transaction with category
         POST /personal/transactions  {categoryId: ..., amount: ...}
 Step 5: System auto-updates budget actual
         [BudgetEventListener fires on TransactionCreatedEvent]
 Step 6: Review dashboard
         GET /dashboard/individual
 Step 7: See top categories, budget health, subscription cost
────────────────────────────────────────────────────────────
```

### 11.2 Personal Dashboard — What Each Card Needs (API Mapping)

| Dashboard Card | API Endpoint | Data Source |
|---|---|---|
| Total Balance | `GET /dashboard/individual` | `personal.bank_accounts` |
| This Month Income | `GET /dashboard/individual` | `analytics.user_monthly_summary` |
| This Month Expense | `GET /dashboard/individual` | `analytics.user_monthly_summary` |
| Savings Rate | `GET /dashboard/individual` | Computed: (income - expense) / income |
| Budget Health | `GET /analytics/budgets/health` | `analytics.budget_health` view |
| Top Categories | `GET /analytics/expenses/category-breakdown?period=CURRENT_MONTH` | `analytics.monthly_expense_trend` |
| Subscriptions Cost | `GET /analytics/subscriptions/summary` | `subscription.subscriptions` |
| Recent Transactions | `GET /personal/transactions?size=5` | `personal.transactions` |
| Spend Trend (chart) | `GET /analytics/expenses/monthly-trend?months=6` | `analytics.user_monthly_summary` |
| Budget Drift (chart) | `GET /analytics/budgets/{id}/drift` | `budget.budget_daily_actuals` |

---

### 11.3 Personal Finance — Recurring Spend Intelligence Flow

```
RECURRING DETECTION FLOW (runs nightly via @Scheduled)
────────────────────────────────────────────────────────────
 1. Scheduler triggers RecurringSpendDetectionService
    for all users with ≥ 10 transactions in last 90 days

 2. Group transactions by normalized merchant name

 3. For each merchant group with ≥ 2 occurrences:
    - Calculate interval between consecutive transactions
    - Classify: WEEKLY(5-9d) MONTHLY(26-33d) QUARTERLY(85-96d) ANNUAL(350-380d)
    - Calculate amount variance (std deviation)
    - Compute confidence:
        base = 50
        + 10 for each additional occurrence (max +40)
        + 20 if amount variance < 5%
        + 10 if interval variance < 20%
        - 20 if amount variance > 30%

 4. Save/update recurring_patterns

 5. If confidence ≥ 80 and not linked to subscription:
    - Publish SubscriptionDetectedEvent
    - Notification module → push notification to user

 6. User reviews detected patterns at:
    GET /analytics/recurring/detected

 7. User can:
    a) Convert to tracked subscription:
       POST /analytics/recurring/{id}/convert-to-subscription
    b) Dismiss (marks pattern as acknowledged)
────────────────────────────────────────────────────────────
```

---

## 12. Organization Flow Improvements

### 12.1 Complete Organization Workflow

```
ORGANIZATION ONBOARDING FLOW
────────────────────────────────────────────────────────────
 Step 1: Register with accountType=ORGANIZATION + orgName
         → Creates org + ORG_ADMIN user
 Step 2: Invite team members
         POST /org/members/invite  {email, role: ORG_EMPLOYEE}
 Step 3: Set expense policy
         POST /expense-policies
         {maxAmount: 500, requiresReceipt: 25, autoApprove: 10}
 Step 4: Create department budgets
         POST /budgets
         {ownershipType: DEPARTMENT, departmentId: ..., lineItems: [...]}
 Step 5: Employees submit expenses
         POST /expenses  {amount, categoryId, receipt}
 Step 6: Manager approves
         PATCH /expenses/{id}/approve
 Step 7: Approved expense auto-updates dept budget actual
         [BudgetEventListener fires on ExpenseApprovedEvent]
 Step 8: Admin reviews org dashboard
         GET /dashboard/organization
────────────────────────────────────────────────────────────
```

### 12.2 Organization Dashboard — Card Mapping

| Dashboard Card | API Endpoint |
|---|---|
| Cash Position | `GET /dashboard/organization` |
| Pending Approvals | `GET /dashboard/organization` + `GET /expenses?status=PENDING_APPROVAL` |
| Outstanding Invoices | `GET /dashboard/organization` + `GET /invoices?status=APPROVED` |
| Budgets Near Limit | `GET /analytics/budgets/health` |
| Top Expense Categories | `GET /analytics/org/expense-summary?groupBy=CATEGORY` |
| Monthly Trend | `GET /analytics/expenses/monthly-trend` |
| Top Employees by Spend | `GET /analytics/org/expense-summary?groupBy=EMPLOYEE` |
| Invoice Aging | `GET /invoices?status=APPROVED&sort=dueDate,asc` |

### 12.3 Org-Specific Category Governance

```
CATEGORY SETUP FOR ORGANIZATIONS
────────────────────────────────────────────────────────────
 Option A (recommended): Use system categories + org aliases
   → ORG_ADMIN maps custom category names → canonical slugs
   → All reporting uses canonical categories
   → category.category_aliases table supports this

 Option B: Org-specific category list
   → POST /categories with owner_type=ORGANIZATION
   → Org employees select from their org's approved list
   → Prevents free-text drift

 Policy enforcement:
   → expense_policies.allowed_categories[] references category slugs
   → Submission rejects if selected category not in policy
────────────────────────────────────────────────────────────
```

---

## 13. Architecture Improvements

### 13.1 Updated Module Dependency Graph

```
After Phase 3:

fintrack-common ◄──────────────────────────── all modules
fintrack-auth   ◄──────────────────────────── all modules (SecurityContext)
fintrack-category ◄────────────────────────── expense, personal, budget, tax
fintrack-analytics ──reads──► expense.*, personal.*, budget.*, subscription.*
                               (read-only cross-schema, never writes)
fintrack-notification ──listens──► all events (no direct deps)
fintrack-ocr ◄───────────────────── invoice, expense (file upload)
fintrack-report ◄────────────────── tax, budget, expense (PDF export)

                    ┌─────────────────────────────┐
                    │   ZERO CROSS-MODULE SERVICE  │
                    │      CALLS — EVER            │
                    │                              │
                    │   Cross-module data access:  │
                    │   READ  → analytics views    │
                    │   WRITE → ApplicationEvents  │
                    └─────────────────────────────┘
```

### 13.2 Read vs Write Path Separation

```
WRITE PATH (transactional, strongly consistent)
  POST /expenses → ExpenseService → expense.* schema
  POST /personal/transactions → TransactionService → personal.* schema

  After write:
    → ApplicationEvent published (enriched payload)
    → BudgetEventListener updates budget.budget_line_items
    → NotificationEventListener queues notification

READ PATH (eventually consistent, cached)
  GET /dashboard/individual
    → DashboardService reads analytics.* materialized views
    → L2 Redis cache: TTL 5 minutes
    → Cache evicted on: new transaction, budget update

  GET /analytics/expenses/category-breakdown
    → AnalyticsService reads analytics.monthly_expense_trend view
    → L2 Redis cache: TTL 15 minutes
```

### 13.3 Performance-Critical Query Protections

```sql
-- All user-facing list queries must use composite indexes

-- Personal transactions: most common query pattern
CREATE INDEX idx_txn_user_date_type
  ON personal.transactions(user_id, transaction_date DESC, type);

-- Expense list for org + status filtering
CREATE INDEX idx_expense_org_status_date
  ON expense.expenses(org_id, status, expense_date DESC);

-- Budget lookup by user + active date (critical for event listener)
CREATE INDEX idx_budget_user_active
  ON budget.budgets(user_id, status, start_date, end_date)
  WHERE status = 'ACTIVE';

-- Budget line item category lookup (hot path in event listener)
CREATE INDEX idx_budget_lineitem_category
  ON budget.budget_line_items(budget_id, lower(category));

-- Subscription upcoming renewals
CREATE INDEX idx_sub_next_billing_active
  ON subscription.subscriptions(user_id, next_billing_date)
  WHERE status = 'ACTIVE';
```

---

## Summary: What Changes When

| Week | Key Deliverables | Gaps Closed |
|------|-----------------|-------------|
| 1 | Enrich event payloads, fix BudgetEventListener | G-01, G-02, G-03, G-04 |
| 1 | Add explicit accountType to auth | G-06 |
| 1 | Fix subscription contract mismatch, invoice payment route | G-20, G-21 |
| 2 | Add category selection to transaction form | G-11 |
| 2 | Budget edit/delete, health status cards | G-09, G-10, G-12 |
| 3 | Seed canonical categories, migrate existing expense data | G-05, G-18 |
| 3 | `/dashboard/individual` and `/dashboard/organization` endpoints | G-08 |
| 4 | `fintrack-analytics` module + category breakdown + monthly trend | G-13, G-19 |
| 4 | Budget health endpoint + drift endpoint | G-14, G-25 |
| 5 | Subscription analytics endpoint | G-15 |
| 5 | Top merchants endpoint | G-22 |
| 6 | Recurring spend detection service + patterns table | G-16 |
| 7 | Budget ownership model + departments | G-17, G-26 |
| 7 | Canonical org category governance | G-05 (org) |
| 8 | Recurring → subscription conversion API | G-24 |
| 8 | Notification preferences API | New |
| 9-12 | Advanced analytics, ML forecasting, export reports | Phase 4 |

---

*FinTrack Gap Analysis & Roadmap v1.0 — Covers all 27 identified gaps across 4 phases.*