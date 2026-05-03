# FinTrack — Unified Financial Management Platform
### Complete System Design Document

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Architecture Philosophy](#2-architecture-philosophy)
3. [High-Level Architecture](#3-high-level-architecture)
4. [Module Structure](#4-module-structure)
5. [Component Flow Diagrams](#5-component-flow-diagrams)
6. [Database Schema](#6-database-schema)
7. [API Design — OpenAPI Specs](#7-api-design--openapi-specs)
8. [Request / Response Contracts](#8-request--response-contracts)
9. [Security Design](#9-security-design)
10. [Caching Strategy](#10-caching-strategy)
11. [Event-Driven Architecture](#11-event-driven-architecture)
12. [OCR & Document Pipeline](#12-ocr--document-pipeline)
13. [ML Forecasting Pipeline](#13-ml-forecasting-pipeline)
14. [Scalability & Migration Path](#14-scalability--migration-path)
15. [Observability & Monitoring](#15-observability--monitoring)
16. [Deployment Architecture](#16-deployment-architecture)
17. [Configuration Reference](#17-configuration-reference)

---

## 1. Project Overview

**FinTrack** is a unified financial management platform serving both **individuals** and **companies** from a single deployable system. It is designed as a **Modular Monolith** — clean domain boundaries, zero inter-module direct coupling, and a database schema that supports future extraction into microservices without a single line of business logic changing.

### Feature Matrix

| # | Feature | Target | Module |
|---|---------|--------|--------|
| 1 | Smart Expense Management & Approvals | Company | `fintrack-expense` |
| 2 | Cash Flow Forecasting Dashboard | Company | `fintrack-cashflow` |
| 3 | Invoice & Accounts Payable Automation | Company | `fintrack-invoice` |
| 4 | Budget Variance Analyzer | Company | `fintrack-budget` |
| 5 | Vendor Spend Analytics | Company | `fintrack-vendor` |
| 6 | Personal Finance Tracker | Individual | `fintrack-personal` |
| 7 | Subscription Audit Tool | Individual | `fintrack-subscription` |
| 8 | Goal-Based Savings Planner | Individual | `fintrack-savings` |
| 9 | Bill Split & Shared Expense Manager | Individual | `fintrack-split` |
| 10 | Tax Deduction Tracker | Individual | `fintrack-tax` |

### Core Design Targets

| Concern | Target |
|---------|--------|
| Initial throughput | 100 req/s |
| Scale-out throughput | 10,000+ req/s (with horizontal scaling) |
| API latency (P99) | < 300ms |
| Availability | 99.9% uptime |
| Data durability | Zero loss (WAL + daily backups) |
| Auth model | JWT (stateless), Role-based |

---

## 2. Architecture Philosophy

### Why Modular Monolith First?

```
❌ Microservices Day 1 Problems:
   - Network latency between services
   - Distributed transaction complexity
   - Ops overhead: 12+ deployments, 12+ health checks
   - Premature optimization for a user base that doesn't exist yet

✅ Modular Monolith Advantages:
   - Single deployment, single database connection pool
   - In-process calls (no network hops within the app)
   - Easy to reason about, easy to debug
   - Modules are already isolated — extraction is mechanical later
```

### The Three Non-Negotiables

1. **No cross-module service calls** — modules communicate only via Spring `ApplicationEvent`
2. **Tenant isolation from day one** — every table has `org_id UUID NULL` — individuals are `org_id = null`
3. **Schema-per-module** — each module owns its PostgreSQL schema (e.g., `expense.*`, `invoice.*`) — future microservice extraction = point schema at new DB

---

## 3. High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                          CLIENT LAYER                               │
│                                                                     │
│   Flutter Mobile App          React Web App          Third-party    │
│   (iOS / Android)             (Dashboard)            (Webhooks)     │
└──────────────────────────────────┬──────────────────────────────────┘
                                   │ HTTPS / REST
                                   ▼
┌─────────────────────────────────────────────────────────────────────┐
│                         API GATEWAY LAYER                           │
│                                                                     │
│   ┌─────────────┐   ┌──────────────┐   ┌───────────────────────┐   │
│   │ Rate Limiter│   │  JWT Filter  │   │  Request ID / Tracing │   │
│   │ (Redis)     │   │  (Stateless) │   │  (MDC + TraceId)      │   │
│   └─────────────┘   └──────────────┘   └───────────────────────┘   │
│                                                                     │
│   ┌─────────────────────────────────────────────────────────────┐   │
│   │              Spring Boot Gateway / Dispatcher               │   │
│   └─────────────────────────────────────────────────────────────┘   │
└──────────────────────────────────┬──────────────────────────────────┘
                                   │
          ┌────────────────────────┼─────────────────────────┐
          ▼                        ▼                         ▼
┌─────────────────┐    ┌─────────────────────┐    ┌──────────────────┐
│  AUTH MODULE    │    │  DOMAIN MODULES      │    │  SHARED MODULES  │
│                 │    │                      │    │                  │
│  /auth/**       │    │  /api/v1/expenses    │    │  fintrack-ocr    │
│  JWT Issue      │    │  /api/v1/invoices    │    │  fintrack-report │
│  Refresh Token  │    │  /api/v1/budget      │    │  fintrack-notif  │
│  Role Mgmt      │    │  /api/v1/cashflow    │    │                  │
│                 │    │  /api/v1/personal    │    │  (No HTTP routes,│
│                 │    │  /api/v1/savings     │    │   internal only) │
│                 │    │  /api/v1/split       │    │                  │
│                 │    │  /api/v1/tax         │    │                  │
│                 │    │  /api/v1/vendor      │    │                  │
│                 │    │  /api/v1/subscription│    │                  │
└─────────────────┘    └─────────┬───────────┘    └──────────────────┘
                                 │ Spring ApplicationEvents
                                 ▼
┌─────────────────────────────────────────────────────────────────────┐
│                         INFRASTRUCTURE LAYER                        │
│                                                                     │
│  ┌──────────────┐  ┌──────────┐  ┌───────────┐  ┌──────────────┐  │
│  │  PostgreSQL  │  │  Redis   │  │  MinIO /  │  │  SMTP /      │  │
│  │  (Primary DB)│  │  (Cache) │  │  S3       │  │  Firebase    │  │
│  │              │  │          │  │  (Files)  │  │  (Notify)    │  │
│  └──────────────┘  └──────────┘  └───────────┘  └──────────────┘  │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 4. Module Structure

### Maven Multi-Module Layout

```
fintrack/
│
├── pom.xml                          ← Parent POM (dependency management)
│
├── fintrack-app/                    ← Spring Boot entry point
│   └── src/main/
│       ├── FinTrackApplication.java
│       └── resources/
│           ├── application.yml
│           ├── application-dev.yml
│           └── application-prod.yml
│
├── fintrack-common/                 ← Zero dependencies on other modules
│   └── src/main/java/
│       ├── dto/         ApiResponse, PageResponse, ErrorResponse
│       ├── exception/   GlobalExceptionHandler, BusinessException
│       ├── util/        DateUtil, CurrencyUtil, PaginationUtil
│       ├── audit/       AuditEntity (createdAt, updatedAt, createdBy)
│       └── security/    JwtUtil, SecurityContext
│
├── fintrack-auth/
│   └── src/main/java/
│       ├── controller/  AuthController, UserController
│       ├── service/     AuthService, TokenService, UserService
│       ├── entity/      User, Organization, Role, RefreshToken
│       └── repository/  UserRepository, OrgRepository
│
├── fintrack-expense/
│   └── src/main/java/
│       ├── controller/  ExpenseController, ApprovalController
│       ├── service/     ExpenseService, ApprovalWorkflowService
│       ├── entity/      Expense, ApprovalRequest, ExpensePolicy
│       ├── event/       ExpenseSubmittedEvent, ExpenseApprovedEvent
│       └── repository/
│
├── fintrack-invoice/
│   └── src/main/java/
│       ├── controller/  InvoiceController
│       ├── service/     InvoiceService, POMatchingService
│       ├── entity/      Invoice, PurchaseOrder, InvoiceLineItem
│       ├── event/       InvoiceCreatedEvent, InvoicePaidEvent
│       └── repository/
│
├── fintrack-budget/
│   └── src/main/java/
│       ├── controller/  BudgetController
│       ├── service/     BudgetService, VarianceService
│       ├── entity/      Budget, BudgetLineItem, BudgetPeriod
│       └── repository/
│
├── fintrack-cashflow/
│   └── src/main/java/
│       ├── controller/  CashFlowController
│       ├── service/     CashFlowService, ForecastService
│       ├── entity/      CashFlowEntry, ForecastSnapshot
│       └── repository/
│
├── fintrack-vendor/
│   └── src/main/java/
│       ├── controller/  VendorController
│       ├── service/     VendorService, SpendAnalyticsService
│       ├── entity/      Vendor, VendorContract
│       └── repository/
│
├── fintrack-personal/
│   └── src/main/java/
│       ├── controller/  TransactionController, AccountController
│       ├── service/     TransactionService, CategorizationService
│       ├── entity/      BankAccount, Transaction, Category
│       └── repository/
│
├── fintrack-subscription/
│   └── src/main/java/
│       ├── controller/  SubscriptionController
│       ├── service/     SubscriptionDetectionService, AuditService
│       ├── entity/      Subscription, SubscriptionAlert
│       └── repository/
│
├── fintrack-savings/
│   └── src/main/java/
│       ├── controller/  SavingsGoalController
│       ├── service/     SavingsGoalService, ProgressService
│       ├── entity/      SavingsGoal, SavingsContribution
│       └── repository/
│
├── fintrack-split/
│   └── src/main/java/
│       ├── controller/  SplitController
│       ├── service/     SplitService, SettlementService
│       ├── entity/      SplitGroup, SplitExpense, Settlement
│       └── repository/
│
├── fintrack-tax/
│   └── src/main/java/
│       ├── controller/  TaxController
│       ├── service/     TaxService, DeductionCategorizationService
│       ├── entity/      TaxDeduction, TaxYear
│       └── repository/
│
├── fintrack-ocr/                    ← Shared, no HTTP routes
│   └── src/main/java/
│       ├── service/     OcrService, DocumentParserService
│       └── model/       OcrResult, ParsedInvoice, ParsedReceipt
│
├── fintrack-report/                 ← Shared, no HTTP routes
│   └── src/main/java/
│       ├── service/     ReportService, PdfGeneratorService
│       └── template/    ExpenseReportTemplate, TaxSummaryTemplate
│
└── fintrack-notification/           ← Shared, no HTTP routes
    └── src/main/java/
        ├── listener/    ExpenseEventListener, InvoiceEventListener
        ├── service/     EmailService, PushNotificationService
        └── template/    EmailTemplates
```

---

## 5. Component Flow Diagrams

### 5.1 Authentication Flow

```
Client                  AuthController          AuthService            DB / Redis
  │                          │                      │                      │
  │── POST /auth/login ──────►│                      │                      │
  │   {email, password}      │── authenticate() ────►│                      │
  │                          │                      │── findByEmail() ─────►│
  │                          │                      │◄─ User entity ────────│
  │                          │                      │── bcrypt.verify()     │
  │                          │                      │── generateJWT()       │
  │                          │                      │── generateRefresh()   │
  │                          │                      │── saveRefresh() ─────►│ (Redis TTL 7d)
  │◄─ 200 {accessToken,      │◄─ TokenPair ─────────│                      │
  │        refreshToken,     │                      │                      │
  │        expiresIn}        │                      │                      │
  │                          │                      │                      │
  │── POST /auth/refresh ────►│                      │                      │
  │   {refreshToken}         │── refresh() ─────────►│                      │
  │                          │                      │── getRefresh() ──────►│ (Redis lookup)
  │                          │                      │◄─ valid/invalid ──────│
  │                          │                      │── issueNewAccessToken │
  │◄─ 200 {newAccessToken}   │◄─ Token ─────────────│                      │
```

### 5.2 Expense Submission & Approval Flow

```
Employee App        ExpenseController     ExpenseService      ApprovalService     EventBus
     │                    │                    │                    │                │
     │─ POST /expenses ──►│                    │                    │                │
     │  {amount,          │── createExpense() ►│                    │                │
     │   category,        │                    │── validatePolicy() │                │
     │   receiptFile}     │                    │── saveExpense()    │                │
     │                    │                    │                    │                │
     │                    │                    │  [if amount > policy threshold]     │
     │                    │                    │── createApproval()►│                │
     │                    │                    │                    │── assignApprover│
     │                    │                    │                    │                │
     │                    │                    │── publish(ExpenseSubmittedEvent) ──►│
     │                    │                    │                    │                │
     │◄─ 201 {expenseId,  │◄─ ExpenseResponse  │                    │                │
     │        status:PENDING}                  │                    │                │
     │                    │                    │                    │                │
     │  [Notification module listens]          │                    │                │
     │                    │                    │                    │◄─ listen event  │
     │                    │                    │                    │── sendEmail()   │
     │                    │                    │                    │   to approver   │
     │                    │                    │                    │                │
  Manager App             │                    │                    │                │
     │─ PATCH /expenses/{id}/approve ─────────►│                    │                │
     │                    │── approve() ────────────────────────────►│               │
     │                    │                    │                    │── updateStatus  │
     │                    │                    │                    │── publish(ApprovedEvent)►│
     │◄─ 200 {status:APPROVED}                 │                    │                │
```

### 5.3 Invoice OCR Pipeline Flow

```
User           InvoiceController    OcrService        InvoiceService     POMatchingService
  │                  │                  │                  │                   │
  │─ POST /invoices ►│                  │                  │                   │
  │  (PDF/Image)     │                  │                  │                   │
  │                  │── storeFile() ──►S3/MinIO           │                   │
  │                  │── extractText()─►│                  │                   │
  │                  │                  │── Tesseract/      │                   │
  │                  │                  │   AWS Textract    │                   │
  │                  │                  │── parseFields()   │                   │
  │                  │                  │  (vendor, amount, │                   │
  │                  │                  │   date, lineItems)│                   │
  │                  │◄── OcrResult ────│                  │                   │
  │                  │── createInvoice()──────────────────►│                   │
  │                  │                  │                  │── findMatchingPO()►│
  │                  │                  │                  │                   │── fuzzy match
  │                  │                  │                  │                   │   (vendor+amount)
  │                  │                  │                  │◄── POMatchResult──│
  │                  │                  │                  │── [if matched]     │
  │                  │                  │                  │   autoLinkPO()    │
  │◄─ 201 {invoiceId,│◄─ InvoiceResponse│                  │                   │
  │        poMatch,  │                  │                  │                   │
  │        ocrData}  │                  │                  │                   │
```

### 5.4 Personal Finance — Transaction Categorization Flow

```
User          TransactionController    TransactionService     CategorizationService
  │                  │                       │                        │
  │─ POST /personal/transactions ───────────►│                        │
  │  {amount, merchant,                      │── categorize() ────────►│
  │   date, description}                     │                        │── ruleEngine()
  │                  │                       │                        │   (merchant → category map)
  │                  │                       │                        │── [if no match]
  │                  │                       │                        │   mlClassify()
  │                  │                       │◄── CategoryResult ─────│
  │                  │                       │── saveTransaction()    │
  │                  │                       │── updateMonthlySpend() │
  │                  │                       │── checkBudgetAlerts()  │
  │◄─ 201 {txnId,    │◄── TransactionResponse│                        │
  │        category, │                       │                        │
  │        autoTagged}│                      │                        │
```

### 5.5 Bill Split Flow

```
User A          SplitController       SplitService        SettlementService
  │                  │                    │                     │
  │─ POST /split/groups ───────────────►  │                     │
  │  {name, members:[userB, userC]}       │                     │
  │◄─ 201 {groupId, inviteLink}           │                     │
  │                  │                    │                     │
  │─ POST /split/groups/{id}/expenses ──► │                     │
  │  {amount:300, desc, splitType:EQUAL}  │                     │
  │                  │── addExpense() ────►│                     │
  │                  │                    │── calculateShares() │
  │                  │                    │   [EQUAL: 100 each] │
  │                  │                    │── saveExpense()     │
  │                  │                    │── publish(SplitExpenseAdded)
  │◄─ 201 {shares:                        │                     │
  │    [A:100, B:100, C:100]}             │                     │
  │                  │                    │                     │
  │─ GET /split/groups/{id}/balances ───► │                     │
  │◄─ 200 {B owes A:100, C owes A:100}   │                     │
  │                  │                    │                     │
  User B             │                    │                     │
  │─ POST /split/groups/{id}/settle ────► │                     │
  │  {amount:100, to:userA}               │── settle() ─────────►│
  │                  │                    │                     │── recalculate()
  │◄─ 200 {settled, balances:[C owes 100]}│                     │
```

### 5.6 Cash Flow Forecasting Flow

```
Scheduler          CashFlowService       ForecastService        ML Service (Python)
     │                   │                    │                       │
     │─ @Scheduled(daily)│                    │                       │
     │─────────────────►│                    │                       │
     │                  │── fetchHistorical() │                       │
     │                  │   (last 90 days)    │                       │
     │                  │── runForecast() ────►│                       │
     │                  │                    │── POST /ml/forecast ──►│
     │                  │                    │   {timeSeries[]}       │── ARIMA / Prophet
     │                  │                    │◄── {predictions[30d]} ─│
     │                  │                    │── saveForecast()       │
     │                  │                    │── detectAnomalies()    │
     │                  │◄── ForecastResult──│                        │
     │                  │── [if low balance predicted]                │
     │                  │   publishAlert()                            │
```

---

## 6. Database Schema

### Schema Organization (PostgreSQL)

```sql
-- Each module owns one schema
CREATE SCHEMA auth;
CREATE SCHEMA expense;
CREATE SCHEMA invoice;
CREATE SCHEMA budget;
CREATE SCHEMA cashflow;
CREATE SCHEMA vendor;
CREATE SCHEMA personal;
CREATE SCHEMA subscription;
CREATE SCHEMA savings;
CREATE SCHEMA split;
CREATE SCHEMA tax;
CREATE SCHEMA notification;
```

---

### 6.1 Auth Schema

```sql
-- auth.organizations
CREATE TABLE auth.organizations (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    slug            VARCHAR(100) UNIQUE NOT NULL,           -- used in URLs
    industry        VARCHAR(100),
    subscription_tier VARCHAR(20) DEFAULT 'FREE',           -- FREE, PRO, ENTERPRISE
    max_users       INT DEFAULT 5,
    is_active       BOOLEAN DEFAULT TRUE,
    settings        JSONB DEFAULT '{}',                     -- feature flags per org
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

-- auth.users
CREATE TABLE auth.users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID REFERENCES auth.organizations(id) ON DELETE SET NULL,
    email           VARCHAR(255) UNIQUE NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    first_name      VARCHAR(100) NOT NULL,
    last_name       VARCHAR(100) NOT NULL,
    phone           VARCHAR(20),
    avatar_url      VARCHAR(500),
    user_type       VARCHAR(20) NOT NULL DEFAULT 'INDIVIDUAL', -- INDIVIDUAL, COMPANY_EMPLOYEE
    is_active       BOOLEAN DEFAULT TRUE,
    is_email_verified BOOLEAN DEFAULT FALSE,
    last_login_at   TIMESTAMPTZ,
    timezone        VARCHAR(50) DEFAULT 'UTC',
    currency        VARCHAR(3) DEFAULT 'USD',
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

-- auth.roles
CREATE TABLE auth.roles (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(50) UNIQUE NOT NULL,             -- INDIVIDUAL, ORG_ADMIN, ORG_MANAGER, ORG_EMPLOYEE, SYSTEM_ADMIN
    description     TEXT,
    permissions     JSONB DEFAULT '[]'                       -- array of permission strings
);

-- auth.user_roles  (many-to-many)
CREATE TABLE auth.user_roles (
    user_id         UUID REFERENCES auth.users(id) ON DELETE CASCADE,
    role_id         UUID REFERENCES auth.roles(id) ON DELETE CASCADE,
    org_id          UUID REFERENCES auth.organizations(id) ON DELETE CASCADE,
    assigned_at     TIMESTAMPTZ DEFAULT NOW(),
    assigned_by     UUID REFERENCES auth.users(id),
    PRIMARY KEY (user_id, role_id, org_id)
);

-- auth.refresh_tokens (also stored in Redis; DB is truth-of-record)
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

-- Indexes
CREATE INDEX idx_users_email ON auth.users(email);
CREATE INDEX idx_users_org_id ON auth.users(org_id);
CREATE INDEX idx_refresh_tokens_user_id ON auth.refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_token_hash ON auth.refresh_tokens(token_hash);
```

---

### 6.2 Expense Schema

```sql
-- expense.expense_policies
CREATE TABLE expense.expense_policies (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    max_amount      DECIMAL(15,2),                          -- above this requires approval
    allowed_categories JSONB DEFAULT '[]',                 -- ["TRAVEL","MEALS","OFFICE"]
    requires_receipt_above DECIMAL(15,2) DEFAULT 25.00,
    auto_approve_below DECIMAL(15,2) DEFAULT 10.00,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- expense.expenses
CREATE TABLE expense.expenses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID,                                   -- NULL for individuals
    user_id         UUID NOT NULL,
    policy_id       UUID REFERENCES expense.expense_policies(id),
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) NOT NULL DEFAULT 'USD',
    category        VARCHAR(100) NOT NULL,
    sub_category    VARCHAR(100),
    merchant        VARCHAR(255),
    description     TEXT,
    expense_date    DATE NOT NULL,
    receipt_url     VARCHAR(500),                          -- S3/MinIO path
    receipt_ocr_data JSONB,                               -- extracted OCR fields
    status          VARCHAR(30) NOT NULL DEFAULT 'DRAFT',  -- DRAFT, SUBMITTED, PENDING_APPROVAL, APPROVED, REJECTED, REIMBURSED
    reimbursable    BOOLEAN DEFAULT TRUE,
    project_code    VARCHAR(100),                          -- for cost center allocation
    cost_center     VARCHAR(100),
    tags            VARCHAR(255)[],
    metadata        JSONB DEFAULT '{}',
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

-- expense.approval_requests
CREATE TABLE expense.approval_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id      UUID NOT NULL REFERENCES expense.expenses(id),
    approver_id     UUID NOT NULL,
    submitter_id    UUID NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- PENDING, APPROVED, REJECTED
    comments        TEXT,
    decided_at      TIMESTAMPTZ,
    escalated_at    TIMESTAMPTZ,
    escalated_to    UUID,
    sequence_order  INT DEFAULT 1,                         -- for multi-level approval
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- expense.expense_audit_log (immutable log)
CREATE TABLE expense.expense_audit_log (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id      UUID NOT NULL,
    actor_id        UUID NOT NULL,
    action          VARCHAR(50) NOT NULL,                  -- CREATED, SUBMITTED, APPROVED, REJECTED, EDITED
    old_values      JSONB,
    new_values      JSONB,
    ip_address      INET,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_expenses_user_id ON expense.expenses(user_id);
CREATE INDEX idx_expenses_org_id ON expense.expenses(org_id);
CREATE INDEX idx_expenses_status ON expense.expenses(status);
CREATE INDEX idx_expenses_date ON expense.expenses(expense_date);
CREATE INDEX idx_expenses_category ON expense.expenses(category);
CREATE INDEX idx_approval_approver ON expense.approval_requests(approver_id, status);
```

---

### 6.3 Invoice Schema

```sql
-- invoice.vendors (also referenced by fintrack-vendor module via org_id)
CREATE TABLE invoice.vendors (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    email           VARCHAR(255),
    phone           VARCHAR(20),
    address         JSONB,                                 -- {street, city, state, zip, country}
    tax_id          VARCHAR(50),
    payment_terms   INT DEFAULT 30,                        -- days
    bank_details    JSONB,                                 -- encrypted at app layer
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- invoice.purchase_orders
CREATE TABLE invoice.purchase_orders (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID NOT NULL,
    vendor_id       UUID REFERENCES invoice.vendors(id),
    po_number       VARCHAR(100) UNIQUE NOT NULL,
    total_amount    DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(30) DEFAULT 'OPEN',            -- OPEN, PARTIALLY_MATCHED, FULLY_MATCHED, CLOSED
    issue_date      DATE NOT NULL,
    expiry_date     DATE,
    description     TEXT,
    line_items      JSONB NOT NULL,                        -- [{desc, qty, unit_price, total}]
    created_by      UUID NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- invoice.invoices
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
    status          VARCHAR(30) DEFAULT 'RECEIVED',        -- RECEIVED, PROCESSING, MATCHED, APPROVED, PAID, DISPUTED
    invoice_date    DATE NOT NULL,
    due_date        DATE,
    paid_date       DATE,
    document_url    VARCHAR(500),
    ocr_extracted   JSONB,                                 -- raw OCR output
    ocr_confidence  DECIMAL(5,2),                         -- 0-100 confidence score
    line_items      JSONB,
    notes           TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(org_id, invoice_number)
);

-- Indexes
CREATE INDEX idx_invoices_org_id ON invoice.invoices(org_id);
CREATE INDEX idx_invoices_vendor_id ON invoice.invoices(vendor_id);
CREATE INDEX idx_invoices_status ON invoice.invoices(status);
CREATE INDEX idx_invoices_due_date ON invoice.invoices(due_date);
CREATE INDEX idx_po_org_id ON invoice.purchase_orders(org_id);
```

---

### 6.4 Budget Schema

```sql
-- budget.budgets
CREATE TABLE budget.budgets (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id          UUID,
    user_id         UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    period_type     VARCHAR(20) NOT NULL,                  -- MONTHLY, QUARTERLY, ANNUAL, CUSTOM
    start_date      DATE NOT NULL,
    end_date        DATE NOT NULL,
    total_amount    DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(20) DEFAULT 'ACTIVE',          -- ACTIVE, DRAFT, ARCHIVED
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- budget.budget_line_items
CREATE TABLE budget.budget_line_items (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id       UUID NOT NULL REFERENCES budget.budgets(id) ON DELETE CASCADE,
    category        VARCHAR(100) NOT NULL,
    planned_amount  DECIMAL(15,2) NOT NULL,
    actual_amount   DECIMAL(15,2) DEFAULT 0,               -- updated by event listeners
    variance        DECIMAL(15,2) GENERATED ALWAYS AS (actual_amount - planned_amount) STORED,
    variance_pct    DECIMAL(8,4) GENERATED ALWAYS AS (
                        CASE WHEN planned_amount = 0 THEN 0
                        ELSE ((actual_amount - planned_amount) / planned_amount) * 100 END
                    ) STORED,
    alert_threshold_pct DECIMAL(5,2) DEFAULT 80.0,        -- alert at 80% utilization
    notes           TEXT
);

-- budget.budget_snapshots (daily snapshot for trend analysis)
CREATE TABLE budget.budget_snapshots (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id       UUID NOT NULL REFERENCES budget.budgets(id),
    snapshot_date   DATE NOT NULL,
    total_spent     DECIMAL(15,2) NOT NULL,
    by_category     JSONB NOT NULL,                        -- {category: amount}
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(budget_id, snapshot_date)
);

CREATE INDEX idx_budget_user_id ON budget.budgets(user_id);
CREATE INDEX idx_budget_org_id ON budget.budgets(org_id);
CREATE INDEX idx_budget_line_budget_id ON budget.budget_line_items(budget_id);
```

---

### 6.5 Personal Finance Schema

```sql
-- personal.bank_accounts
CREATE TABLE personal.bank_accounts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    account_name    VARCHAR(255) NOT NULL,
    institution     VARCHAR(255),
    account_type    VARCHAR(30) NOT NULL,                  -- CHECKING, SAVINGS, CREDIT, INVESTMENT
    account_number_masked VARCHAR(10),                    -- last 4 digits only
    currency        VARCHAR(3) DEFAULT 'USD',
    current_balance DECIMAL(15,2),
    balance_as_of   TIMESTAMPTZ,
    is_active       BOOLEAN DEFAULT TRUE,
    color           VARCHAR(7),                            -- hex color for UI
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- personal.categories
CREATE TABLE personal.categories (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID,                                  -- NULL = system default
    name            VARCHAR(100) NOT NULL,
    parent_id       UUID REFERENCES personal.categories(id),
    icon            VARCHAR(50),
    color           VARCHAR(7),
    type            VARCHAR(20) NOT NULL,                  -- INCOME, EXPENSE, TRANSFER
    is_system       BOOLEAN DEFAULT FALSE,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- personal.transactions
CREATE TABLE personal.transactions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    account_id      UUID REFERENCES personal.bank_accounts(id),
    category_id     UUID REFERENCES personal.categories(id),
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    type            VARCHAR(20) NOT NULL,                  -- INCOME, EXPENSE, TRANSFER
    merchant        VARCHAR(255),
    description     TEXT,
    notes           TEXT,
    transaction_date DATE NOT NULL,
    is_recurring    BOOLEAN DEFAULT FALSE,
    receipt_url     VARCHAR(500),
    tags            VARCHAR(100)[],
    is_excluded_from_budget BOOLEAN DEFAULT FALSE,
    external_ref    VARCHAR(255),                          -- bank reference ID
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_txn_user_id ON personal.transactions(user_id);
CREATE INDEX idx_txn_date ON personal.transactions(transaction_date);
CREATE INDEX idx_txn_category ON personal.transactions(category_id);
CREATE INDEX idx_txn_account ON personal.transactions(account_id);
```

---

### 6.6 Savings Schema

```sql
-- savings.savings_goals
CREATE TABLE savings.savings_goals (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    target_amount   DECIMAL(15,2) NOT NULL,
    current_amount  DECIMAL(15,2) DEFAULT 0,
    target_date     DATE,
    currency        VARCHAR(3) DEFAULT 'USD',
    status          VARCHAR(20) DEFAULT 'ACTIVE',          -- ACTIVE, COMPLETED, PAUSED, ABANDONED
    icon            VARCHAR(50),
    color           VARCHAR(7),
    monthly_target  DECIMAL(15,2),                        -- calculated or user-set
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

-- savings.contributions
CREATE TABLE savings.contributions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    goal_id         UUID NOT NULL REFERENCES savings.savings_goals(id) ON DELETE CASCADE,
    amount          DECIMAL(15,2) NOT NULL,
    notes           TEXT,
    contribution_date DATE NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_goals_user_id ON savings.savings_goals(user_id);
```

---

### 6.7 Split Schema

```sql
-- split.groups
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

-- split.group_members
CREATE TABLE split.group_members (
    group_id        UUID REFERENCES split.groups(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL,
    nickname        VARCHAR(100),
    joined_at       TIMESTAMPTZ DEFAULT NOW(),
    is_active       BOOLEAN DEFAULT TRUE,
    PRIMARY KEY(group_id, user_id)
);

-- split.split_expenses
CREATE TABLE split.split_expenses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id        UUID NOT NULL REFERENCES split.groups(id),
    paid_by         UUID NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    description     VARCHAR(500) NOT NULL,
    expense_date    DATE NOT NULL,
    split_type      VARCHAR(20) DEFAULT 'EQUAL',           -- EQUAL, EXACT, PERCENTAGE, SHARES
    receipt_url     VARCHAR(500),
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- split.expense_shares
CREATE TABLE split.expense_shares (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id      UUID NOT NULL REFERENCES split.split_expenses(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL,
    amount_owed     DECIMAL(15,2) NOT NULL,
    is_settled      BOOLEAN DEFAULT FALSE,
    settled_at      TIMESTAMPTZ
);

-- split.settlements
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
```

---

### 6.8 Tax Schema

```sql
-- tax.tax_years
CREATE TABLE tax.tax_years (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    org_id          UUID,
    year            INT NOT NULL,
    country         VARCHAR(3) DEFAULT 'US',
    filing_status   VARCHAR(30),                           -- SINGLE, MARRIED_JOINT, etc.
    status          VARCHAR(20) DEFAULT 'IN_PROGRESS',     -- IN_PROGRESS, FILED, ARCHIVED
    notes           TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(user_id, year)
);

-- tax.deductions
CREATE TABLE tax.deductions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tax_year_id     UUID NOT NULL REFERENCES tax.tax_years(id),
    user_id         UUID NOT NULL,
    category        VARCHAR(100) NOT NULL,                 -- HOME_OFFICE, MEDICAL, CHARITABLE, BUSINESS_EXPENSE
    sub_category    VARCHAR(100),
    amount          DECIMAL(15,2) NOT NULL,
    description     TEXT,
    document_url    VARCHAR(500),
    deduction_date  DATE NOT NULL,
    is_verified     BOOLEAN DEFAULT FALSE,
    source_txn_id   UUID,                                  -- linked personal.transactions.id
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_deductions_tax_year ON tax.deductions(tax_year_id);
CREATE INDEX idx_deductions_user ON tax.deductions(user_id);
```

---

### 6.9 Subscription Schema

```sql
-- subscription.subscriptions
CREATE TABLE subscription.subscriptions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    provider        VARCHAR(255),
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3) DEFAULT 'USD',
    billing_cycle   VARCHAR(20) NOT NULL,                  -- MONTHLY, QUARTERLY, ANNUAL
    next_billing_date DATE,
    category        VARCHAR(100),
    status          VARCHAR(20) DEFAULT 'ACTIVE',          -- ACTIVE, CANCELLED, PAUSED
    auto_detected   BOOLEAN DEFAULT FALSE,
    detection_confidence DECIMAL(5,2),
    source_txn_ids  UUID[],
    notes           TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_sub_user_id ON subscription.subscriptions(user_id);
CREATE INDEX idx_sub_next_billing ON subscription.subscriptions(next_billing_date, status);
```

---

## 7. API Design — OpenAPI Specs

### Base URL

```
Production:  https://api.fintrack.app/api/v1
Staging:     https://staging-api.fintrack.app/api/v1
Local:       http://localhost:8080/api/v1
```

### Standard Response Envelope

Every API response is wrapped in a consistent envelope:

```yaml
# Success
{
  "success": true,
  "data": { ... },
  "meta": {
    "requestId": "uuid",
    "timestamp": "ISO8601",
    "version": "1.0"
  }
}

# Paginated Success
{
  "success": true,
  "data": [ ... ],
  "pagination": {
    "page": 0,
    "size": 20,
    "totalElements": 150,
    "totalPages": 8,
    "hasNext": true,
    "hasPrevious": false
  },
  "meta": { "requestId": "uuid", "timestamp": "ISO8601" }
}

# Error
{
  "success": false,
  "error": {
    "code": "EXPENSE_NOT_FOUND",
    "message": "Expense with id 'xxx' not found",
    "details": [ { "field": "expenseId", "issue": "not found" } ]
  },
  "meta": { "requestId": "uuid", "timestamp": "ISO8601" }
}
```

---

### 7.1 Auth API

```yaml
openapi: 3.0.3
info:
  title: FinTrack Auth API
  version: 1.0.0

paths:

  /auth/register:
    post:
      summary: Register individual user or create organization + admin
      tags: [Auth]
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/RegisterRequest'
      responses:
        '201':
          description: User registered
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/AuthResponse'
        '409':
          description: Email already registered

  /auth/login:
    post:
      summary: Authenticate and receive tokens
      tags: [Auth]
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/LoginRequest'
      responses:
        '200':
          description: Login successful
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/AuthResponse'
        '401':
          description: Invalid credentials

  /auth/refresh:
    post:
      summary: Refresh access token
      tags: [Auth]
      requestBody:
        required: true
        content:
          application/json:
            schema:
              type: object
              properties:
                refreshToken: { type: string }
      responses:
        '200':
          description: New access token issued

  /auth/logout:
    post:
      summary: Revoke refresh token
      tags: [Auth]
      security:
        - BearerAuth: []
      responses:
        '204':
          description: Logged out

  /auth/me:
    get:
      summary: Get current user profile
      tags: [Auth]
      security:
        - BearerAuth: []
      responses:
        '200':
          description: User profile

components:
  schemas:
    RegisterRequest:
      type: object
      required: [email, password, firstName, lastName, userType]
      properties:
        email:        { type: string, format: email }
        password:     { type: string, minLength: 8 }
        firstName:    { type: string }
        lastName:     { type: string }
        phone:        { type: string }
        userType:     { type: string, enum: [INDIVIDUAL, COMPANY_ADMIN] }
        orgName:      { type: string, description: "Required if userType=COMPANY_ADMIN" }
        industry:     { type: string }

    LoginRequest:
      type: object
      required: [email, password]
      properties:
        email:    { type: string }
        password: { type: string }
        deviceInfo: { type: string }

    AuthResponse:
      type: object
      properties:
        accessToken:  { type: string }
        refreshToken: { type: string }
        expiresIn:    { type: integer, description: "seconds" }
        tokenType:    { type: string, default: "Bearer" }
        user:
          $ref: '#/components/schemas/UserProfile'

    UserProfile:
      type: object
      properties:
        id:         { type: string, format: uuid }
        email:      { type: string }
        firstName:  { type: string }
        lastName:   { type: string }
        userType:   { type: string }
        orgId:      { type: string, format: uuid, nullable: true }
        roles:      { type: array, items: { type: string } }
        currency:   { type: string }
        timezone:   { type: string }

  securitySchemes:
    BearerAuth:
      type: http
      scheme: bearer
      bearerFormat: JWT
```

---

### 7.2 Expense API

```yaml
paths:

  /expenses:
    get:
      summary: List expenses (paginated, filterable)
      tags: [Expenses]
      security: [BearerAuth: []]
      parameters:
        - name: status
          in: query
          schema: { type: string, enum: [DRAFT, SUBMITTED, PENDING_APPROVAL, APPROVED, REJECTED, REIMBURSED] }
        - name: category
          in: query
          schema: { type: string }
        - name: fromDate
          in: query
          schema: { type: string, format: date }
        - name: toDate
          in: query
          schema: { type: string, format: date }
        - name: minAmount
          in: query
          schema: { type: number }
        - name: maxAmount
          in: query
          schema: { type: number }
        - name: page
          in: query
          schema: { type: integer, default: 0 }
        - name: size
          in: query
          schema: { type: integer, default: 20, maximum: 100 }
        - name: sort
          in: query
          schema: { type: string, default: "expenseDate,desc" }
      responses:
        '200':
          description: Paginated expense list

    post:
      summary: Create expense
      tags: [Expenses]
      security: [BearerAuth: []]
      requestBody:
        required: true
        content:
          multipart/form-data:
            schema:
              $ref: '#/components/schemas/CreateExpenseRequest'
      responses:
        '201':
          description: Expense created
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ExpenseResponse'

  /expenses/{id}:
    get:
      summary: Get expense by ID
      tags: [Expenses]
      security: [BearerAuth: []]
      parameters:
        - name: id
          in: path
          required: true
          schema: { type: string, format: uuid }
      responses:
        '200':
          description: Expense detail
        '404':
          description: Not found

    put:
      summary: Update expense (only DRAFT status)
      tags: [Expenses]
      security: [BearerAuth: []]

    delete:
      summary: Delete expense (only DRAFT status)
      tags: [Expenses]
      security: [BearerAuth: []]

  /expenses/{id}/submit:
    post:
      summary: Submit expense for approval
      tags: [Expenses]
      security: [BearerAuth: []]
      responses:
        '200':
          description: Submitted

  /expenses/{id}/approve:
    patch:
      summary: Approve expense (MANAGER/ADMIN only)
      tags: [Expenses]
      security: [BearerAuth: []]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              properties:
                comments: { type: string }
      responses:
        '200':
          description: Approved

  /expenses/{id}/reject:
    patch:
      summary: Reject expense (MANAGER/ADMIN only)
      tags: [Expenses]
      security: [BearerAuth: []]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [reason]
              properties:
                reason: { type: string }
      responses:
        '200':
          description: Rejected

  /expenses/reports/summary:
    get:
      summary: Expense summary by period
      tags: [Expenses]
      security: [BearerAuth: []]
      parameters:
        - name: period
          in: query
          schema: { type: string, enum: [CURRENT_MONTH, LAST_MONTH, LAST_3_MONTHS, CURRENT_YEAR, CUSTOM] }
        - name: groupBy
          in: query
          schema: { type: string, enum: [CATEGORY, DEPARTMENT, EMPLOYEE, MONTH] }
      responses:
        '200':
          description: Expense summary

components:
  schemas:
    CreateExpenseRequest:
      type: object
      required: [amount, category, expenseDate]
      properties:
        amount:         { type: number, minimum: 0.01 }
        currency:       { type: string, default: "USD" }
        category:       { type: string }
        subCategory:    { type: string }
        merchant:       { type: string }
        description:    { type: string }
        expenseDate:    { type: string, format: date }
        reimbursable:   { type: boolean, default: true }
        projectCode:    { type: string }
        costCenter:     { type: string }
        tags:           { type: array, items: { type: string } }
        receipt:        { type: string, format: binary, description: "Receipt image/PDF" }

    ExpenseResponse:
      type: object
      properties:
        id:             { type: string, format: uuid }
        amount:         { type: number }
        currency:       { type: string }
        category:       { type: string }
        merchant:       { type: string }
        description:    { type: string }
        expenseDate:    { type: string, format: date }
        status:         { type: string }
        reimbursable:   { type: boolean }
        receiptUrl:     { type: string, nullable: true }
        approvalStatus: { type: string, nullable: true }
        createdAt:      { type: string, format: date-time }
```

---

### 7.3 Invoice API

```yaml
paths:

  /invoices:
    get:
      summary: List invoices
      tags: [Invoices]
      security: [BearerAuth: []]
      parameters:
        - name: status
          in: query
          schema: { type: string, enum: [RECEIVED, PROCESSING, MATCHED, APPROVED, PAID, DISPUTED] }
        - name: vendorId
          in: query
          schema: { type: string, format: uuid }
        - name: fromDueDate
          in: query
          schema: { type: string, format: date }
        - name: toDueDate
          in: query
          schema: { type: string, format: date }
        - name: page
          in: query
          schema: { type: integer, default: 0 }

    post:
      summary: Upload and process invoice (OCR)
      tags: [Invoices]
      security: [BearerAuth: []]
      requestBody:
        content:
          multipart/form-data:
            schema:
              type: object
              required: [document]
              properties:
                document: { type: string, format: binary }
                vendorId: { type: string, format: uuid }
                notes:    { type: string }

  /invoices/{id}:
    get:
      summary: Get invoice detail with OCR data
      tags: [Invoices]

    patch:
      summary: Update invoice fields (correct OCR errors)
      tags: [Invoices]

  /invoices/{id}/match-po:
    post:
      summary: Manually match invoice to PO
      tags: [Invoices]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [poId]
              properties:
                poId: { type: string, format: uuid }

  /invoices/{id}/approve:
    post:
      summary: Approve invoice for payment
      tags: [Invoices]

  /invoices/{id}/pay:
    post:
      summary: Mark invoice as paid
      tags: [Invoices]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [paidDate, paymentReference]
              properties:
                paidDate:         { type: string, format: date }
                paymentReference: { type: string }
                amount:           { type: number }
```

---

### 7.4 Budget API

```yaml
paths:

  /budgets:
    get:
      summary: List budgets
      tags: [Budget]
    post:
      summary: Create budget
      tags: [Budget]
      requestBody:
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/CreateBudgetRequest'

  /budgets/{id}:
    get:
      summary: Get budget with variance analysis
      tags: [Budget]
    put:
      summary: Update budget
      tags: [Budget]

  /budgets/{id}/variance:
    get:
      summary: Get real-time variance report
      tags: [Budget]
      parameters:
        - name: asOf
          in: query
          schema: { type: string, format: date }
      responses:
        '200':
          description: Variance breakdown by category

components:
  schemas:
    CreateBudgetRequest:
      type: object
      required: [name, periodType, startDate, endDate, lineItems]
      properties:
        name:       { type: string }
        periodType: { type: string, enum: [MONTHLY, QUARTERLY, ANNUAL, CUSTOM] }
        startDate:  { type: string, format: date }
        endDate:    { type: string, format: date }
        currency:   { type: string, default: USD }
        lineItems:
          type: array
          items:
            type: object
            required: [category, plannedAmount]
            properties:
              category:           { type: string }
              plannedAmount:      { type: number }
              alertThresholdPct:  { type: number, default: 80 }
```

---

### 7.5 Personal Finance API

```yaml
paths:

  /personal/accounts:
    get:
      summary: List bank accounts
      tags: [Personal Finance]
    post:
      summary: Add bank account
      tags: [Personal Finance]

  /personal/transactions:
    get:
      summary: List transactions (filterable)
      tags: [Personal Finance]
      parameters:
        - name: accountId
          in: query
          schema: { type: string, format: uuid }
        - name: categoryId
          in: query
          schema: { type: string, format: uuid }
        - name: type
          in: query
          schema: { type: string, enum: [INCOME, EXPENSE, TRANSFER] }
        - name: fromDate
          in: query
          schema: { type: string, format: date }
        - name: toDate
          in: query
          schema: { type: string, format: date }
        - name: search
          in: query
          schema: { type: string }

    post:
      summary: Add transaction (manual)
      tags: [Personal Finance]

  /personal/transactions/bulk:
    post:
      summary: Bulk import transactions (CSV / bank export)
      tags: [Personal Finance]
      requestBody:
        content:
          multipart/form-data:
            schema:
              type: object
              properties:
                file: { type: string, format: binary }
                format: { type: string, enum: [CSV, OFX, QFX] }

  /personal/summary:
    get:
      summary: Monthly spending summary with category breakdown
      tags: [Personal Finance]
      parameters:
        - name: month
          in: query
          schema: { type: string, example: "2024-03" }

  /personal/categories:
    get:
      summary: List categories (system + user-defined)
      tags: [Personal Finance]
    post:
      summary: Create custom category
      tags: [Personal Finance]
```

---

### 7.6 Savings Goals API

```yaml
paths:

  /savings/goals:
    get:
      summary: List savings goals
      tags: [Savings]
    post:
      summary: Create savings goal
      tags: [Savings]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [name, targetAmount]
              properties:
                name:         { type: string }
                description:  { type: string }
                targetAmount: { type: number }
                targetDate:   { type: string, format: date }
                currency:     { type: string, default: USD }
                icon:         { type: string }
                color:        { type: string }

  /savings/goals/{id}:
    get:
      summary: Goal detail with progress and projections
      tags: [Savings]

  /savings/goals/{id}/contribute:
    post:
      summary: Add contribution to goal
      tags: [Savings]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [amount]
              properties:
                amount:           { type: number }
                notes:            { type: string }
                contributionDate: { type: string, format: date }
```

---

### 7.7 Bill Split API

```yaml
paths:

  /split/groups:
    get:
      summary: List split groups
      tags: [Bill Split]
    post:
      summary: Create split group
      tags: [Bill Split]

  /split/groups/{id}/members:
    post:
      summary: Add member to group
      tags: [Bill Split]

  /split/groups/{id}/expenses:
    get:
      summary: List group expenses
      tags: [Bill Split]
    post:
      summary: Add expense to group
      tags: [Bill Split]
      requestBody:
        content:
          application/json:
            schema:
              type: object
              required: [amount, description, expenseDate, splitType]
              properties:
                amount:       { type: number }
                description:  { type: string }
                expenseDate:  { type: string, format: date }
                splitType:    { type: string, enum: [EQUAL, EXACT, PERCENTAGE, SHARES] }
                shares:
                  type: array
                  description: "Required for EXACT/PERCENTAGE/SHARES split"
                  items:
                    type: object
                    properties:
                      userId: { type: string, format: uuid }
                      value:  { type: number }

  /split/groups/{id}/balances:
    get:
      summary: Get current balances (who owes whom)
      tags: [Bill Split]

  /split/groups/{id}/settle:
    post:
      summary: Record a settlement payment
      tags: [Bill Split]
```

---

### 7.8 Tax Tracker API

```yaml
paths:

  /tax/years:
    get:
      summary: List tax years
      tags: [Tax]
    post:
      summary: Create tax year
      tags: [Tax]

  /tax/years/{year}/deductions:
    get:
      summary: List deductions for year
      tags: [Tax]
      parameters:
        - name: category
          in: query
          schema: { type: string }
    post:
      summary: Add deduction
      tags: [Tax]
      requestBody:
        content:
          multipart/form-data:
            schema:
              type: object
              required: [category, amount, deductionDate]
              properties:
                category:       { type: string }
                subCategory:    { type: string }
                amount:         { type: number }
                description:    { type: string }
                deductionDate:  { type: string, format: date }
                document:       { type: string, format: binary }
                sourceTxnId:    { type: string, format: uuid }

  /tax/years/{year}/summary:
    get:
      summary: Tax deduction summary with category totals
      tags: [Tax]

  /tax/years/{year}/report:
    get:
      summary: Download tax deduction report (PDF/XLSX)
      tags: [Tax]
      parameters:
        - name: format
          in: query
          schema: { type: string, enum: [PDF, XLSX] }
```

---

## 8. Request / Response Contracts

### 8.1 Error Codes Reference

| Code | HTTP | Description |
|------|------|-------------|
| `VALIDATION_ERROR` | 400 | Request body validation failed |
| `AUTHENTICATION_REQUIRED` | 401 | Missing or invalid token |
| `TOKEN_EXPIRED` | 401 | JWT has expired |
| `FORBIDDEN` | 403 | Insufficient permissions for this resource |
| `RESOURCE_NOT_FOUND` | 404 | Entity does not exist |
| `DUPLICATE_RESOURCE` | 409 | Unique constraint violation |
| `BUDGET_EXCEEDED` | 422 | Operation would exceed budget limit |
| `INVALID_STATE_TRANSITION` | 422 | e.g., approving an already-rejected expense |
| `OCR_PROCESSING_FAILED` | 422 | Could not extract data from document |
| `PO_MISMATCH` | 422 | Invoice amount does not match PO |
| `RATE_LIMIT_EXCEEDED` | 429 | Too many requests |
| `INTERNAL_ERROR` | 500 | Unexpected server error |

### 8.2 Pagination Contract

All list endpoints accept:

```
GET /expenses?page=0&size=20&sort=expenseDate,desc&sort=amount,asc
```

Response includes:
```json
{
  "pagination": {
    "page": 0,
    "size": 20,
    "totalElements": 243,
    "totalPages": 13,
    "hasNext": true,
    "hasPrevious": false,
    "first": true,
    "last": false
  }
}
```

### 8.3 Idempotency

All POST endpoints accept an optional `Idempotency-Key` header:

```
POST /expenses
Idempotency-Key: client-generated-uuid-here
```

The server stores the response for 24 hours. Duplicate requests with the same key return the cached response without re-executing the business logic.

---

## 9. Security Design

### 9.1 JWT Structure

```
Header: { alg: HS256, typ: JWT }

Payload: {
  sub:      "user-uuid",
  email:    "user@example.com",
  orgId:    "org-uuid-or-null",
  roles:    ["ORG_ADMIN", "INDIVIDUAL"],
  type:     "ACCESS",            // ACCESS or REFRESH
  iat:      1700000000,
  exp:      1700003600           // 1hr for access token
}
```

### 9.2 Token Lifecycle

```
Access Token:   1 hour  (stored in-memory on client)
Refresh Token:  7 days  (stored in Redis + DB, httpOnly cookie or secure storage)
Token Rotation: On every refresh, old refresh token is invalidated
```

### 9.3 Role-Based Access Control

```
SYSTEM_ADMIN    → All resources across all orgs
ORG_ADMIN       → Full control within their org
ORG_MANAGER     → Approve expenses, view reports for their team
ORG_EMPLOYEE    → Submit own expenses, view own data
INDIVIDUAL      → Full access to own personal finance data
```

### 9.4 Data Isolation

```java
// Every service method is scoped by the authenticated user
// Base query always includes: WHERE user_id = :currentUser AND (org_id = :currentOrg OR org_id IS NULL)

@Component
public class SecurityContext {
    public UUID currentUserId() { ... }
    public UUID currentOrgId() { ... }        // null for individuals
    public boolean hasRole(String role) { ... }
    public boolean canApprove() { ... }
}
```

### 9.5 API Rate Limiting

```yaml
Rate limits (per user per minute):
  General endpoints:    60 req/min
  Auth endpoints:       10 req/min
  OCR/File upload:      5 req/min
  Report generation:    3 req/min
  Bulk import:          2 req/min
```

Implemented via Redis sliding window counter:
```
Key: rate:{userId}:{endpoint-group}:{minute-window}
TTL: 60 seconds
```

---

## 10. Caching Strategy

### Cache Layers

```
L1: Spring @Cacheable (JVM heap, Caffeine)
    → User profile, roles, org settings
    → TTL: 5 minutes
    → Evict on: profile update, role change

L2: Redis (distributed)
    → Budget summaries, expense totals by month
    → Tax summary by year
    → Subscription list
    → TTL: 15-30 minutes
    → Evict on: write operations in that domain
```

### Redis Key Patterns

```
fintrack:user:{userId}:profile          TTL: 300s
fintrack:user:{userId}:budget-summary   TTL: 900s
fintrack:org:{orgId}:expense-summary    TTL: 600s
fintrack:user:{userId}:tax-summary:{year} TTL: 3600s
fintrack:rate:{userId}:{group}:{window} TTL: 60s
fintrack:idempotency:{key}             TTL: 86400s
```

---

## 11. Event-Driven Architecture

### Event Catalog

All events use Spring `ApplicationEvent`. Future Kafka migration = replace publisher/listener with Kafka template.

```java
// Event hierarchy
FinTrackEvent (base)
  ├── ExpenseSubmittedEvent    { expenseId, userId, orgId, amount, category }
  ├── ExpenseApprovedEvent     { expenseId, userId, approvedBy, amount }
  ├── ExpenseRejectedEvent     { expenseId, userId, rejectedBy, reason }
  ├── InvoiceCreatedEvent      { invoiceId, orgId, vendorId, amount }
  ├── InvoiceMatchedEvent      { invoiceId, poId, orgId }
  ├── InvoiceDueEvent          { invoiceId, orgId, daysUntilDue }
  ├── BudgetAlertEvent         { budgetId, userId, category, utilizationPct }
  ├── SavingsGoalReachedEvent  { goalId, userId, goalName }
  ├── SubscriptionDetectedEvent { subscriptionId, userId, name, amount }
  └── SplitExpenseAddedEvent   { expenseId, groupId, paidBy, shares[] }
```

### Event Listeners (Notification Module)

```
ExpenseSubmittedEvent    → Email to approver(s)
ExpenseApprovedEvent     → Email + Push to submitter
ExpenseRejectedEvent     → Email + Push to submitter with reason
InvoiceDueEvent          → Email to AP team (3 days before due)
BudgetAlertEvent         → Push notification to user
SavingsGoalReachedEvent  → Congratulatory email + push
SubscriptionDetectedEvent → In-app notification to review
```

---

## 12. OCR & Document Pipeline

### Supported Formats
- PDF (single and multi-page)
- JPEG, PNG, WEBP (receipt images)
- TIFF (scanned documents)

### Pipeline Steps

```
1. File Upload        → Validate type, size (max 10MB), virus scan
2. Store in S3/MinIO  → Generate unique key: {orgId}/{year}/{month}/{uuid}.{ext}
3. OCR Extraction     → Tesseract (local) or AWS Textract (cloud)
4. Field Parsing      → Extract: vendor, amount, date, line items, tax, invoice number
5. Confidence Score   → 0-100% per field
6. Return OcrResult   → Auto-fill form + highlight low-confidence fields
7. User Correction    → Low confidence fields flagged for manual review
8. Store Final Data   → Save corrected data to invoice/expense record
```

### OcrResult Model

```json
{
  "documentUrl": "s3://fintrack/org-id/2024/03/uuid.pdf",
  "overallConfidence": 87.5,
  "fields": {
    "vendorName":     { "value": "Acme Corp",    "confidence": 95.2 },
    "totalAmount":    { "value": 1250.00,         "confidence": 99.1 },
    "invoiceNumber":  { "value": "INV-2024-0391", "confidence": 91.4 },
    "invoiceDate":    { "value": "2024-03-15",    "confidence": 88.7 },
    "dueDate":        { "value": "2024-04-15",    "confidence": 82.3 },
    "taxAmount":      { "value": 112.50,          "confidence": 76.1 }
  },
  "lineItems": [
    { "description": "Web Hosting",  "quantity": 1, "unitPrice": 500.00, "total": 500.00, "confidence": 84.0 },
    { "description": "Domain Names", "quantity": 5, "unitPrice": 150.00, "total": 750.00, "confidence": 79.5 }
  ],
  "rawText": "...",
  "processingTimeMs": 1240
}
```

---

## 13. ML Forecasting Pipeline

### Architecture

The ML service is an optional **Python FastAPI microservice**, called by `fintrack-cashflow` over HTTP. When disabled (early stage), a simple linear regression is run inside the JVM.

```
CashFlowService (Spring)
    │
    │── GET /api/v1/cashflow/history?days=90
    │   → fetch 90 days of transactions
    │
    ├── [ML_ENABLED=false] → Simple moving average in Java
    │
    └── [ML_ENABLED=true]  → POST http://ml-service/forecast
        Body: { "series": [ {date, amount}, ... ], "horizon": 30 }
        Returns: { "predictions": [ {date, amount, lowerBound, upperBound} ] }
```

### Forecast Data Model

```json
{
  "forecastId": "uuid",
  "orgId": "uuid-or-null",
  "generatedAt": "2024-03-15T00:00:00Z",
  "horizonDays": 30,
  "predictions": [
    {
      "date": "2024-03-16",
      "predictedInflow": 5200.00,
      "predictedOutflow": 3800.00,
      "netCashFlow": 1400.00,
      "confidence": {
        "lower": 900.00,
        "upper": 1900.00
      }
    }
  ],
  "alerts": [
    {
      "date": "2024-04-02",
      "type": "LOW_BALANCE",
      "message": "Predicted balance may drop below $1,000 threshold",
      "severity": "WARNING"
    }
  ]
}
```

---

## 14. Scalability & Migration Path

### Phase 1 — Modular Monolith (current)

```
[Load Balancer]
      │
  ┌───┴───┐
  │  App  │  ← Single Spring Boot JAR
  └───┬───┘
      │
  PostgreSQL (single DB, multiple schemas)
  Redis (single instance)
  MinIO (single node)
```

Handles: ~100-500 concurrent users

### Phase 2 — Horizontal Scaling (no code changes)

```
[Load Balancer]
   │       │       │
[App-1] [App-2] [App-3]  ← Stateless; session in JWT/Redis
   └────┬──────────┘
   PostgreSQL (add read replicas for reports)
   Redis Cluster
   MinIO (distributed mode)
```

Handles: ~5,000 concurrent users

### Phase 3 — Extract Stateless Services

```
[API Gateway]
   ├── fintrack-ocr          (extract first — stateless, CPU-intensive)
   ├── fintrack-notification (extract second — independent)
   ├── fintrack-report       (extract — async, PDF generation)
   └── fintrack-core         (remaining modules, still monolith)
```

### Phase 4 — Full Microservices (if needed)

```
[API Gateway + Service Mesh]
   ├── auth-service          → auth.* schema → auth DB
   ├── expense-service       → expense.* schema → expense DB
   ├── invoice-service       → invoice.* schema → invoice DB
   ├── personal-service      → personal.* schema → personal DB
   └── ...

[Kafka] replaces Spring ApplicationEvents
[Distributed Tracing] (already instrumented with trace IDs)
```

**Why this works**: The `org_id` tenant column, schema isolation, and event-driven internal communication mean zero business logic changes. Only deployment topology changes.

---

## 15. Observability & Monitoring

### Logging

Every request gets a `X-Request-ID` header (generated at gateway if absent). All log lines include:

```
traceId=abc123 requestId=uuid userId=user-uuid orgId=org-uuid module=expense action=createExpense duration=45ms status=201
```

### Health Checks

```
GET /actuator/health          → Overall health
GET /actuator/health/db       → PostgreSQL connectivity
GET /actuator/health/redis    → Redis connectivity
GET /actuator/health/storage  → MinIO/S3 connectivity
GET /actuator/info            → Version, build info
GET /actuator/metrics         → Micrometer metrics
```

### Key Metrics to Monitor

| Metric | Alert Threshold |
|--------|----------------|
| `http.request.duration.p99` | > 500ms |
| `expense.approval.pending.count` | > 50 (per org) |
| `invoice.overdue.count` | > 0 |
| `ocr.processing.failure.rate` | > 5% |
| `db.connection.pool.utilization` | > 80% |
| `redis.memory.utilization` | > 75% |
| `jvm.memory.used` | > 85% heap |

---

## 16. Deployment Architecture

### Docker Compose (Local / Small Scale)

```yaml
version: '3.8'
services:
  app:
    image: fintrack-app:latest
    ports: ["8080:8080"]
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/fintrack
      SPRING_REDIS_HOST: redis
      STORAGE_ENDPOINT: http://minio:9000
    depends_on: [postgres, redis, minio]

  postgres:
    image: postgres:16-alpine
    volumes: [postgres_data:/var/lib/postgresql/data]
    environment:
      POSTGRES_DB: fintrack
      POSTGRES_USER: fintrack
      POSTGRES_PASSWORD: ${DB_PASSWORD}

  redis:
    image: redis:7-alpine
    command: redis-server --maxmemory 256mb --maxmemory-policy allkeys-lru

  minio:
    image: minio/minio
    command: server /data --console-address ":9001"
    volumes: [minio_data:/data]
```

### Kubernetes (Production Scale)

```yaml
# Deployment
apiVersion: apps/v1
kind: Deployment
metadata:
  name: fintrack-app
spec:
  replicas: 3
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0          # Zero-downtime deploy
  template:
    spec:
      containers:
      - name: fintrack-app
        image: fintrack-app:v1.2.0
        resources:
          requests: { memory: "512Mi", cpu: "250m" }
          limits:   { memory: "1Gi",  cpu: "1000m" }
        livenessProbe:
          httpGet: { path: /actuator/health/liveness, port: 8080 }
        readinessProbe:
          httpGet: { path: /actuator/health/readiness, port: 8080 }
```

---

## 17. Configuration Reference

### application.yml

```yaml
spring:
  application:
    name: fintrack
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/fintrack}
    username: ${DB_USER:fintrack}
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
  jpa:
    hibernate:
      ddl-auto: validate          # Use Flyway for migrations
    properties:
      hibernate.default_schema: public
  flyway:
    enabled: true
    locations: classpath:db/migration
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
    password: ${REDIS_PASSWORD:}
    timeout: 3s
    lettuce:
      pool:
        max-active: 16
        max-idle: 8

fintrack:
  jwt:
    secret: ${JWT_SECRET}
    access-token-expiry: 3600        # 1 hour (seconds)
    refresh-token-expiry: 604800     # 7 days (seconds)
  storage:
    type: ${STORAGE_TYPE:minio}      # minio | s3
    endpoint: ${STORAGE_ENDPOINT:http://localhost:9000}
    bucket: ${STORAGE_BUCKET:fintrack}
    access-key: ${STORAGE_ACCESS_KEY}
    secret-key: ${STORAGE_SECRET_KEY}
  ocr:
    engine: ${OCR_ENGINE:tesseract}  # tesseract | textract
    min-confidence: 70               # below this, flag for manual review
  ml:
    enabled: ${ML_ENABLED:false}
    endpoint: ${ML_ENDPOINT:http://localhost:8000}
  modules:
    ocr: true
    vendor-analytics: true
    cash-flow: true
    ml-forecasting: ${ML_ENABLED:false}
  rate-limit:
    general:  60                     # requests per minute
    auth:     10
    upload:   5
    reports:  3
```

---

## Quick Start

```bash
# Clone
git clone https://github.com/yourorg/fintrack.git
cd fintrack

# Start infrastructure
docker compose up -d postgres redis minio

# Run database migrations
./mvnw flyway:migrate -pl fintrack-app

# Start application
./mvnw spring-boot:run -pl fintrack-app

# API is live at:
# http://localhost:8080/api/v1
# Swagger UI: http://localhost:8080/swagger-ui.html
# Health: http://localhost:8080/actuator/health
```

---

*FinTrack System Design v1.0 — Designed for reliability, built for growth.*