# FinTrack — Antigravity Implementation Plan

**Last Updated:** 2026-03-11  
**Status:** All Phases COMPLETE — Backend + Analytics + UI ✅

---

## Project Overview

FinTrack is a **Unified Financial Management Platform** built as a modular Spring Boot monolith. The backend is a multi-module Maven project where each domain (auth, expenses, invoices, budgets, etc.) is a separate Maven module, all deployed as a single Spring Boot application via `fintrack-app`.

**Backend Tech Stack:**
- Java 17, Spring Boot 3.2.3, Hibernate ORM 6.4.4
- PostgreSQL 16 (Docker), Redis (Docker)
- Flyway for schema migrations (V1 → V12)
- JWT-based authentication (io.jsonwebtoken)
- Lombok, Jackson, Spring Security
- RestTemplate for inter-service communication

**Frontend Tech Stack:**
- React 19, TypeScript, Vite
- Recharts for data visualization (PieChart, BarChart, LineChart)
- React Router v7, Axios, date-fns, lucide-react

---

## Architecture

```
fin-track/
├── fintrack-common       ← Shared DTOs, exceptions, utilities, RestTemplateConfig
├── fintrack-auth         ← Authentication, users, organizations, roles (JWT)
├── fintrack-expense      ← Expense submission, policies, approval workflows
├── fintrack-invoice      ← Invoice & purchase order management
├── fintrack-budget       ← Budget planning, tracking, drift tracking
├── fintrack-cashflow     ← Cash flow forecasting
├── fintrack-vendor       ← Vendor management
├── fintrack-personal     ← Personal transactions, bank accounts, recurring detection
├── fintrack-subscription ← Subscription tracking
├── fintrack-savings      ← Savings goals
├── fintrack-split        ← Expense splitting
├── fintrack-tax          ← Tax deductions & filing
├── fintrack-ocr          ← Receipt OCR processing
├── fintrack-notification ← Notifications + user preferences
├── fintrack-analytics    ← Cross-module analytics (spending, budget drift, recurring)
├── fintrack-report       ← Reports & summary APIs
└── fintrack-app          ← Boot application — assembles all modules
fintrack-ui/              ← React 19 + TypeScript + Vite frontend
```

All database schemas are pre-created in `V1__init_schemas.sql`. Subsequent migrations (V2–V12) add features incrementally via Flyway.

---

## Implementation Phases

### Phase 1: Foundation ✅ COMPLETE
**Module:** `fintrack-common`

- [x] Shared `ApiResponse<T>` wrapper DTO with success/error handling
- [x] `BusinessException` with error codes and HTTP status mapping
- [x] Global exception handler (`GlobalExceptionHandler`)
- [x] `RestTemplateConfig` — shared `RestTemplate` bean for inter-service calls
- [x] Common utility classes

---

### Phase 2: Authentication ✅ COMPLETE
**Module:** `fintrack-auth`

- [x] JPA entities: `Organization`, `User`, `Role`, `UserRole`, `UserRoleId`, `RefreshToken`, `PasswordResetToken`
- [x] Multi-tenant design: Users belong to Organizations
- [x] JWT token generation and validation (`JwtTokenProvider`)
- [x] `CustomUserDetails` / `CustomUserDetailsService` for Spring Security
- [x] `JwtAuthenticationFilter` — extracts JWT claims directly (no DB call per request)
- [x] `SecurityConfig` — CORS, CSRF disabled, stateless sessions
- [x] Endpoints:
  - `POST /api/v1/auth/register` — Register user + create org + assign role
  - `POST /api/v1/auth/login` — Authenticate and return JWT + refresh token
  - `POST /api/v1/auth/refresh` — Refresh access token
  - `GET /api/v1/users/profile` — Get current user profile
  - `POST /api/v1/auth/forgot-password` — Request password reset
  - `POST /api/v1/auth/reset-password` — Reset password with token

---

### Phase 3: Expense Management ✅ COMPLETE
**Module:** `fintrack-expense`

- [x] JPA entities: `ExpensePolicy`, `Expense`, `ApprovalRequest`, `ExpenseAuditLog`
- [x] DTOs: `ExpenseRequest`, `ExpenseResponse`, `ApprovalActionRequest`
- [x] `ExpenseService` — Submit expenses with policy validation, auto-approve below threshold
- [x] `ApprovalWorkflowService` — Manage approval requests and status transitions
- [x] Application events: `ExpenseSubmittedEvent`, `ExpenseApprovedEvent`
- [x] Auto-creation of default `ExpensePolicy` for new organizations
- [x] Endpoints:
  - `POST /api/v1/expenses` — Submit an expense
  - `GET /api/v1/expenses` — List expenses (paginated)
  - `GET /api/v1/expenses/{id}` — Get expense by ID
  - `PATCH /api/v1/expenses/{id}/approve` — Approve or reject expense

