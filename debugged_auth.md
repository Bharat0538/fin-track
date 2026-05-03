# FinTrack Auth Module — Debug Report
**Date:** 2026-03-08
**Module:** `fintrack-auth`
**Status:** ✅ Resolved — App running on `http://localhost:8080`

---

## Error Encountered

```
[ERROR] Failed to initialize JPA EntityManagerFactory:
Schema-validation: missing column [billing_email] in table [auth.organizations]
```

App failed to start. Tomcat could not initialize because Hibernate's schema validation blocked the entire JPA context from loading.

**Cascade effect:**
```
JwtAuthenticationFilter
  └── CustomUserDetailsService
        └── UserRepository
              └── jpaSharedEM_entityManagerFactory  ← FAILED HERE
                    └── Hibernate SessionFactory
                          └── Schema-validation: missing column [billing_email]
```

---

## Root Cause Analysis

### Issue 1 — Stale Database (Primary Cause)

The `auth.organizations` table existed in the database **before** the current `V1__init_schemas.sql` was written. It was likely created by Hibernate's `ddl-auto: create` during an earlier development run, at a time when the `Organization` entity did not yet have a `billingEmail` field.

Later:
1. `billingEmail` was added to `Organization.java`
2. `V1__init_schemas.sql` was written with the full schema (including `billing_email`)
3. But Flyway saw the DB as **already at version 1** (from a prior partial run) and skipped re-applying V1
4. The actual `auth.organizations` table still lacked `billing_email`
5. With `ddl-auto: validate`, Hibernate found the mismatch → **crash**

**Flyway log that confirmed this:**
```
Current version of schema "public": 1
Schema "public" is up to date. No migration necessary.
```
→ Flyway skipped V1. Hibernate validated against the stale table. Boom.

---

### Issue 2 — Entity vs V1 SQL Schema Mismatches (5 entities)

Even after fixing the DB, the entities had been written with a simplified/different model that did not match the V1 SQL schema. Each mismatch would have caused additional `Schema-validation` failures.

#### `Organization.java`
| Entity Field | Entity Column | V1 SQL Column | Problem |
|---|---|---|---|
| `name` | `name` | ❌ does not exist | V1 uses `slug` |
| `status` | `status` | ❌ does not exist | V1 uses `is_active` (BOOLEAN) |
| `billingEmail` | `billing_email` | ✅ exists | OK |

#### `User.java`
| Entity Field | Entity Column | V1 SQL Column | Problem |
|---|---|---|---|
| `role` (FK) | `role_id` | ❌ does not exist | V1 uses separate `user_roles` join table |
| `status` | `status` | ❌ does not exist | V1 uses `is_active` + `user_type` |

#### `Role.java`
| Entity Field | Entity Column | V1 SQL Column | Problem |
|---|---|---|---|
| `createdAt` | `created_at` | ❌ does not exist | V1 `roles` table has no `created_at` |

#### `RefreshToken.java`
| Entity Field | Entity Column | V1 SQL Column | Problem |
|---|---|---|---|
| `token` (as `@Id`) | `token` | ❌ does not exist | V1 uses `id` (UUID PK) + `token_hash` |

#### `PasswordResetToken.java`
| Problem | Detail |
|---|---|
| Missing `schema = "auth"` in `@Table` | Hibernate looked in `public` schema; table lives in `auth` schema |

---

### Issue 3 — `OrganizationRepository.findByName` (Discovered During Fix)

After fixing the entities, Spring Data JPA could not create the query method `findByName` because `Organization` no longer had a `name` field (renamed to `slug`).

```
No property 'name' found for type 'Organization'
```

---

## Fixes Applied

### Step 1 — Reset the Database

Dropped all schemas and the Flyway history table so V1 could re-run cleanly from scratch.

```sql
-- Run inside the fintrack-postgres Docker container
DROP SCHEMA IF EXISTS auth CASCADE;
DROP SCHEMA IF EXISTS expense CASCADE;
DROP SCHEMA IF EXISTS invoice CASCADE;
DROP SCHEMA IF EXISTS budget CASCADE;
DROP SCHEMA IF EXISTS cashflow CASCADE;
DROP SCHEMA IF EXISTS vendor CASCADE;
DROP SCHEMA IF EXISTS personal CASCADE;
DROP SCHEMA IF EXISTS subscription CASCADE;
DROP SCHEMA IF EXISTS savings CASCADE;
DROP SCHEMA IF EXISTS split CASCADE;
DROP SCHEMA IF EXISTS tax CASCADE;
DROP SCHEMA IF EXISTS notification CASCADE;
DROP TABLE IF EXISTS public.flyway_schema_history;
```

After the reset, Flyway re-ran V1 cleanly on the next startup:
```
Successfully applied 1 migration to schema "public", now at version v1
```

---

### Step 2 — Fixed `Organization.java`

