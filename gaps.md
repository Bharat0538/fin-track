# FinTrack — Implementation Gaps Report

**Generated**: 2026-03-08
**Source of truth**: `Readme.md`
**Audit scope**: All 16 modules + cross-cutting concerns

---

## Summary

| Category | Total Expected | Implemented | Gap |
|----------|---------------|-------------|-----|
| Modules | 16 | 15 (1 empty) | `fintrack-ocr` has no code |
| Domain events | 10 | 2 | 8 missing |
| Common utilities | 7 | 4 | 3 packages missing |
| Security features | 5 | 2 | Rate limiting, idempotency, SecurityContext missing |
| Caching layers | 2 (L1+L2) | 0 | None implemented |
| Config profiles | 3 | 1 | Dev/prod profiles missing |
| Architecture violations | 0 allowed | 1 found | Cross-module direct import in cashflow |

---

## 1. `fintrack-common` — Missing Classes

### What README specifies:
```
dto/        ApiResponse, PageResponse, ErrorResponse
exception/  GlobalExceptionHandler, BusinessException
util/       DateUtil, CurrencyUtil, PaginationUtil
audit/      AuditEntity (createdAt, updatedAt, createdBy)
security/   JwtUtil, SecurityContext
```

### What is implemented:
```
dto/        ApiResponse ✅, ErrorResponse ✅
exception/  GlobalExceptionHandler ✅, BusinessException ✅
```

### Gaps:
| Missing | Impact |
|---------|--------|
| `PageResponse` DTO | Paginated endpoints cannot return standard pagination envelope (page, totalElements, hasNext, etc.) |
| `util/DateUtil` | Date formatting/conversion helpers absent |
| `util/CurrencyUtil` | Currency conversion/formatting absent |
| `util/PaginationUtil` | Pagination helper absent |
| `audit/AuditEntity` | No base entity for `createdAt`, `updatedAt`, `createdBy` — each module reinvents this |
| `security/SecurityContext` | The `SecurityContext` component (`currentUserId()`, `currentOrgId()`, `hasRole()`) documented in Section 9.4 does not exist; every service must implement its own principal extraction |
| `security/JwtUtil` | Documented in common but implemented only inside `fintrack-auth` security package |

### ApiResponse structure mismatch:
README specifies the envelope:
```json
{ "success": true, "data": {...}, "meta": { "requestId": "uuid", "timestamp": "ISO8601", "version": "1.0" } }
```
Implemented `ApiResponse` has `{success, message, data}` — **missing `meta` field** and uses `message` instead of a structured error. `ErrorResponse` has the `meta` but `ApiResponse` (the success path) does not.

---

## 2. `fintrack-ocr` — Completely Unimplemented

### What README specifies:
```
service/   OcrService, DocumentParserService
model/     OcrResult, ParsedInvoice, ParsedReceipt
```

### What is implemented:
- Module directory exists, declared in root `pom.xml`
- **Zero Java source files**

### Impact:
- Invoice OCR upload flow (Section 5.3) cannot function
- `POST /invoices` with PDF/image upload is documented but the OCR pipeline backing it doesn't exist
- Receipt scanning for expenses has no implementation

---

## 3. `fintrack-cashflow` — Underdeveloped + Architecture Violation

### What README specifies:
```
controller/  CashFlowController
service/     CashFlowService, ForecastService
entity/      CashFlowEntry, ForecastSnapshot
repository/  (for above entities)
```
Also: daily `@Scheduled` job, ML service integration (optional), anomaly detection, low-balance alerts.

### What is implemented:
```
controller/  CashflowController ✅
service/     CashflowService ✅ (partial — see below)
dto/         CashflowReportResponse, TrendPoint
```

### Gaps:

| Missing | Impact |
|---------|--------|
| `ForecastService` | No 30-day cash flow forecasting |
| `CashFlowEntry` entity + repository | No persisted cash flow data; service queries raw from other modules |
| `ForecastSnapshot` entity + repository | Forecast results are never stored |
| `@Scheduled` daily forecast job | Forecast is never auto-generated |
| ML service integration | Section 13 integration is absent |
| Low-balance alert event | `publishAlert()` step from Section 5.6 not implemented |

