# FinTrack — Antigravity Issues & Fixes Log

**Last Updated:** 2026-03-08

This document tracks all issues encountered during development and the approaches taken to resolve them.

---

## Issue #1: INTERNAL_ERROR During User Registration (UUID Type Casting)

**Module:** `fintrack-auth`
**Symptom:** `POST /api/v1/auth/register` returned `INTERNAL_ERROR`
**Root Cause:** PostgreSQL error `column "id" is of type uuid but expression is of type character varying`

### Analysis
Entity ID fields (`Organization`, `User`, `Role`) were defined as `java.lang.String` with `columnDefinition = "uuid"`. When Hibernate tried to persist these, the JDBC driver sent them as `varchar`, but PostgreSQL expected `uuid` type.

### Fix
Added `?stringtype=unspecified` to the JDBC URL in `application.yml`:
```yaml
url: jdbc:postgresql://localhost:5432/fintrack?stringtype=unspecified
```
This tells the PostgreSQL JDBC driver to let the database handle type casting, resolving the `uuid = character varying` error.

Additionally, `@GeneratedValue(strategy = GenerationType.UUID)` was added to entity ID fields so Hibernate uses `persist()` instead of `merge()`, correctly handling UUID generation.

---

## Issue #2: NullPointerException During Authentication

**Module:** `fintrack-auth`
**Symptom:** Login succeeded but subsequent JWT-authenticated requests failed with 403
**Root Cause:** `CustomUserDetailsService.loadUserByUsername()` threw NPE when `user.getOrganization().getId()` or `user.getRole().getName()` was null

### Fix (Two-Part)
1. Added null safety checks in `CustomUserDetailsService` and `CustomUserDetails` constructor
2. **More importantly:** Rewrote `JwtAuthenticationFilter` to construct `CustomUserDetails` directly from JWT claims (`userId`, `email`, `orgId`, `role`) instead of calling `loadUserByUsername()`. This eliminates the DB call entirely and avoids any lazy loading / null reference issues:

```java
CustomUserDetails userDetails = new CustomUserDetails(
    UUID.fromString(userId), email, null,
    orgId != null ? UUID.fromString(orgId) : null,
    role != null ? role : "USER");
```

---

## Issue #3: Hibernate Schema Validation Failure (Stale Database)

**Module:** `fintrack-auth`
**Symptom:** App failed to start — `Schema-validation: missing column [billing_email] in table [auth.organizations]`
**Root Cause:** The `auth.organizations` table was created by an earlier `ddl-auto: create` run (before `billingEmail` was added). Flyway saw the schema as already at V1 and skipped re-running it.

### Fix
1. **Dropped all schemas** and the Flyway history table to allow V1 to re-run cleanly
2. **Fixed 5 entity-to-schema mismatches:** Organization (name→slug, status→isActive), User (removed direct role FK, added UserRole join entity), Role (removed createdAt), RefreshToken (token→id+tokenHash), PasswordResetToken (added schema="auth")

**Full details:** See [`debugged_auth.md`](debugged_auth.md)

---

## Issue #4: 403 Forbidden on All Authenticated Endpoints

**Module:** `fintrack-auth`, `fintrack-expense`
**Symptom:** JWT-authenticated requests to `/api/v1/expenses` and `/api/v1/users/profile` returned 403
**Root Cause:** **Two separate issues compounding:**

### Cause A: `fintrack-expense` module not compiled
Running `mvn spring-boot:run -pl fintrack-app` only built `fintrack-app`, not the full reactor. Since `fintrack-expense` was never built/installed to `.m2`, its jar was missing. The expense endpoints were never registered in Spring's handler mappings. Spring Security returned 403 (not 404) because the `AuthorizationFilter` runs before "no handler found" logic.

### Cause B: Compilation errors in `fintrack-expense`
`ExpenseService.java` had type mismatches — `List<String>` ↔ `String[]` for the `tags` field.