**Before:**
```java
@Column(name = "name", nullable = false)
private String name;

@Column(name = "status", nullable = false)
private String status;
```

**After (matching V1 SQL):**
```java
@Column(name = "slug", nullable = false, unique = true)
private String slug;

@Column(name = "is_active", nullable = false)
private Boolean isActive;
```

---

### Step 3 — Fixed `Role.java`

**Removed** the `createdAt` field — `auth.roles` in V1 SQL has no `created_at` column.

---

### Step 4 — Fixed `User.java`

**Before:** Direct `@ManyToOne` FK to `Role` (assumed a `role_id` column on `users` table)
**After:** `@OneToMany` to a new `UserRole` join entity, plus convenience helper:

```java
@OneToMany(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
@Builder.Default
private List<UserRole> userRoles = new ArrayList<>();

// Convenience method for backward-compatible single-role access
public Role getRole() {
    if (userRoles != null && !userRoles.isEmpty()) {
        return userRoles.get(0).getRole();
    }
    return null;
}
```

Also replaced:
- `status` (String) → `isActive` (Boolean, column `is_active`)
- Added `userType` (String, column `user_type`)

---

### Step 5 — Created `UserRole.java` + `UserRoleId.java`

New entity mapping the `auth.user_roles` join table which has a composite PK of `(user_id, role_id, org_id)`.

**`UserRoleId.java`** — Embeddable composite key:
```java
@Embeddable
public class UserRoleId implements Serializable {
    @Column(name = "user_id", columnDefinition = "uuid")
    private String userId;

    @Column(name = "role_id", columnDefinition = "uuid")
    private String roleId;

    @Column(name = "org_id", columnDefinition = "uuid")
    private String orgId;
}
```

**`UserRole.java`** — Maps the join table:
```java
@Entity
@Table(name = "user_roles", schema = "auth")
public class UserRole {
    @EmbeddedId
    private UserRoleId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id", columnDefinition = "uuid")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("roleId")
    @JoinColumn(name = "role_id", columnDefinition = "uuid")
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("orgId")
    @JoinColumn(name = "org_id", columnDefinition = "uuid")
    private Organization organization;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;
}
```

---

### Step 6 — Fixed `RefreshToken.java`

**Before:** `token` (String) was the `@Id`, mapped to a `token` column that doesn't exist in V1.

**After (matching V1 SQL):**
```java
@Id
@GeneratedValue(strategy = GenerationType.UUID)
@Column(name = "id", columnDefinition = "uuid", updatable = false)
private String id;

@Column(name = "token_hash", nullable = false, unique = true)
private String tokenHash;
```

---

### Step 7 — Fixed `PasswordResetToken.java`

Added `schema = "auth"` to the `@Table` annotation.

**Before:**
```java
@Table(name = "password_reset_tokens")
```

**After:**
```java
@Table(name = "password_reset_tokens", schema = "auth")
```

---

### Step 8 — Updated Services and Repositories

| File | Change |
|---|---|
| `AuthService.java` | Use `slug` (derived from org name), `isActive`, `userType`; save `UserRole` via `UserRoleRepository`; get role name from `Authentication` authorities |
| `TokenService.java` | Changed `.token(...)` → `.tokenHash(...)` |
| `UserService.java` | Changed `organization.getName()` → `organization.getSlug()` |
| `OrganizationRepository.java` | Changed `findByName` → `findBySlug` |
| `RefreshTokenRepository.java` | Changed `findByToken` → `findByTokenHash` |
| **NEW** `UserRoleRepository.java` | JpaRepository for `UserRole` |

---

## Final Verification

```bash
curl http://localhost:8080/actuator/health
```

```json
{
  "status": "UP",
  "components": {
    "db":    { "status": "UP" },
    "redis": { "status": "UP" },
    "ping":  { "status": "UP" }
  }
}
```

---

## Key Lessons

1. **Never modify a Flyway migration file after it has been applied.** If the schema needs to change, create a new migration (e.g., `V2__alter_organizations.sql`). Editing V1 after it ran is what caused the mismatch in the first place.

2. **Write entities to match the SQL schema from the start.** The V1 SQL was designed first (from the README architecture doc), but entities were written independently and diverged. Always cross-check entity fields against the migration SQL.

3. **`ddl-auto: validate` is strict** — every `@Column`-annotated field must have a corresponding column in the DB, or the app won't start. This is the right setting for production but requires entities to be perfectly in sync.

4. **`@Table` without a `schema` attribute defaults to `hibernate.default_schema`** (set to `public` in `application.yml`). Any entity whose table lives in a non-public schema must explicitly declare `schema = "auth"` (or the appropriate schema).

5. **The V1 `user_roles` table uses a composite PK with 3 columns** `(user_id, role_id, org_id)`. A standard `@ManyToMany` only handles 2-column join tables. The correct approach is a dedicated `UserRole` entity with an `@EmbeddedId`.