---

### Phase 4: Invoice & Purchase Orders ✅ COMPLETE
**Module:** `fintrack-invoice`

- [x] JPA entities: `Vendor`, `PurchaseOrder`, `Invoice`
- [x] CRUD endpoints for vendors
- [x] PO creation and management
- [x] Invoice submission, matching with POs, status tracking
- [x] Endpoints:
  - `GET/POST /api/v1/vendors` — Vendor management
  - `GET/POST /api/v1/purchase-orders` — PO management
  - `GET/POST /api/v1/invoices` — Invoice management

---

### Phase 5: Budget Management ✅ COMPLETE
**Module:** `fintrack-budget`

- [x] JPA entities: `Budget`, `BudgetLineItem`, `BudgetSnapshot`, `BudgetDailyActual`
- [x] Budget creation with period-based planning (MONTHLY / QUARTERLY / ANNUAL)
- [x] Category-wise budget allocation
- [x] Variance tracking (actual vs planned, auto-computed)
- [x] `BudgetEventListener` — Updates `budget_daily_actuals` on transaction events, cascades forward
- [x] `BudgetInternalController` — Internal API used by analytics module for drift data
- [x] Endpoints:
  - `GET/POST /api/v1/budgets` — List/create budgets
  - `PUT/DELETE /api/v1/budgets/{id}` — Update/delete budget

---

### Phase 6: Personal Finance ✅ COMPLETE
**Module:** `fintrack-personal`

- [x] JPA entities: `BankAccount`, `Category`, `Transaction`, `RecurringPattern`
- [x] Bank account management
- [x] Manual transaction entry with categorization and merchant tagging
- [x] Category management (system defaults + user custom)
- [x] `RecurringSpendDetectionService` — Detects patterns from transaction history, saves to `recurring_patterns`
- [x] Endpoints:
  - `GET/POST /api/v1/bank-accounts` — Account management
  - `GET/POST /api/v1/transactions` — Transaction management
  - `GET/POST /api/v1/categories` — Category management
  - `GET /api/v1/reports/personal-analytics` — Spending analytics summary

---

### Phase 7: Savings Goals ✅ COMPLETE
**Module:** `fintrack-savings`

- [x] JPA entities: `SavingsGoal`, `Contribution`
- [x] Create goals with target amounts and dates
- [x] Track contributions toward goals; monthly target calculation

---

### Phase 8: Expense Splitting ✅ COMPLETE
**Module:** `fintrack-split`

- [x] JPA entities: `Group`, `GroupMember`, `SplitExpense`, `ExpenseShare`, `Settlement`
- [x] Group creation with invite codes
- [x] Equal/custom split calculations
- [x] Settlement tracking and balance computation

---

### Phase 9: Tax Management ✅ COMPLETE
**Module:** `fintrack-tax`

- [x] JPA entities: `TaxYear`, `Deduction`
- [x] Tax year management with filing status
- [x] Deduction tracking linked to transactions

---

### Phase 10: Subscription Tracking ✅ COMPLETE
**Module:** `fintrack-subscription`

- [x] JPA entities: `Subscription`, `SubscriptionExpense`
- [x] Manual and auto-detected subscription tracking
- [x] Billing cycle management; next billing date alerts
- [x] `source_pattern_id` and `converted_from_detection` columns (added V12) linking to recurring patterns

---

### Phase 11: Analytics Engine ✅ COMPLETE
**Module:** `fintrack-analytics`

- [x] `SpendingAnalyticsService` — Aggregates cross-module spend data
- [x] `SpendingAnalyticsController` — Dashboard summary endpoint
- [x] `BudgetAnalyticsController` — Budget drift per budget via internal budget API
- [x] `RecurringAnalyticsController` — Detected recurring spend patterns
- [x] Endpoints:
  - `GET /api/v1/analytics/budgets/{id}/drift` — Day-by-day cumulative planned vs actual
  - `GET /api/v1/analytics/recurring/detected?minConfidence=N` — Detected recurring patterns
  - `GET /api/v1/reports/summary` — Financial summary (balance, income, expenses, top categories)
  - `GET /api/v1/reports/personal-analytics` — Full personal spend analytics

---

### Phase 12: Notifications & Preferences ✅ COMPLETE
**Module:** `fintrack-notification`

- [x] JPA entities: `UserPreference`
- [x] `UserPreferenceService` — Load or auto-create preferences per user
- [x] `NotificationPreferenceController`:
  - `GET /api/v1/notifications/preferences` — Load user notification settings
  - `PUT /api/v1/notifications/preferences` — Save user notification settings