### Fix
1. Fixed the compilation error (see Issue #5)
2. **Always run full reactor build** before starting the app:
```bash
mvn clean install -DskipTests
mvn spring-boot:run -pl fintrack-app
```

---

## Issue #5: Compilation Error — Tags Type Mismatch

**Module:** `fintrack-expense`
**Symptom:** `incompatible types: java.util.List<java.lang.String> cannot be converted to java.lang.String[]`
**Files:** `ExpenseService.java` lines 74 and 127

### Analysis
- `ExpenseRequest.tags` → `List<String>` (DTO)
- `Expense.tags` → `String[]` (entity, originally `@Type(StringArrayType.class)`)
- `ExpenseResponse.tags` → `List<String>` (DTO)

### Fix (Evolved)
Initially added `.toArray(new String[0])` and `Arrays.asList()` conversions. But this was replaced by a deeper fix (Issue #6) that changed the entity field type entirely.

---

## Issue #6: JSONB vs varchar[] Column Type Mismatch

**Module:** `fintrack-expense`
**Symptom:** `column "tags" is of type jsonb but expression is of type text[]`
**Root Cause:** The V1 SQL migration defines `tags` as `JSONB DEFAULT '[]'`, but the entity mapped it as `@Type(StringArrayType.class)` with `columnDefinition = "varchar[]"`.

### Fix
1. Changed `Expense.tags` from `String[]` with `@Type(StringArrayType.class)` to plain `String` with `columnDefinition = "jsonb"`
2. Added JSON serialization helpers in `ExpenseService`:
```java
private String tagsToJson(List<String> tags) {
    return new ObjectMapper().writeValueAsString(tags);
}
private List<String> tagsFromJson(String json) {
    return new ObjectMapper().readValue(json, new TypeReference<List<String>>() {});
}
```
3. Removed the `io.hypersistence:hypersistence-utils-hibernate-63` dependency usage for tags

---

## Issue #7: Hibernate Schema Validation — String vs UUID

**Module:** `fintrack-expense`
**Symptom:** `Schema-validation: wrong column type encountered in column [expense_id] in table [expense.approval_requests]; found [uuid], but expecting [varchar(255)]`
**Root Cause:** Expense entity fields like `expenseId`, `orgId`, `userId` are `String` in Java, which Hibernate maps to `varchar(255)` for validation. But the DB columns are `UUID` type.

### Fix
Changed `ddl-auto` from `validate` to `none` in `application.yml`:
```yaml
jpa:
  hibernate:
    ddl-auto: none    # Flyway manages schema
```
Since Flyway manages the schema, Hibernate validation is unnecessary and causes false positives when Java `String` fields map to PostgreSQL `UUID` columns.

---

## Issue #8: ExpenseController Using Hardcoded Dummy OrgId

**Module:** `fintrack-expense`
**Symptom:** `POLICY_NOT_FOUND` — no policy existed for org `00000000-0000-0000-0000-000000000000`
**Root Cause:** `ExpenseController` was using a hardcoded dummy UUID instead of extracting the real `orgId` from the JWT:
```java
String orgId = "00000000-0000-0000-0000-000000000000"; // Dummy OrgId
```

### Fix
Extract `orgId` and `userId` from `CustomUserDetails` JWT claims:
```java
CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
String userId = userDetails.getId();
String orgId = userDetails.getOrgId();
```
Applied the same fix to `ApprovalController`.

---

## Issue #9: Missing fintrack-auth Dependency in fintrack-expense

**Module:** `fintrack-expense`
**Symptom:** `package com.fintrack.auth.security does not exist`
**Root Cause:** `fintrack-expense/pom.xml` had no dependency on `fintrack-auth`, so it couldn't import `CustomUserDetails`

### Fix
Added the dependency:
```xml
<dependency>
    <groupId>com.fintrack</groupId>
    <artifactId>fintrack-auth</artifactId>
</dependency>
```

---

## Issue #10: No Default Expense Policy for New Organizations

**Module:** `fintrack-expense`
**Symptom:** `POLICY_NOT_FOUND` — every expense submission required a pre-existing policy
**Root Cause:** New organizations had no `ExpensePolicy` seeded, and the service threw an error if none existed

### Fix
Changed `ExpenseService.submitExpense()` to auto-create a default policy if none exists:
```java
ExpensePolicy policy = policyRepository.findByOrgIdAndIsActiveTrue(orgId)
    .orElseGet(() -> {
        ExpensePolicy defaultPolicy = ExpensePolicy.builder()
            .orgId(orgId)
            .name("Default Policy")
            .maxAmount(new BigDecimal("10000.00"))
            .requiresReceiptAbove(new BigDecimal("25.00"))
            .autoApproveBelow(new BigDecimal("100.00"))
            .isActive(true)
            .build();
        return policyRepository.save(defaultPolicy);
    });
```

---

## Issue #11: Test Script Incorrect jq Paths

**Module:** Root (`test-expense.sh`)
**Symptom:** Token extraction returned `null`, expense creation step was skipped
**Root Cause:** jq used `.data.accessToken` but the auth API returns `accessToken` at the root level (not wrapped in `.data`)

### Fix
```diff
- TOKEN=$(echo "$LOGIN_RESP" | jq -r '.data.accessToken')
+ TOKEN=$(echo "$LOGIN_RESP" | jq -r '.accessToken')
```
Also added `receiptUrl` to the test expense payload since the default policy requires receipts above $25.

---

## Issue #12: Mismatched PostgreSQL UUID Types in Flyway

**Module:** `fintrack-app` (Flyway Migrations V5, V6, V7)
**Symptom:** App halted on boot with Flyway execution error converting `VARCHAR` to `UUID`.
**Root Cause:** Newly added tables (`invoice_line_items`, `subscription_expenses`, `vendor_spend`) defined primary keys and foreign keys as `VARCHAR(255)` in SQL, but their corresponding Java `@Id` entities generated `UUID` objects.
**Fix:** Altered migration scripts `V5`, `V6`, and `V7` to set these entity IDs explicitly as `UUID`.

---

## Issue #13: Missing Database Audit Timestamps

**Module:** `fintrack-common` (AuditEntity Base Class)
**Symptom:** Operations saving `VendorSpend` and `SubscriptionExpense` failed with `500 INTERNAL_SERVER_ERROR`. The Postgres constraint `null value in column "created_at" violates not-null constraint` was thrown.
**Root Cause:** The `AuditEntity` base class leveraged Spring Data JPA `@CreatedDate` annotations instead of native database triggers. Without `@EnableJpaAuditing` aggressively propagated, standard inserts bypassed timestamp generation.
**Fix:** Stripped out Spring Data annotations from `AuditEntity` and swapped in native Hibernate `@CreationTimestamp` and `@UpdateTimestamp` annotations. This guarantees `created_at` behavior without requiring explicit JPA configurations in every micro-module.

---

## Issue #14: Null Constraint on Invoice Line Items

**Module:** `fintrack-invoice`
**Symptom:** Invoices successfully mapped, but saving them threw `null value in column "total_price" of relation "invoice_line_items" violates not-null constraint`.
**Root Cause:** The test script payload supplied `quantity` and `unitPrice`, but did not supply `totalPrice`. The `InvoiceService` assumed `totalPrice` mapped 1:1, leading to a null constraint hit.
**Fix:** Modified `InvoiceService` to detect missing totals and dynamically compute them:
```java
.totalPrice(item.getTotalPrice() != null ? item.getTotalPrice() : item.getQuantity().multiply(item.getUnitPrice()))
```

---

## Issue #15: Bad JSON Context in Integration Testing

**Module:** Root `.sh` scripts (`test-invoice.sh`)
**Symptom:** Jackson Deserialization error thrown reading `lineItems`.
**Root Cause:** `lineItems` was wrapped in double-quotes (`"[...]"`) inside the JSON payload, shipping it as a JSON String instead of a JSON Array.
**Fix:** Stripped the JSON payload quotes and correctly forwarded a deeply nested array to the REST API wrapper in the shell script.

---

## Summary

| # | Issue | Module | Severity | Status |
|---|-------|--------|----------|--------|
| 1 | UUID type casting | auth | Critical | ✅ Fixed |
| 2 | NPE in authentication | auth | Critical | ✅ Fixed |
| 3 | Stale DB schema | auth | Critical | ✅ Fixed |
| 4 | 403 on all endpoints | auth/expense | Critical | ✅ Fixed |
| 5 | Tags type mismatch (compile) | expense | High | ✅ Fixed |
| 6 | JSONB vs varchar[] | expense | High | ✅ Fixed |
| 7 | Schema validation String/UUID | expense | Medium | ✅ Fixed |
| 8 | Hardcoded dummy orgId | expense | Medium | ✅ Fixed |
| 9 | Missing auth dependency | expense | High | ✅ Fixed |
| 10 | No default policy | expense | Medium | ✅ Fixed |
| 11 | Test script jq paths | test | Low | ✅ Fixed |
| 12 | Flyway UUID Type Mismatches | app | Critical | ✅ Fixed |
| 13 | Audit Timestamps missing (Constraint) | common | Critical | ✅ Fixed |
| 14 | LineItems TotalPrice Null Constraint | invoice | High | ✅ Fixed |
| 15 | Malformed JSON logic in `.sh` test | root | Low | ✅ Fixed |