### Architecture Violation — Cross-Module Direct Import:
`CashflowService.java` directly imports and injects:
```java
import com.fintrack.expense.repository.ExpenseRepository;
import com.fintrack.personal.repository.TransactionRepository;
```
**README Section 2 Non-Negotiable #1**: _"No cross-module service calls — modules communicate only via Spring `ApplicationEvent`"_.
The cashflow module must not directly depend on repositories from expense or personal modules. Data should flow through domain events or a dedicated read model.

---

## 4. `fintrack-invoice` — Missing Key Services and Events

### What README specifies:
```
service/   InvoiceService, POMatchingService
entity/    Invoice, PurchaseOrder, InvoiceLineItem
event/     InvoiceCreatedEvent, InvoicePaidEvent
```

### What is implemented:
```
service/     InvoiceService ✅, PurchaseOrderService ✅ (covers PO CRUD)
entity/      Invoice ✅, PurchaseOrder ✅
repository/  InvoiceRepository ✅, PurchaseOrderRepository ✅
```

### Gaps:

| Missing | Impact |
|---------|--------|
| `POMatchingService` | No automatic/fuzzy matching of invoices to purchase orders (Section 5.3 flow) |
| `InvoiceLineItem` entity | Line items are stored as `JSONB` in DB but no typed entity — no fine-grained querying |
| `InvoiceCreatedEvent` | Notification module cannot react to new invoices |
| `InvoicePaidEvent` | No downstream event for payment recording |
| `InvoiceMatchedEvent` | No event when PO match occurs |
| `InvoiceDueEvent` | No 3-days-before-due email alert to AP team |
| OCR integration | `POST /invoices` with file upload has no OCR extraction (depends on missing `fintrack-ocr`) |
| `/invoices/{id}/match-po` endpoint | Manual PO linking endpoint from API spec not confirmed implemented |
| `/invoices/{id}/approve` and `/invoices/{id}/pay` endpoints | Status-transition endpoints from API spec not confirmed implemented |

---

## 5. `fintrack-vendor` — Underdeveloped

### What README specifies:
```
service/   VendorService, SpendAnalyticsService
entity/    Vendor, VendorContract
```

### What is implemented:
```
service/   VendorService ✅
entity/    Vendor ✅
```

### Gaps:

| Missing | Impact |
|---------|--------|
| `SpendAnalyticsService` | The core feature "Vendor Spend Analytics" (Feature #5) has no analytics logic |
| `VendorContract` entity | Vendor contract management is absent |
| Spend trend endpoints | No vendor spend by category, period comparison, or top vendor reports |

---

## 6. `fintrack-subscription` — Missing Detection Logic

### What README specifies:
```
service/   SubscriptionDetectionService, AuditService
entity/    Subscription, SubscriptionAlert
```

### What is implemented:
```
service/   SubscriptionService ✅
entity/    Subscription ✅
```

### Gaps:

| Missing | Impact |
|---------|--------|
| `SubscriptionDetectionService` | Auto-detection of subscriptions from transaction patterns (the "Audit" in "Subscription Audit Tool") doesn't exist |
| `AuditService` | Subscription audit/review workflow absent |
| `SubscriptionAlert` entity | No alerts for upcoming billing, price changes, or forgotten subscriptions |
| `SubscriptionDetectedEvent` | Not published; notification module cannot alert users to detected subscriptions |

---

## 7. `fintrack-report` — Architecture Violation + Missing Features

### What README specifies:
> `fintrack-report` — Shared, **no HTTP routes**, internal only

```
service/   ReportService, PdfGeneratorService
template/  ExpenseReportTemplate, TaxSummaryTemplate
```

### What is implemented:
```
controller/  ReportController  ← VIOLATES "no HTTP routes" design rule
service/     ReportService ✅
dto/         FinancialSummaryResponse, SpendingByCategory, SpendingReportResponse
```

### Gaps:

| Missing | Impact |
|---------|--------|
| `ReportController` should not exist | Direct HTTP routes on report module break the internal-only design; reports should be served through domain module endpoints |
| `PdfGeneratorService` | No PDF generation capability (tax reports, expense reports) |
| `ExpenseReportTemplate` | No expense report template |
| `TaxSummaryTemplate` | No tax summary template |
| `/tax/years/{year}/report` PDF download | Documented endpoint has no backing implementation |

---

## 8. `fintrack-notification` — Incomplete Event Coverage + Architecture Deviation

### What README specifies:
> `fintrack-notification` — Shared, **no HTTP routes**, internal only

```
listener/  ExpenseEventListener, InvoiceEventListener
service/   EmailService, PushNotificationService
template/  EmailTemplates
```

### What is implemented:
```
controller/  NotificationController  ← Has HTTP routes (minor violation)
service/     NotificationService ✅
entity/      Notification ✅
repository/  NotificationRepository ✅
listener/    NotificationEventListener ✅ (partial — only 2 events)
```

### Gaps:

| Missing | Impact |
|---------|--------|
| `NotificationController` violates "no HTTP routes" | Should be queried through a user-facing module |
| Only 2 of 9 events handled | `ExpenseSubmittedEvent` and `ExpenseApprovedEvent` handled; all others ignored |
| `EmailService` | No actual email sending (SMTP/SendGrid) |
| `PushNotificationService` | No Firebase/FCM push notifications |
| `EmailTemplates` | No templated emails |
| `InvoiceEventListener` | Not implemented (separate listener class per README) |

### Missing event handlers in NotificationEventListener:
| Event | Status |
|-------|--------|
| `ExpenseSubmittedEvent` | ✅ Handled |
| `ExpenseApprovedEvent` | ✅ Handled |
| `ExpenseRejectedEvent` | ❌ Missing |
| `InvoiceDueEvent` | ❌ Missing |
| `BudgetAlertEvent` | ❌ Missing |
| `SavingsGoalReachedEvent` | ❌ Missing |
| `SubscriptionDetectedEvent` | ❌ Missing |
| `SplitExpenseAddedEvent` | ❌ Missing |
| `InvoiceMatchedEvent` | ❌ Missing |

---

## 9. Event-Driven Architecture — 8 of 10 Events Missing

### README Event Catalog (Section 11):
```
FinTrackEvent (base)
  ├── ExpenseSubmittedEvent    ✅ (fintrack-expense/event/)
  ├── ExpenseApprovedEvent     ✅ (fintrack-expense/event/)
  ├── ExpenseRejectedEvent     ❌ MISSING
  ├── InvoiceCreatedEvent      ❌ MISSING
  ├── InvoiceMatchedEvent      ❌ MISSING
  ├── InvoiceDueEvent          ❌ MISSING (scheduled check needed)
  ├── BudgetAlertEvent         ❌ MISSING (needs @Scheduled check on threshold)
  ├── SavingsGoalReachedEvent  ❌ MISSING
  ├── SubscriptionDetectedEvent ❌ MISSING
  └── SplitExpenseAddedEvent   ❌ MISSING
```

Also missing: A `FinTrackEvent` base class for the event hierarchy.

---

## 10. Security — Missing Features

### 10.1 Rate Limiting (Section 9.5) — Not Implemented
README specifies Redis sliding window rate limiting:
```
General endpoints:  60 req/min
Auth endpoints:     10 req/min
OCR/File upload:    5 req/min
Report generation:  3 req/min
```
No `RateLimitFilter` or any rate-limiting mechanism exists.

### 10.2 Idempotency Keys (Section 8.3) — Not Implemented
README specifies `Idempotency-Key` header support with 24-hour response caching in Redis. No implementation exists.

### 10.3 SecurityContext Component — Missing
Section 9.4 documents a `SecurityContext` component in `fintrack-common/security/` for cross-module use. It does not exist; each service must independently extract the authenticated user from Spring Security context.

### 10.4 JWT Configuration Duplication
`application.yml` has two conflicting JWT config blocks:
```yaml
# Block 1 (under fintrack:)
fintrack.jwt.access-token-expiry: 3600   # 1 hour (seconds)

# Block 2 (top-level — different key path)
jwt.expiration.access: 900000            # 15 minutes (ms)
```
README specifies 1 hour. The duplication will cause inconsistent behavior depending on which config `JwtTokenProvider` reads.

### 10.5 Password Reset Flow — Not Documented but Partially Implemented
`PasswordResetToken` entity and repository exist, and `PasswordResetRequest` DTO exists — but this feature is **not described in the README**. Needs to be either documented or confirmed as intentionally extra.

---

## 11. Caching Strategy — Not Implemented (Section 10)

README specifies a two-layer cache:
```
L1: Spring @Cacheable (Caffeine) — user profile, roles, org settings — TTL 5min
L2: Redis — budget summaries, expense totals, tax summary, subscription list — TTL 15-30min
```

### Gaps:
| Gap | Impact |
|-----|--------|
| No Caffeine dependency or L1 cache config | User profile/roles fetched from DB on every request |
| No `@Cacheable` annotations on any service method | Every read hits the database |
| No Redis cache configuration bean | Redis used only for refresh tokens, not caching |
| No cache eviction on writes | Would be needed when cache is added |
| Redis key patterns not implemented | `fintrack:user:{userId}:budget-summary`, etc. don't exist |

---

## 12. `fintrack-savings` — Service Naming / Missing ProgressService

### What README specifies:
```
service/   SavingsGoalService, ProgressService
```

### What is implemented:
```
service/   SavingsGoalService ✅, ContributionService ✅
```
`ContributionService` covers contribution CRUD but `ProgressService` as described should calculate progress toward goal, project completion date, and publish `SavingsGoalReachedEvent` when 100% is reached. None of that logic is confirmed implemented.

---

## 13. `fintrack-personal` — Missing Auto-Categorization

### What README specifies (Section 5.4):
```
service/   TransactionService, CategorizationService
```
`CategorizationService` should run rule-engine categorization and fall back to ML classification.

### What is implemented:
```
service/   TransactionService ✅, CategoryService ✅, BankAccountService ✅
```
`CategoryService` manages category CRUD. It does **not** perform auto-categorization of transactions based on merchant name. The `CategorizationService` with rule engine + ML fallback is absent.

---

## 14. `fintrack-budget` — Missing Budget Alert Mechanism

### What README specifies:
```
service/   BudgetService, VarianceService
```

### What is implemented:
```
service/   BudgetService ✅, BudgetTrackingService ✅
```
`BudgetTrackingService` covers variance, which aligns with `VarianceService`. However:

| Missing | Impact |
|---------|--------|
| `BudgetAlertEvent` publisher | No alert when utilization exceeds threshold (default 80%) |
| `actual_amount` update trigger | Who updates `budget_line_items.actual_amount` when expenses are created? There's no event listener in budget module that listens for expense events |

---

## 15. `fintrack-tax` — Missing DeductionCategorizationService

### What README specifies:
```
service/   TaxService, DeductionCategorizationService
```

### What is implemented:
```
service/   TaxYearService ✅, DeductionService ✅
```
`DeductionCategorizationService` for auto-categorizing deductions from linked transactions is absent.

---

## 16. Configuration — Missing Sections

### Gaps in `application.yml` vs README Section 17:

| Config Key | README | application.yml |
|------------|--------|-----------------|
| `fintrack.ocr.engine` | Required | ❌ Missing |
| `fintrack.ocr.min-confidence` | Required | ❌ Missing |
| `fintrack.ml.enabled` | Required | ❌ Missing |
| `fintrack.ml.endpoint` | Required | ❌ Missing |
| `fintrack.modules.*` | Feature flags | ❌ Missing |
| `fintrack.rate-limit.*` | Rate limit values | ❌ Missing |
| `spring.jpa.hibernate.ddl-auto: validate` | README spec | Set to `none` instead |

### Missing config profiles:
| Profile | README | Status |
|---------|--------|--------|
| `application-dev.yml` | Specified | ❌ Not created |
| `application-prod.yml` | Specified | ❌ Not created |

---

## 17. Database Schema — Deviations

### `auth.organizations` missing `name` column:
README schema:
```sql
name  VARCHAR(255) NOT NULL,   -- present in README
```
V1 migration has `billing_email VARCHAR(255) NOT NULL` instead — `name` column is absent.

### Cashflow schema tables missing:
README documents `CashFlowEntry` and `ForecastSnapshot` tables under the cashflow schema. Neither exists in any migration file.

### `expense.expense_audit_log` — verify indexes:
The `expense_audit_log` table exists in migration but the documented indexes on `expense_id` are not confirmed.

---

## 18. Observability — Partially Missing (Section 15)

| Item | README | Status |
|------|--------|--------|
| `X-Request-ID` MDC tracing | Required on all log lines | ❌ `GlobalExceptionHandler` has `// TODO: get from MDC context` comments; no MDC filter exists |
| Custom health indicator for MinIO/S3 | `/actuator/health/storage` | ❌ Not implemented |
| Swagger/OpenAPI config | Swagger UI at `/swagger-ui.html` | ❌ No `springdoc-openapi` dependency or config found |
| Structured logging format | `traceId=... userId=... module=...` | ❌ No logback pattern or MDC setup |

---

## 19. Deployment — Missing Kubernetes Manifests (Section 16)

README documents Kubernetes Deployment YAML with rolling updates, liveness/readiness probes, and resource limits. Only `docker-compose.yml` (infrastructure services only — postgres, redis, minio; no app container) exists.

| Missing |
|---------|
| App service in `docker-compose.yml` |
| `Dockerfile` for the application |
| Kubernetes `Deployment` manifest |
| Kubernetes `Service` manifest |
| Kubernetes `ConfigMap` / `Secret` manifests |

---

## Priority Summary for Re-implementation

### P0 — Breaks core functionality:
1. **`fintrack-ocr`** — Implement from scratch (OcrService, DocumentParserService, models)
2. **`fintrack-cashflow` architecture violation** — Remove direct imports of other modules' repositories; use events or a shared read model
3. **Missing events** — ExpenseRejectedEvent, InvoiceCreatedEvent, InvoiceDueEvent, BudgetAlertEvent, SavingsGoalReachedEvent, SubscriptionDetectedEvent, SplitExpenseAddedEvent
4. **`fintrack-invoice` POMatchingService** — Core invoice automation feature

### P1 — Core features incomplete:
5. **`fintrack-common` missing classes** — PageResponse, AuditEntity, SecurityContext, util package
6. **`fintrack-subscription` SubscriptionDetectionService** — The core "audit" feature
7. **`fintrack-vendor` SpendAnalyticsService** — The core analytics feature
8. **`fintrack-notification` event handlers** — 7 of 9 events not handled; no actual email/push
9. **Budget alert mechanism** — BudgetAlertEvent + event listener for expense creation
10. **JWT config duplication** — Resolve the two conflicting jwt config blocks

### P2 — Quality / documented features:
11. **Caching** — Caffeine L1 + Redis L2 as documented
12. **Rate limiting** — Redis sliding window
13. **Idempotency keys** — POST endpoint safety
14. **MDC tracing** — X-Request-ID filter
15. **Swagger/OpenAPI** — springdoc-openapi setup
16. **Config profiles** — application-dev.yml, application-prod.yml
17. **Missing config keys** — ocr, ml, modules, rate-limit sections

### P3 — Architectural polish:
18. **`fintrack-report` remove HTTP routes** — Should be internal-only
19. **`fintrack-notification` remove HTTP routes** — Should be internal-only
20. **PdfGeneratorService + report templates**
21. **Kubernetes manifests + Dockerfile**
22. **`auth.organizations` missing `name` column** — Fix migration

---

*FinTrack Gaps Report v1.0 — based on Readme.md vs actual source code audit.*