- [x] Preference fields:
  - `budgetAlertEmail`, `budgetAlertPush`
  - `expenseApprovalEmail`, `expenseApprovalPush`
  - `invoiceDueEmail`
  - `subscriptionAlertPush`
  - `recurringDetectedPush`
  - `digestFrequency` (DAILY / WEEKLY / MONTHLY / NEVER)

---

## Database Migrations (Flyway)

| Version | Description |
|---------|-------------|
| V1 | Full schema init — all base tables across all schemas |
| V2–V11 | Incremental feature additions per module |
| V12 | `personal.recurring_patterns`, `budget.budget_daily_actuals`, `notification.user_preferences`; adds `source_pattern_id` + `converted_from_detection` to `subscription.subscriptions` |

---

## Frontend — fintrack-ui ✅ COMPLETE

### Pages

| Route | Component | Account Type |
|-------|-----------|--------------|
| `/login` | `Login.tsx` | All |
| `/register` | `Register.tsx` | All |
| `/` | `Dashboard.tsx` | All (role-aware UI) |
| `/personal` | `PersonalFinance.tsx` | Individual |
| `/budget` | `Budgets.tsx` | All |
| `/expenses` | `Expenses.tsx` | Organization |
| `/invoices` | `Invoices.tsx` | Organization |
| `/subscriptions` | `Subscriptions.tsx` | All |
| `/analytics` | `Analytics.tsx` | All ✨ Phase 4 |
| `/notifications` | `NotificationPreferences.tsx` | All ✨ Phase 4 |

### Phase 4 UI Additions

#### Analytics Page (`/analytics`)
- **Budget Drift section** — Budget dropdown → fetches `GET /api/v1/analytics/budgets/{id}/drift` → renders Recharts `LineChart` with Planned (dashed) vs Actual (solid) cumulative lines; variance summary row
- **Recurring Spend Detection section** — Min confidence filter → fetches `GET /api/v1/analytics/recurring/detected` → renders pattern cards with merchant, frequency badge, confidence badge, avg amount, occurrence count

#### Notification Preferences Page (`/notifications`)
- Toggle switches for all 7 notification events grouped by category (Budgets, Expenses, Invoices, Subscriptions, Analytics)
- Digest frequency dropdown (Daily / Weekly / Monthly / Never)
- Summary sidebar with On/Off status per notification type
- `GET /PUT /api/v1/notifications/preferences`

#### Budget Drift Modal (in `/budget`)
- **"View Drift"** button per budget card → modal with Recharts `LineChart` + variance display (Under / Over)
- Uses `GET /api/v1/analytics/budgets/{id}/drift`

### Build Verification

```
> tsc -b && vite build
✓ 2780 modules transformed.
✓ built in 1.75s  — zero TypeScript errors
```

---

## Database Schema Reference

| Schema | Key Tables |
|--------|-----------|
| `auth` | organizations, users, roles, user_roles, refresh_tokens |
| `expense` | expense_policies, expenses, approval_requests, expense_audit_log |
| `invoice` | vendors, purchase_orders, invoices |
| `budget` | budgets, budget_line_items, budget_snapshots, budget_daily_actuals |
| `personal` | bank_accounts, categories, transactions, recurring_patterns |
| `savings` | savings_goals, contributions |
| `split` | groups, group_members, split_expenses, expense_shares, settlements |
| `tax` | tax_years, deductions |
| `subscription` | subscriptions, subscription_expenses |
| `notification` | user_preferences |

---

## Build & Run

```bash
# Full Maven build
mvn clean install -DskipTests

# Run backend (all modules in one app)
mvn spring-boot:run -pl fintrack-app

# Run frontend dev server
cd fintrack-ui && npm run dev

# Infrastructure (PostgreSQL + Redis)
docker compose up -d

# Phase 4 API verification script
./test-phase4.sh
```

---

## API Quick Reference

| Area | Method | Endpoint |
|------|--------|----------|
| Auth | POST | `/api/v1/auth/register` |
| Auth | POST | `/api/v1/auth/login` |
| Budgets | GET/POST | `/api/v1/budgets` |
| Budget Drift | GET | `/api/v1/analytics/budgets/{id}/drift` |
| Recurring Patterns | GET | `/api/v1/analytics/recurring/detected` |
| Notifications | GET/PUT | `/api/v1/notifications/preferences` |
| Personal Analytics | GET | `/api/v1/reports/personal-analytics` |
| Financial Summary | GET | `/api/v1/reports/summary` |
| Expenses | GET/POST | `/api/v1/expenses` |
| Invoices | GET/POST | `/api/v1/invoices` |
| Subscriptions | GET/POST | `/api/v1/subscriptions` |
| Bank Accounts | GET/POST | `/api/v1/bank-accounts` |
| Transactions | GET/POST | `/api/v1/transactions` |
