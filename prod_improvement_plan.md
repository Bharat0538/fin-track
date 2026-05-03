# FinTrack — Production Readiness Guide
### Complete Implementation Plan for Production Deployment

> **Alignment**: This document is a direct continuation of:
> - `README.md` — System Design v1.0 (architecture, OpenAPI, DB schemas)
> - `GAPS-AND-ROADMAP.md` — 27 gap fixes across 4 phases
> - This doc covers what comes **after** both above are complete

---

## Table of Contents

1. [Production Readiness Checklist](#1-production-readiness-checklist)
2. [P0 — Data Integrity & Concurrency](#2-p0--data-integrity--concurrency)
3. [P0 — Backup & Point-in-Time Recovery](#3-p0--backup--point-in-time-recovery)
4. [P0 — Secret Management](#4-p0--secret-management)
5. [P0 — Auth Hardening](#5-p0--auth-hardening)
6. [P1 — File Upload Security](#6-p1--file-upload-security)
7. [P1 — Async Job Infrastructure](#7-p1--async-job-infrastructure)
8. [P1 — Soft Delete Strategy](#8-p1--soft-delete-strategy)
9. [P1 — Row-Level Security](#9-p1--row-level-security)
10. [P1 — API Versioning](#10-p1--api-versioning)
11. [P1 — Observability Stack](#11-p1--observability-stack)
12. [P1 — CI/CD Pipeline](#12-p1--cicd-pipeline)
13. [P2 — Compliance (DPDP + RBI)](#13-p2--compliance-dpdp--rbi)
14. [P2 — Field-Level Encryption](#14-p2--field-level-encryption)
15. [P2 — Mobile Security](#15-p2--mobile-security)
16. [Production Infrastructure](#16-production-infrastructure)
17. [Implementation Timeline](#17-implementation-timeline)

---

## 1. Production Readiness Checklist

Track each item against the checklist below. Nothing ships to production with a P0 item open.

```
P0 — MUST HAVE (blocks go-live)
  [ ] Atomic budget updates (no race conditions)
  [ ] Soft delete on all financial tables
  [ ] Idempotency for all write endpoints
  [ ] Automated daily backups + PITR enabled
  [ ] Secret manager integration (no env file secrets)
  [ ] Login brute-force protection (rate limit + lockout)
  [ ] JWT secret rotation support
  [ ] File size + type validation before OCR

P1 — SHOULD HAVE (go-live with known debt, fix within 2 weeks)
  [ ] Row-Level Security on tenant-sensitive tables
  [ ] Async OCR + report generation (non-blocking)
  [ ] ShedLock for distributed scheduled jobs
  [ ] Structured JSON logging (no plain text logs)
  [ ] Prometheus metrics + Grafana dashboards
  [ ] Alerting on error rate, latency, queue depth
  [ ] GitHub Actions CI/CD pipeline
  [ ] API versioning strategy + deprecation headers
  [ ] Pre-signed URLs for all file access
  [ ] Input sanitization for file uploads

P2 — NICE TO HAVE (within 30 days post go-live)
  [ ] DPDP Act compliance (India)
  [ ] Field-level encryption for PII fields
  [ ] Certificate pinning (Flutter mobile)
  [ ] Status page (statuspage.io)
  [ ] WAF (Web Application Firewall)
  [ ] Penetration test (external)
```

---

## 2. P0 — Data Integrity & Concurrency

### 2.1 Problem

`BudgetEventListener` reads `actual_amount`, adds to it, and writes back. Under concurrent load two transactions for the same budget category arrive simultaneously:

```
Thread A reads actual_amount = 100
Thread B reads actual_amount = 100
Thread A writes 100 + 50  = 150  ✓
Thread B writes 100 + 80  = 180  ✗ (should be 230)
```

Budget actual is now silently wrong. This is a **data corruption bug**, not a performance bug.

### 2.2 Fix: Atomic SQL Updates

**Never read-modify-write in application code for financial counters.** Use atomic SQL.

```java
// fintrack-budget: BudgetLineItemRepository.java

public interface BudgetLineItemRepository extends JpaRepository<BudgetLineItem, UUID> {

    // ✅ ATOMIC: database handles the addition, no race condition
    @Modifying
    @Query("""
        UPDATE BudgetLineItem li
        SET li.actualAmount = GREATEST(0, li.actualAmount + :delta)
        WHERE li.id = :lineItemId
    """)
    int atomicUpdateActual(@Param("lineItemId") UUID lineItemId,
                           @Param("delta") BigDecimal delta);

    // Find active budget line items for a user+category+date combination
    @Query("""
        SELECT li FROM BudgetLineItem li
        JOIN li.budget b
        WHERE b.userId = :userId
          AND b.status = 'ACTIVE'
          AND b.startDate <= :date
          AND b.endDate >= :date
          AND LOWER(li.category) = LOWER(:category)
        ORDER BY b.startDate DESC
    """)
    List<BudgetLineItem> findActiveLineItems(
        @Param("userId") UUID userId,
        @Param("category") String category,
        @Param("date") LocalDate date
    );
}
```

```java
// fintrack-budget: BudgetEventListener.java (updated)

@EventListener
@Transactional
public void onTransactionCreated(TransactionCreatedEvent event) {
    if (event.isExcludedFromBudget()) return;
    if (event.getType() != TransactionType.EXPENSE) return;

    List<BudgetLineItem> items = lineItemRepository.findActiveLineItems(
        event.getUserId(),
        event.getCategoryName(),
        event.getTransactionDate()
    );

    if (items.isEmpty()) return;

    BudgetLineItem item = items.get(0);

    // ✅ Single atomic UPDATE — safe under concurrent load
    lineItemRepository.atomicUpdateActual(item.getId(), event.getAmount());

    // Re-fetch for alert check (fresh value after atomic update)
    lineItemRepository.findById(item.getId())
        .ifPresent(this::publishAlertIfNeeded);
}

@EventListener
@Transactional
public void onTransactionDeleted(TransactionDeletedEvent event) {
    if (event.getType() != TransactionType.EXPENSE) return;

    lineItemRepository.findActiveLineItems(
        event.getUserId(),
        event.getCategoryName(),
        event.getTransactionDate()
    ).stream().findFirst().ifPresent(item ->
        // Negative delta = reversal; GREATEST(0, ...) prevents going below zero
        lineItemRepository.atomicUpdateActual(item.getId(), event.getAmount().negate())
    );
}
```

### 2.3 Idempotency Infrastructure

**Schema:**

```sql
-- auth schema (shared, used by all modules)
CREATE TABLE auth.idempotency_keys (
    key             VARCHAR(255) PRIMARY KEY,
    user_id         UUID NOT NULL,
    endpoint        VARCHAR(255) NOT NULL,
    request_hash    VARCHAR(64),               -- SHA-256 of request body
    status_code     INT NOT NULL,
    response_body   JSONB NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    expires_at      TIMESTAMPTZ NOT NULL       -- NOW() + INTERVAL '24 hours'
);

CREATE INDEX idx_idempotency_expires ON auth.idempotency_keys(expires_at);

-- Cleanup job removes expired keys
-- DELETE FROM auth.idempotency_keys WHERE expires_at < NOW();
```

**Spring Filter Implementation:**

```java
// fintrack-common: IdempotencyFilter.java

@Component
@Order(2)                              // After JWT filter, before controllers
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String HEADER = "Idempotency-Key";
    private static final Set<String> IDEMPOTENT_METHODS =
        Set.of("POST", "PUT", "PATCH", "DELETE");

    private final IdempotencyRepository repository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String key = request.getHeader(HEADER);
        String method = request.getMethod();

        // Only apply to state-changing methods with idempotency key
        if (key == null || !IDEMPOTENT_METHODS.contains(method)) {
            chain.doFilter(request, response);
            return;
        }

        UUID userId = SecurityContextHolder.getContext()
            .getAuthentication() != null
            ? getCurrentUserId()
            : null;

        // Check for existing response
        Optional<IdempotencyKey> existing = repository.findById(key);
        if (existing.isPresent()) {
            IdempotencyKey stored = existing.get();

            // Return cached response
            response.setStatus(stored.getStatusCode());
            response.setContentType("application/json");
            response.getWriter().write(stored.getResponseBody().toString());
            return;
        }

        // Capture response for storage
        CachingResponseWrapper wrappedResponse = new CachingResponseWrapper(response);
        chain.doFilter(request, wrappedResponse);

        // Store result (only for 2xx and 4xx — not 5xx, those are retryable)
        int status = wrappedResponse.getStatus();
        if (status < 500) {
            IdempotencyKey record = new IdempotencyKey();
            record.setKey(key);
            record.setUserId(userId);
            record.setEndpoint(request.getRequestURI());
            record.setStatusCode(status);
            record.setResponseBody(wrappedResponse.getCapturedBody());
            record.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
            repository.save(record);
        }

        wrappedResponse.copyBodyToResponse();
    }
}
```

**Usage by clients:**

```http
POST /api/v1/expenses
Authorization: Bearer <token>
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
Content-Type: application/json

{
  "amount": 250.00,
  "categoryId": "uuid",
  "expenseDate": "2024-03-15"
}
```

```yaml
# OpenAPI spec addition (applies to ALL POST endpoints)
components:
  parameters:
    IdempotencyKey:
      name: Idempotency-Key
      in: header
      required: false
      schema:
        type: string
        format: uuid
      description: |
        Client-generated UUID for idempotent request deduplication.
        Same key within 24h returns the original response without re-executing.
        Required for financial write operations in production clients.
```

---

## 3. P0 — Backup & Point-in-Time Recovery

### 3.1 Tech Stack

| Component | Tool | Why |
|-----------|------|-----|
| Automated backups | `pg_dump` + cron OR managed (AWS RDS) | Daily full backup |
| PITR | PostgreSQL WAL archiving | Restore to any second |
| Backup storage | AWS S3 / Backblaze B2 (different region) | Geographic redundancy |
| Backup validation | Weekly restore test to staging | Proves backup is usable |
| Monitoring | Alert if backup job fails | Catch silent failures |

### 3.2 Implementation: Self-Managed PostgreSQL

```bash
# /etc/cron.d/fintrack-backup

# Daily backup at 1am
0 1 * * * postgres /opt/fintrack/scripts/backup.sh >> /var/log/fintrack-backup.log 2>&1

# Weekly restore test at 3am Sunday
0 3 * * 0 postgres /opt/fintrack/scripts/test-restore.sh >> /var/log/fintrack-restore-test.log 2>&1
```

```bash
#!/bin/bash
# /opt/fintrack/scripts/backup.sh

set -euo pipefail

DB_NAME="fintrack"
DB_USER="fintrack"
BACKUP_DIR="/var/backups/fintrack"
S3_BUCKET="s3://fintrack-backups-eu-west"   # Different region than app
DATE=$(date +%Y%m%d_%H%M%S)
BACKUP_FILE="$BACKUP_DIR/fintrack_$DATE.sql.gz"

mkdir -p "$BACKUP_DIR"

# Dump with compression
pg_dump -U "$DB_USER" -d "$DB_NAME" \
  --format=custom \
  --compress=9 \
  --file="$BACKUP_FILE"

# Upload to S3 with server-side encryption
aws s3 cp "$BACKUP_FILE" "$S3_BUCKET/daily/" \
  --sse aws:kms \
  --storage-class STANDARD_IA

# Keep 30 days locally
find "$BACKUP_DIR" -name "*.sql.gz" -mtime +30 -delete

# Remove S3 backups older than 90 days
aws s3 ls "$S3_BUCKET/daily/" \
  | awk '{print $4}' \
  | while read key; do
      date=$(echo $key | grep -oP '\d{8}')
      if [[ $(date -d "$date" +%s) -lt $(date -d "-90 days" +%s) ]]; then
          aws s3 rm "$S3_BUCKET/daily/$key"
      fi
    done

echo "Backup completed: $BACKUP_FILE"

# Alert on failure handled by cron exit code + email
```

### 3.3 WAL Archiving for PITR

```ini
# postgresql.conf additions

wal_level = replica
archive_mode = on
archive_command = 'aws s3 cp %p s3://fintrack-wal-archive/wal/%f'
archive_timeout = 300              # Archive WAL every 5 minutes minimum

# Recovery settings
restore_command = 'aws s3 cp s3://fintrack-wal-archive/wal/%f %p'
```

### 3.4 Recovery Procedure (Document This Before Go-Live)

```bash
# PITR restore to a specific point in time
# Run this on a recovery server, NOT on production

# Step 1: Restore base backup
aws s3 cp s3://fintrack-backups-eu-west/daily/fintrack_20240315_010000.sql.gz .
pg_restore -d fintrack_recovery fintrack_20240315_010000.sql.gz

# Step 2: Create recovery config
cat > /var/lib/postgresql/data/recovery.conf << EOF
restore_command = 'aws s3 cp s3://fintrack-wal-archive/wal/%f %p'
recovery_target_time = '2024-03-15 14:30:00 UTC'   # Target time
recovery_target_action = 'promote'
EOF

# Step 3: Start PostgreSQL — it will apply WAL until target time
pg_ctl start

# Step 4: Validate data correctness before switching traffic
psql -d fintrack_recovery -c "SELECT COUNT(*) FROM expense.expenses;"
psql -d fintrack_recovery -c "SELECT MAX(created_at) FROM personal.transactions;"

# Step 5: Switch app to recovery DB (update connection string)
# Step 6: Rename and promote as new primary
```

**Schema addition — backup audit log:**

```sql
CREATE TABLE auth.backup_audit (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    backup_type     VARCHAR(20) NOT NULL,          -- DAILY | WAL | RESTORE_TEST
    status          VARCHAR(20) NOT NULL,          -- SUCCESS | FAILED
    file_name       VARCHAR(500),
    file_size_bytes BIGINT,
    duration_ms     INT,
    error_message   TEXT,
    executed_at     TIMESTAMPTZ DEFAULT NOW()
);
```

---

## 4. P0 — Secret Management

### 4.1 Tech Stack

| Environment | Tool | Cost |
|-------------|------|------|
| Local dev | `.env` file (gitignored) | Free |
| Staging | Docker secrets or env vars via CI | Free |
| Production | AWS Secrets Manager | ~$0.40/secret/month |
| Alternative | HashiCorp Vault (self-hosted) | Free (ops overhead) |
| Alternative | Doppler | Free tier available |

### 4.2 AWS Secrets Manager Integration

```xml
<!-- pom.xml: fintrack-app -->
<dependency>
    <groupId>io.awspring.cloud</groupId>
    <artifactId>spring-cloud-aws-secrets-manager-config</artifactId>
    <version>3.1.0</version>
</dependency>
```

```yaml
# application-prod.yml
spring:
  config:
    import: "aws-secretsmanager:/fintrack/prod/"

# AWS Secrets Manager stores:
# /fintrack/prod/database     → {"url":"...", "username":"...", "password":"..."}
# /fintrack/prod/jwt          → {"secret":"...", "kid":"v1"}
# /fintrack/prod/redis        → {"host":"...", "password":"..."}
# /fintrack/prod/storage      → {"accessKey":"...", "secretKey":"..."}
# /fintrack/prod/smtp         → {"host":"...", "username":"...", "password":"..."}
```

```java
// fintrack-common: SecretsConfig.java

@Configuration
@Profile("prod")
public class SecretsConfig {

    // Spring Cloud AWS auto-injects from Secrets Manager
    // These are available as @Value or via Environment

    @Bean
    public DataSource dataSource(
            @Value("${database.url}") String url,
            @Value("${database.username}") String username,
            @Value("${database.password}") String password) {

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(20);
        return new HikariDataSource(config);
    }
}
```

### 4.3 Secret Rotation Without Downtime

```java
// fintrack-auth: RotatableJwtService.java
// Supports multiple active keys during rotation window

@Service
public class RotatableJwtService {

    // Map of keyId → secret (loaded from Secrets Manager)
    private final Map<String, String> activeKeys;
    private final String currentKeyId;       // "v2" (newest)
    private final String previousKeyId;      // "v1" (still valid during rotation)

    public String generateToken(UUID userId, ...) {
        return Jwts.builder()
            .setHeaderParam("kid", currentKeyId)   // Embed key ID in token
            .setSubject(userId.toString())
            // ... other claims
            .signWith(Keys.hmacShaKeyFor(
                activeKeys.get(currentKeyId).getBytes()))
            .compact();
    }

    public Claims validateToken(String token) {
        // Extract kid from header before validating
        String kid = (String) Jwts.parserBuilder()
            .build()
            .parseClaimsJwt(token.substring(0, token.lastIndexOf('.')))
            .getHeader()
            .get("kid");

        String secret = activeKeys.get(kid);
        if (secret == null) throw new InvalidTokenException("Unknown key ID: " + kid);

        return Jwts.parserBuilder()
            .setSigningKey(Keys.hmacShaKeyFor(secret.getBytes()))
            .build()
            .parseClaimsJws(token)
            .getBody();
    }
}
```

**Rotation procedure:**

```
Day 0:  activeKeys = {v1: secret_v1}       currentKeyId = v1
Day 1:  activeKeys = {v1: secret_v1,       currentKeyId = v2
                       v2: secret_v2}       (new tokens use v2, old v1 tokens still valid)
Day 8:  activeKeys = {v2: secret_v2}       currentKeyId = v2
        (v1 removed — all tokens issued before Day 1 have expired by now)
```

---

## 5. P0 — Auth Hardening

### 5.1 Login Brute-Force Protection

**Schema:**

```sql
CREATE TABLE auth.login_attempts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(255) NOT NULL,
    ip_address      INET NOT NULL,
    success         BOOLEAN NOT NULL,
    attempted_at    TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_login_attempts_email_time
    ON auth.login_attempts(email, attempted_at DESC);

CREATE INDEX idx_login_attempts_ip_time
    ON auth.login_attempts(ip_address, attempted_at DESC);

-- Account lockout table
CREATE TABLE auth.account_lockouts (
    email           VARCHAR(255) PRIMARY KEY,
    locked_until    TIMESTAMPTZ NOT NULL,
    failure_count   INT DEFAULT 0,
    last_attempt_at TIMESTAMPTZ DEFAULT NOW()
);
```

**Service Logic:**

```java
// fintrack-auth: LoginAttemptService.java

@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int MAX_FAILURES_BEFORE_LOCKOUT = 5;
    private static final Duration BASE_LOCKOUT = Duration.ofMinutes(1);

    private final LoginAttemptRepository attemptRepository;
    private final AccountLockoutRepository lockoutRepository;
    private final ApplicationEventPublisher eventPublisher;

    public void checkNotLocked(String email) {
        lockoutRepository.findById(email).ifPresent(lockout -> {
            if (lockout.getLockedUntil().isAfter(Instant.now())) {
                long secondsRemaining = Duration.between(
                    Instant.now(), lockout.getLockedUntil()).getSeconds();
                throw new AccountLockedException(
                    "Account locked. Try again in " + secondsRemaining + " seconds.");
            }
        });
    }

    @Transactional
    public void recordFailure(String email, String ipAddress) {
        // Record attempt
        attemptRepository.save(new LoginAttempt(email, ipAddress, false));

        // Count recent failures (last 15 minutes)
        int recentFailures = attemptRepository.countFailuresSince(
            email, Instant.now().minus(Duration.ofMinutes(15)));

        if (recentFailures >= MAX_FAILURES_BEFORE_LOCKOUT) {
            // Exponential backoff: 1min, 5min, 30min, 2hr, 24hr
            Duration lockoutDuration = BASE_LOCKOUT.multipliedBy(
                (long) Math.pow(5, Math.min(recentFailures - MAX_FAILURES_BEFORE_LOCKOUT, 4)));

            AccountLockout lockout = lockoutRepository
                .findById(email)
                .orElse(new AccountLockout(email));
            lockout.setLockedUntil(Instant.now().plus(lockoutDuration));
            lockout.setFailureCount(recentFailures);
            lockoutRepository.save(lockout);

            // Alert security team for persistent attackers
            if (recentFailures >= 20) {
                eventPublisher.publishEvent(
                    new SecurityAlertEvent(email, ipAddress, "BRUTE_FORCE_DETECTED", recentFailures));
            }
        }
    }

    @Transactional
    public void recordSuccess(String email) {
        // Clear lockout on successful login
        lockoutRepository.deleteById(email);
        attemptRepository.save(new LoginAttempt(email, null, true));
    }
}
```

**Updated AuthController:**

```java
@PostMapping("/auth/login")
public ResponseEntity<ApiResponse<AuthResponse>> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest) {

    String email = request.getEmail().toLowerCase().trim();
    String ip = getClientIp(httpRequest);

    // Check lockout BEFORE touching the database for credentials
    loginAttemptService.checkNotLocked(email);

    try {
        AuthResponse response = authService.authenticate(email, request.getPassword());
        loginAttemptService.recordSuccess(email);
        return ResponseEntity.ok(ApiResponse.success(response));

    } catch (BadCredentialsException e) {
        loginAttemptService.recordFailure(email, ip);
        // Always return the same message — don't reveal if email exists
        throw new AuthenticationFailedException("Invalid email or password");
    }
}
```

**OpenAPI spec update:**

```yaml
/auth/login:
  post:
    summary: Authenticate user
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
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/ErrorResponse'
            example:
              success: false
              error:
                code: AUTHENTICATION_FAILED
                message: "Invalid email or password"
      '423':
        description: Account temporarily locked due to too many failed attempts
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/ErrorResponse'
            example:
              success: false
              error:
                code: ACCOUNT_LOCKED
                message: "Account locked. Try again in 247 seconds."
                details:
                  - field: email
                    issue: too_many_failed_attempts
      '429':
        description: Rate limit exceeded (IP-level)
        headers:
          Retry-After:
            schema: { type: integer }
            description: Seconds until rate limit resets
```

---

## 6. P1 — File Upload Security

### 6.1 Validation Pipeline

```java
// fintrack-ocr: FileValidationService.java

@Service
public class FileValidationService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;  // 10MB
    private static final Map<String, byte[]> MAGIC_BYTES = Map.of(
        "application/pdf", new byte[]{0x25, 0x50, 0x44, 0x46},          // %PDF
        "image/jpeg",      new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF},
        "image/png",       new byte[]{(byte)0x89, 0x50, 0x4E, 0x47},
        "image/webp",      new byte[]{0x52, 0x49, 0x46, 0x46}
    );
    private static final Set<String> ALLOWED_TYPES = MAGIC_BYTES.keySet();

    public ValidatedFile validate(MultipartFile file) {
        // 1. Size check — before reading file content
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new FileValidationException(
                "FILE_TOO_LARGE",
                "File size " + file.getSize() + " exceeds maximum " + MAX_FILE_SIZE + " bytes"
            );
        }

        // 2. Magic byte check — actual content, not extension or Content-Type header
        String detectedType = detectMimeType(file);
        if (!ALLOWED_TYPES.contains(detectedType)) {
            throw new FileValidationException(
                "INVALID_FILE_TYPE",
                "File type '" + detectedType + "' is not allowed. Accepted: PDF, JPEG, PNG, WEBP"
            );
        }

        // 3. Filename sanitization
        String safeName = sanitizeFilename(file.getOriginalFilename());

        // 4. Generate storage key (never expose original filename in storage)
        String storageKey = generateStorageKey(detectedType);

        return new ValidatedFile(file, detectedType, safeName, storageKey);
    }

    private String detectMimeType(MultipartFile file) throws IOException {
        byte[] header = new byte[8];
        try (InputStream is = file.getInputStream()) {
            is.read(header);
        }

        for (Map.Entry<String, byte[]> entry : MAGIC_BYTES.entrySet()) {
            byte[] magic = entry.getValue();
            boolean matches = true;
            for (int i = 0; i < magic.length; i++) {
                if (header[i] != magic[i]) { matches = false; break; }
            }
            if (matches) return entry.getKey();
        }

        throw new FileValidationException("UNRECOGNIZED_FILE_TYPE",
            "Cannot determine file type from content");
    }

    private String sanitizeFilename(String original) {
        if (original == null) return "upload";
        // Remove path separators, null bytes, and non-ASCII
        return original.replaceAll("[^a-zA-Z0-9._-]", "_")
                       .replaceAll("\\.\\.", "")
                       .substring(0, Math.min(original.length(), 100));
    }

    private String generateStorageKey(String mimeType) {
        String ext = switch (mimeType) {
            case "application/pdf" -> "pdf";
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "bin";
        };
        // Pattern: {orgOrUserId}/{year}/{month}/{uuid}.{ext}
        // Assembled by caller with security context
        return UUID.randomUUID() + "." + ext;
    }
}
```

### 6.2 Pre-Signed URL Strategy

**Never store full public URLs. Store only the object key and generate pre-signed URLs at request time.**

```sql
-- WRONG (current): stores full public URL
receipt_url VARCHAR(500)   -- 'https://s3.amazonaws.com/bucket/file.pdf'

-- CORRECT: stores only the object key
receipt_key VARCHAR(500)   -- 'org-uuid/2024/03/uuid.pdf'
```

```java
// fintrack-common: StorageService.java

@Service
public class StorageService {

    private final S3Presigner presigner;
    private final String bucketName;

    // Store file — returns only the key, never the URL
    public String store(ValidatedFile file, String orgOrUserId) {
        String key = buildKey(orgOrUserId, file.getStorageKey());

        PutObjectRequest putRequest = PutObjectRequest.builder()
            .bucket(bucketName)
            .key(key)
            .contentType(file.getMimeType())
            .serverSideEncryption(ServerSideEncryption.AES256)
            .build();

        s3Client.putObject(putRequest,
            RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

        return key;  // Return key, not URL
    }

    // Generate pre-signed URL valid for 15 minutes
    public String generatePresignedUrl(String key) {
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(Duration.ofMinutes(15))
            .getObjectRequest(r -> r.bucket(bucketName).key(key))
            .build();

        return presigner.presignGetObject(presignRequest)
                        .url()
                        .toString();
    }

    // Called when returning file references in API responses
    public String resolveUrl(String key) {
        if (key == null) return null;
        return generatePresignedUrl(key);
    }

    private String buildKey(String ownerId, String filename) {
        LocalDate now = LocalDate.now();
        return "%s/%d/%02d/%s".formatted(ownerId, now.getYear(), now.getMonthValue(), filename);
    }
}
```

**OpenAPI schema — file references always return resolved URLs:**

```yaml
components:
  schemas:
    # All file reference fields in responses use this pattern:
    FileReference:
      type: object
      properties:
        key:
          type: string
          description: Internal storage key (never a public URL)
          example: "org-uuid/2024/03/invoice-uuid.pdf"
        url:
          type: string
          description: Pre-signed URL valid for 15 minutes
          example: "https://s3.amazonaws.com/bucket/...?X-Amz-Expires=900&..."
        expiresAt:
          type: string
          format: date-time
          description: When the pre-signed URL expires

    # Example: ExpenseResponse uses FileReference for receipt
    ExpenseResponse:
      type: object
      properties:
        id:       { type: string, format: uuid }
        amount:   { type: number }
        receipt:
          $ref: '#/components/schemas/FileReference'
          nullable: true

    # File upload error response
    FileUploadError:
      type: object
      properties:
        success: { type: boolean, example: false }
        error:
          type: object
          properties:
            code:
              type: string
              enum: [FILE_TOO_LARGE, INVALID_FILE_TYPE, UNRECOGNIZED_FILE_TYPE, UPLOAD_FAILED]
            message: { type: string }
            details:
              type: object
              properties:
                maxSizeBytes:   { type: integer, example: 10485760 }
                actualSizeBytes: { type: integer }
                allowedTypes:
                  type: array
                  items: { type: string }
                  example: ["application/pdf", "image/jpeg", "image/png"]
```

---

## 7. P1 — Async Job Infrastructure

### 7.1 Problem

OCR on a 5MB PDF via AWS Textract: 15-30 seconds.
PDF report generation: 5-10 seconds.
CSV bulk import (1000 rows): 10-20 seconds.

All currently synchronous — client times out, retries, creates duplicates.

### 7.2 Tech Stack

| Component | Tool | Why |
|-----------|------|-----|
| Job queue | PostgreSQL-backed (`job_queue` table) | No extra infra, reliable |
| Job processor | Spring `@Async` + thread pool | Simple, enough for early stage |
| Job tracking | `job_queue` table + API endpoint | Client polls for status |
| Future upgrade | Redis Streams or Kafka | When job volume exceeds ~100/minute |

### 7.3 Schema

```sql
CREATE TABLE auth.job_queue (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type            VARCHAR(50) NOT NULL,    -- OCR_INVOICE | GENERATE_REPORT | BULK_IMPORT
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                                            -- PENDING | PROCESSING | COMPLETED | FAILED
    user_id         UUID NOT NULL,
    org_id          UUID,
    input_data      JSONB NOT NULL,          -- job-specific input (e.g., {storageKey: "..."})
    output_data     JSONB,                   -- result on completion
    error_message   TEXT,                   -- failure reason
    retry_count     INT DEFAULT 0,
    max_retries     INT DEFAULT 3,
    priority        INT DEFAULT 5,           -- 1=highest, 10=lowest
    scheduled_at    TIMESTAMPTZ DEFAULT NOW(),
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_jobs_status_priority
    ON auth.job_queue(status, priority, scheduled_at)
    WHERE status = 'PENDING';

CREATE INDEX idx_jobs_user ON auth.job_queue(user_id, created_at DESC);
```

### 7.4 Job API

```yaml
openapi: 3.0.3
paths:

  /jobs/{jobId}:
    get:
      summary: Poll job status
      description: |
        Poll this endpoint after submitting an async operation.
        Recommended polling interval: 2s for first 30s, then 5s.
      tags: [Jobs]
      security: [BearerAuth: []]
      parameters:
        - name: jobId
          in: path
          required: true
          schema: { type: string, format: uuid }
      responses:
        '200':
          description: Job status
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/JobStatusResponse'
        '404':
          description: Job not found or not owned by current user

components:
  schemas:
    JobStatusResponse:
      type: object
      properties:
        jobId:       { type: string, format: uuid }
        type:        { type: string, enum: [OCR_INVOICE, GENERATE_REPORT, BULK_IMPORT] }
        status:      { type: string, enum: [PENDING, PROCESSING, COMPLETED, FAILED] }
        progress:
          type: object
          nullable: true
          properties:
            percentage: { type: integer, minimum: 0, maximum: 100 }
            message:    { type: string, example: "Extracting text from page 2 of 4" }
        result:
          type: object
          nullable: true
          description: Present only when status=COMPLETED
          properties:
            # For OCR_INVOICE:
            invoiceId:    { type: string, format: uuid }
            ocrData:      { type: object }
            # For GENERATE_REPORT:
            downloadUrl:  { type: string }
            expiresAt:    { type: string, format: date-time }
            # For BULK_IMPORT:
            imported:     { type: integer }
            skipped:      { type: integer }
            errors:       { type: array, items: { type: object } }
        error:
          type: object
          nullable: true
          description: Present only when status=FAILED
          properties:
            code:    { type: string }
            message: { type: string }
            retryable: { type: boolean }
        createdAt:   { type: string, format: date-time }
        startedAt:   { type: string, format: date-time, nullable: true }
        completedAt: { type: string, format: date-time, nullable: true }

    # Example: Invoice upload now returns 202 with jobId instead of 201 with invoice
    AsyncAcceptedResponse:
      type: object
      properties:
        success: { type: boolean, example: true }
        data:
          type: object
          properties:
            jobId:    { type: string, format: uuid }
            status:   { type: string, example: "PENDING" }
            pollUrl:  { type: string, example: "/api/v1/jobs/uuid" }
            message:  { type: string, example: "Invoice uploaded. Processing OCR in background." }
```

**Updated invoice upload — now async:**

```yaml
/invoices:
  post:
    summary: Upload invoice (async OCR processing)
    tags: [Invoices]
    responses:
      '202':    # ← Changed from 201 to 202 Accepted
        description: Invoice accepted for processing. Poll jobId for completion.
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/AsyncAcceptedResponse'
```

### 7.5 Job Processor Implementation

```java
// fintrack-common: JobProcessorService.java

@Service
@RequiredArgsConstructor
public class JobProcessorService {

    private final JobQueueRepository jobRepository;
    private final OcrService ocrService;
    private final ReportService reportService;
    private final ApplicationEventPublisher eventPublisher;

    @Async("jobExecutor")       // Custom thread pool (see config below)
    @Transactional
    public void processJob(UUID jobId) {
        JobQueue job = jobRepository.findById(jobId)
            .orElseThrow(() -> new JobNotFoundException(jobId));

        job.setStatus(JobStatus.PROCESSING);
        job.setStartedAt(Instant.now());
        jobRepository.save(job);

        try {
            Object result = switch (job.getType()) {
                case "OCR_INVOICE"     -> processOcrJob(job);
                case "GENERATE_REPORT" -> processReportJob(job);
                case "BULK_IMPORT"     -> processBulkImportJob(job);
                default -> throw new UnsupportedJobTypeException(job.getType());
            };

            job.setStatus(JobStatus.COMPLETED);
            job.setOutputData(objectMapper.valueToTree(result));
            job.setCompletedAt(Instant.now());

        } catch (Exception e) {
            job.setRetryCount(job.getRetryCount() + 1);

            if (job.getRetryCount() >= job.getMaxRetries()) {
                job.setStatus(JobStatus.FAILED);
                job.setErrorMessage(e.getMessage());
                job.setCompletedAt(Instant.now());
            } else {
                // Back to PENDING for retry
                job.setStatus(JobStatus.PENDING);
                job.setScheduledAt(Instant.now()
                    .plus(Duration.ofSeconds((long) Math.pow(2, job.getRetryCount()) * 30)));
            }
        }

        jobRepository.save(job);
    }
}

// Thread pool configuration
@Configuration
public class AsyncConfig implements AsyncConfigurer {

    @Bean("jobExecutor")
    public Executor jobExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("job-worker-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
```

---

## 8. P1 — Soft Delete Strategy

### 8.1 Schema Changes

All financial tables need soft delete. Hard deletes are forbidden on financial records.

```sql
-- Migration: V009__add_soft_delete.sql

-- Add deleted_at to all financial tables
ALTER TABLE expense.expenses          ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE expense.approval_requests ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE invoice.invoices          ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE personal.transactions     ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE personal.bank_accounts    ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE budget.budgets            ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE budget.budget_line_items  ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE savings.savings_goals     ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE savings.contributions     ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE split.split_expenses      ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE tax.deductions            ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE subscription.subscriptions ADD COLUMN deleted_at TIMESTAMPTZ;

-- Add deleted_by for audit
ALTER TABLE expense.expenses          ADD COLUMN deleted_by UUID;
ALTER TABLE personal.transactions     ADD COLUMN deleted_by UUID;
-- (repeat for other tables)

-- Partial indexes: queries filter WHERE deleted_at IS NULL
-- These indexes are smaller and faster than full table indexes
CREATE INDEX idx_expenses_active     ON expense.expenses(org_id, status, expense_date)     WHERE deleted_at IS NULL;
CREATE INDEX idx_transactions_active ON personal.transactions(user_id, transaction_date)  WHERE deleted_at IS NULL;
CREATE INDEX idx_invoices_active     ON invoice.invoices(org_id, status, due_date)         WHERE deleted_at IS NULL;
CREATE INDEX idx_budgets_active      ON budget.budgets(user_id, status)                    WHERE deleted_at IS NULL;
```

### 8.2 Base Entity

```java
// fintrack-common: SoftDeletableEntity.java

@MappedSuperclass
public abstract class SoftDeletableEntity extends AuditEntity {

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void softDelete(UUID deletedBy) {
        this.deletedAt = Instant.now();
        this.deletedBy = deletedBy;
    }
}

// fintrack-common: SoftDeleteRepository.java (custom base repo)
@NoRepositoryBean
public interface SoftDeleteRepository<T extends SoftDeletableEntity, ID>
        extends JpaRepository<T, ID> {

    // Hibernate @Where annotation on entities handles filtering
    // @Where(clause = "deleted_at IS NULL")  ← add to each @Entity class
}
```

### 8.3 Delete API Behavior

```yaml
# All DELETE endpoints return 204 with no body
# Soft delete is invisible to the caller — they get the same response

DELETE /api/v1/expenses/{id}:
  responses:
    '204':
      description: Expense deleted
    '404':
      description: Expense not found or already deleted
    '422':
      description: Cannot delete expense in current state
      content:
        application/json:
          schema:
            $ref: '#/components/schemas/ErrorResponse'
          example:
            success: false
            error:
              code: INVALID_STATE_TRANSITION
              message: "Cannot delete an expense with status APPROVED. Contact your administrator."
```

---

## 9. P1 — Row-Level Security

### 9.1 PostgreSQL RLS Implementation

RLS makes multi-tenant data isolation enforced at the database layer — **even if application code forgets to filter by org_id or user_id, the database silently returns no rows.**

```sql
-- Migration: V010__enable_rls.sql

-- Enable RLS on all tenant-sensitive tables
ALTER TABLE expense.expenses              ENABLE ROW LEVEL SECURITY;
ALTER TABLE expense.approval_requests     ENABLE ROW LEVEL SECURITY;
ALTER TABLE invoice.invoices              ENABLE ROW LEVEL SECURITY;
ALTER TABLE personal.transactions         ENABLE ROW LEVEL SECURITY;
ALTER TABLE budget.budgets                ENABLE ROW LEVEL SECURITY;
ALTER TABLE savings.savings_goals         ENABLE ROW LEVEL SECURITY;
ALTER TABLE split.groups                  ENABLE ROW LEVEL SECURITY;
ALTER TABLE tax.deductions                ENABLE ROW LEVEL SECURITY;
ALTER TABLE subscription.subscriptions    ENABLE ROW LEVEL SECURITY;

-- Create RLS policies
-- Individual data: user sees only their own rows
CREATE POLICY user_isolation ON personal.transactions
    USING (user_id = current_setting('app.current_user_id')::uuid);

-- Org data: user sees only rows belonging to their org
CREATE POLICY org_isolation ON expense.expenses
    USING (
        org_id = current_setting('app.current_org_id')::uuid
        OR
        -- Individuals: their own expenses only
        (org_id IS NULL AND user_id = current_setting('app.current_user_id')::uuid)
    );

CREATE POLICY org_isolation ON invoice.invoices
    USING (org_id = current_setting('app.current_org_id')::uuid);

CREATE POLICY org_isolation ON budget.budgets
    USING (
        user_id = current_setting('app.current_user_id')::uuid
        OR org_id = current_setting('app.current_org_id')::uuid
    );

-- App DB user bypasses RLS for migrations/admin
-- Application role is a regular role (not superuser)
CREATE ROLE fintrack_app LOGIN PASSWORD '...';
CREATE ROLE fintrack_admin LOGIN PASSWORD '...';
GRANT fintrack_admin TO postgres;
ALTER TABLE expense.expenses FORCE ROW LEVEL SECURITY;
-- fintrack_admin is BYPASSRLS; fintrack_app is not
```

```java
// fintrack-common: RlsSessionFilter.java

@Component
@Order(3)  // After JWT filter
public class RlsSessionFilter extends OncePerRequestFilter {

    private final DataSource dataSource;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.isAuthenticated()) {
            FinTrackUser user = (FinTrackUser) auth.getPrincipal();

            // Set PostgreSQL session variables for RLS
            try (Connection conn = dataSource.getConnection();
                 Statement stmt = conn.createStatement()) {

                stmt.execute("SET LOCAL app.current_user_id = '" + user.getId() + "'");
                stmt.execute("SET LOCAL app.current_org_id = '"  +
                    (user.getOrgId() != null ? user.getOrgId() : UUID.randomUUID()) + "'");
            }
        }

        chain.doFilter(request, response);
    }
}
```

---

## 10. P1 — API Versioning

### 10.1 Strategy

Use **URL versioning** (`/api/v1/`, `/api/v2/`) — most explicit, easiest for clients to reason about.

### 10.2 Implementation

```java
// All controllers use versioned base path
@RestController
@RequestMapping("/api/v1/expenses")       // Current version
public class ExpenseController { ... }

@RestController
@RequestMapping("/api/v2/expenses")       // Breaking change version
public class ExpenseV2Controller { ... }
```

### 10.3 Deprecation Headers

```java
// fintrack-common: DeprecationHeaderFilter.java

@Component
public class DeprecationHeaderFilter extends OncePerRequestFilter {

    private static final Map<String, DeprecationInfo> DEPRECATED_ENDPOINTS = Map.of(
        "/api/v1/subscriptions", new DeprecationInfo(
            "2024-06-01",           // Deprecation date
            "2024-09-01",           // Sunset date (will stop working)
            "/api/v2/subscriptions" // Successor
        )
    );

    @Override
    protected void doFilterInternal(HttpServletRequest req,
                                    HttpServletResponse res,
                                    FilterChain chain) throws ServletException, IOException {
        String path = req.getRequestURI();

        DEPRECATED_ENDPOINTS.entrySet().stream()
            .filter(e -> path.startsWith(e.getKey()))
            .findFirst()
            .ifPresent(e -> {
                DeprecationInfo info = e.getValue();
                res.setHeader("Deprecation", "true");
                res.setHeader("Sunset", info.sunsetDate());
                res.setHeader("Link",
                    "</api/v2" + path.substring("/api/v1".length()) + ">; rel=\"successor-version\"");
                res.setHeader("Warning",
                    "299 - \"This endpoint is deprecated. Migrate to " + info.successor() + " by " + info.sunsetDate() + "\"");
            });

        chain.doFilter(req, res);
    }
}
```

---

## 11. P1 — Observability Stack

### 11.1 Tech Stack

| Layer | Tool | Purpose |
|-------|------|---------|
| Metrics | Micrometer + Prometheus | Counters, histograms, gauges |
| Visualization | Grafana | Dashboards |
| Logging | Logback + Logstash encoder | Structured JSON logs |
| Log aggregation | Loki (or CloudWatch) | Queryable log storage |
| Alerting | Alertmanager | PagerDuty/Slack/email |
| Tracing | Micrometer Tracing + Zipkin | Distributed request tracing |

### 11.2 Custom Business Metrics

```java
// fintrack-common: FinTrackMetrics.java

@Component
public class FinTrackMetrics {

    private final Counter expenseCreated;
    private final Counter expenseApproved;
    private final Counter expenseRejected;
    private final Counter ocrSuccess;
    private final Counter ocrFailure;
    private final Timer ocrDuration;
    private final Gauge pendingApprovals;
    private final Counter budgetAlertsFired;

    public FinTrackMetrics(MeterRegistry registry,
                           ApprovalRepository approvalRepository) {

        this.expenseCreated = Counter.builder("fintrack.expense.created")
            .description("Total expenses created")
            .tag("version", "v1")
            .register(registry);

        this.expenseApproved = Counter.builder("fintrack.expense.approved")
            .register(registry);

        this.expenseRejected = Counter.builder("fintrack.expense.rejected")
            .register(registry);

        this.ocrSuccess = Counter.builder("fintrack.ocr.success")
            .register(registry);

        this.ocrFailure = Counter.builder("fintrack.ocr.failure")
            .register(registry);

        this.ocrDuration = Timer.builder("fintrack.ocr.duration")
            .description("OCR processing time")
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(registry);

        this.budgetAlertsFired = Counter.builder("fintrack.budget.alerts")
            .register(registry);

        // Gauge: live count from DB — polled every scrape interval
        this.pendingApprovals = Gauge.builder("fintrack.approvals.pending",
            approvalRepository, repo -> repo.countByStatus("PENDING"))
            .register(registry);
    }

    public void recordExpenseCreated() { expenseCreated.increment(); }
    public void recordExpenseApproved() { expenseApproved.increment(); }
    public void recordOcrSuccess(Duration duration) {
        ocrSuccess.increment();
        ocrDuration.record(duration);
    }
    public void recordOcrFailure() { ocrFailure.increment(); }
    public void recordBudgetAlert() { budgetAlertsFired.increment(); }
}
```

### 11.3 Structured Logging

```xml
<!-- logback-spring.xml -->
<configuration>
  <springProfile name="prod">
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
      <encoder class="net.logstash.logback.encoder.LogstashEncoder">
        <customFields>{"app":"fintrack","env":"prod","version":"${APP_VERSION}"}</customFields>
        <fieldNames>
          <timestamp>timestamp</timestamp>
          <message>message</message>
          <logger>logger</logger>
          <level>level</level>
        </fieldNames>
      </encoder>
    </appender>
    <root level="INFO">
      <appender-ref ref="STDOUT"/>
    </root>
  </springProfile>
</configuration>
```

Every log line in production:
```json
{
  "timestamp": "2024-03-15T14:32:01.123Z",
  "level": "INFO",
  "message": "Expense created",
  "app": "fintrack",
  "env": "prod",
  "traceId": "abc123def456",
  "requestId": "uuid-here",
  "userId": "user-uuid",
  "orgId": "org-uuid",
  "module": "expense",
  "action": "createExpense",
  "duration": 45,
  "expenseId": "expense-uuid",
  "amount": 250.00
}
```

### 11.4 Alert Rules

```yaml
# prometheus/alerts.yml

groups:
  - name: fintrack-production
    rules:

      - alert: HighErrorRate
        expr: |
          rate(http_server_requests_seconds_count{status=~"5.."}[5m])
          / rate(http_server_requests_seconds_count[5m]) > 0.01
        for: 5m
        labels: { severity: critical }
        annotations:
          summary: "Error rate above 1% for 5 minutes"
          runbook: "https://wiki/runbooks/high-error-rate"

      - alert: HighLatencyP99
        expr: |
          histogram_quantile(0.99,
            rate(http_server_requests_seconds_bucket[5m])) > 2
        for: 5m
        labels: { severity: warning }
        annotations:
          summary: "P99 latency above 2 seconds"

      - alert: PendingApprovalBacklog
        expr: fintrack_approvals_pending > 50
        for: 30m
        labels: { severity: warning }
        annotations:
          summary: "More than 50 expenses pending approval for 30+ minutes"

      - alert: OcrFailureRateHigh
        expr: |
          rate(fintrack_ocr_failure_total[10m])
          / (rate(fintrack_ocr_success_total[10m]) + rate(fintrack_ocr_failure_total[10m]))
          > 0.05
        for: 10m
        labels: { severity: warning }
        annotations:
          summary: "OCR failure rate above 5%"

      - alert: DatabaseConnectionPoolExhausted
        expr: hikaricp_connections_pending > 5
        for: 2m
        labels: { severity: critical }
        annotations:
          summary: "HikariCP connection pool has 5+ pending requests"

      - alert: BackupFailed
        expr: |
          time() - fintrack_backup_last_success_timestamp_seconds > 86400 + 3600
        labels: { severity: critical }
        annotations:
          summary: "Database backup has not succeeded in 25+ hours"

      - alert: InstanceDown
        expr: up{job="fintrack-app"} == 0
        for: 1m
        labels: { severity: critical }
        annotations:
          summary: "FinTrack instance {{ $labels.instance }} is down"
```

---

## 12. P1 — CI/CD Pipeline

### 12.1 Pipeline Design

```
Developer pushes → GitHub Actions:

  [1] Build & Unit Tests     (2-3 min)
       ↓ pass
  [2] Integration Tests      (5-8 min)
       ↓ pass
  [3] Security Scan          (2-3 min)
       ↓ pass
  [4] Build Docker Image     (2-3 min)
       ↓ pass
  [5] Deploy to Staging      (2 min)
       ↓
  [6] Smoke Tests on Staging (3 min)
       ↓ pass
  [7] Deploy to Production   (manual approval gate)
       ↓
  [8] Smoke Tests on Prod    (2 min)
       ↓ fail → auto-rollback
```

### 12.2 GitHub Actions Workflow

```yaml
# .github/workflows/deploy.yml
name: Build, Test, Deploy

on:
  push:
    branches: [main, develop]
  pull_request:
    branches: [main]

env:
  REGISTRY: ghcr.io
  IMAGE_NAME: ${{ github.repository }}/fintrack-app

jobs:

  test:
    name: Build & Test
    runs-on: ubuntu-latest
    services:
      postgres:
        image: postgres:16-alpine
        env:
          POSTGRES_DB: fintrack_test
          POSTGRES_USER: fintrack
          POSTGRES_PASSWORD: testpass
        ports: ["5432:5432"]
        options: --health-cmd pg_isready --health-interval 10s
      redis:
        image: redis:7-alpine
        ports: ["6379:6379"]

    steps:
      - uses: actions/checkout@v4

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'
          cache: maven

      - name: Run Flyway migrations
        run: |
          ./mvnw flyway:migrate -pl fintrack-app \
            -Dspring.datasource.url=jdbc:postgresql://localhost:5432/fintrack_test \
            -Dspring.datasource.username=fintrack \
            -Dspring.datasource.password=testpass

      - name: Unit Tests
        run: ./mvnw test -pl '!fintrack-test' --no-transfer-progress

      - name: Integration Tests
        run: ./mvnw test -pl fintrack-test -Dtest=IntegrationTestSuite
        env:
          SPRING_DATASOURCE_URL: jdbc:postgresql://localhost:5432/fintrack_test
          SPRING_REDIS_HOST: localhost

      - name: Test Report
        uses: dorny/test-reporter@v1
        if: always()
        with:
          name: Test Results
          path: '**/target/surefire-reports/*.xml'
          reporter: java-junit

  security-scan:
    name: Security Scan
    runs-on: ubuntu-latest
    needs: test
    steps:
      - uses: actions/checkout@v4

      - name: OWASP Dependency Check
        uses: dependency-check/Dependency-Check_Action@main
        with:
          project: 'fintrack'
          path: '.'
          format: 'HTML'
          args: --failOnCVSS 8   # Fail on high/critical CVEs

      - name: Trivy Container Scan
        uses: aquasecurity/trivy-action@master
        with:
          scan-type: 'fs'
          security-checks: 'vuln,secret'
          severity: 'HIGH,CRITICAL'
          exit-code: '1'

  build-image:
    name: Build Docker Image
    runs-on: ubuntu-latest
    needs: [test, security-scan]
    if: github.ref == 'refs/heads/main'
    outputs:
      image-tag: ${{ steps.meta.outputs.tags }}

    steps:
      - uses: actions/checkout@v4

      - name: Docker meta
        id: meta
        uses: docker/metadata-action@v5
        with:
          images: ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}
          tags: |
            type=sha,prefix=sha-
            type=ref,event=branch

      - name: Build and push
        uses: docker/build-push-action@v5
        with:
          push: true
          tags: ${{ steps.meta.outputs.tags }}
          cache-from: type=gha
          cache-to: type=gha,mode=max

  deploy-staging:
    name: Deploy to Staging
    runs-on: ubuntu-latest
    needs: build-image
    environment: staging

    steps:
      - name: Deploy to staging
        run: |
          ssh deploy@staging.fintrack.app \
            "docker pull ${{ needs.build-image.outputs.image-tag }} && \
             docker compose up -d --no-deps app"

      - name: Smoke test staging
        run: |
          sleep 30
          curl -f https://staging.fintrack.app/actuator/health
          curl -f https://staging.fintrack.app/actuator/health/db

  deploy-production:
    name: Deploy to Production
    runs-on: ubuntu-latest
    needs: deploy-staging
    environment:
      name: production
      url: https://api.fintrack.app
    # Manual approval gate configured in GitHub environment settings

    steps:
      - name: Rolling deploy to production
        run: |
          # Kubernetes rolling update
          kubectl set image deployment/fintrack-app \
            app=${{ needs.build-image.outputs.image-tag }}
          kubectl rollout status deployment/fintrack-app --timeout=5m

      - name: Production smoke tests
        run: |
          sleep 15
          curl -f https://api.fintrack.app/actuator/health
          # Run minimal smoke test suite
          ./scripts/smoke-test-prod.sh

      - name: Rollback on failure
        if: failure()
        run: kubectl rollout undo deployment/fintrack-app
```

---

## 13. P2 — Compliance (DPDP + RBI)

### 13.1 DPDP Act Requirements (India)

The Digital Personal Data Protection Act, 2023 requires:

**Consent Management:**

```sql
CREATE TABLE auth.user_consents (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES auth.users(id),
    purpose         VARCHAR(100) NOT NULL,
                    -- DATA_PROCESSING | MARKETING | ANALYTICS | THIRD_PARTY_SHARING
    granted         BOOLEAN NOT NULL,
    granted_at      TIMESTAMPTZ,
    withdrawn_at    TIMESTAMPTZ,
    ip_address      INET,
    user_agent      TEXT,
    version         VARCHAR(20) NOT NULL,   -- Privacy policy version they consented to
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_consents_user ON auth.user_consents(user_id, purpose);
```

**Data Deletion (Right to Erasure):**

```sql
CREATE TABLE auth.data_deletion_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    email           VARCHAR(255) NOT NULL,  -- Kept after user record deleted
    requested_at    TIMESTAMPTZ DEFAULT NOW(),
    status          VARCHAR(20) DEFAULT 'PENDING',
                    -- PENDING | IN_PROGRESS | COMPLETED | FAILED
    completed_at    TIMESTAMPTZ,
    deletion_log    JSONB,                  -- What was deleted, what was retained
    retained_reason TEXT                   -- Legal basis for any retained data
);
```

**Consent API:**

```yaml
/privacy/consent:
  get:
    summary: Get user's current consent status
    tags: [Privacy]
    security: [BearerAuth: []]
    responses:
      '200':
        description: Consent status for all purposes
        content:
          application/json:
            schema:
              type: object
              properties:
                consents:
                  type: array
                  items:
                    type: object
                    properties:
                      purpose:     { type: string }
                      granted:     { type: boolean }
                      grantedAt:   { type: string, format: date-time, nullable: true }
                      withdrawnAt: { type: string, format: date-time, nullable: true }

  post:
    summary: Update consent for a purpose
    tags: [Privacy]
    security: [BearerAuth: []]
    requestBody:
      content:
        application/json:
          schema:
            type: object
            required: [purpose, granted]
            properties:
              purpose: { type: string, enum: [DATA_PROCESSING, MARKETING, ANALYTICS] }
              granted: { type: boolean }

/privacy/delete-account:
  post:
    summary: Request account and data deletion (DPDP §12)
    description: |
      Initiates irreversible account deletion.
      Data deleted within 72 hours as required by DPDP Act.
      Some financial records may be retained for 7 years per IT Act requirements.
    tags: [Privacy]
    security: [BearerAuth: []]
    requestBody:
      content:
        application/json:
          schema:
            type: object
            required: [confirmEmail, reason]
            properties:
              confirmEmail: { type: string, format: email }
              reason:
                type: string
                enum: [NO_LONGER_NEEDED, PRIVACY_CONCERN, SWITCHING_PRODUCT, OTHER]
    responses:
      '202':
        description: Deletion request accepted
        content:
          application/json:
            schema:
              type: object
              properties:
                requestId:       { type: string, format: uuid }
                estimatedCompletion: { type: string, format: date-time }
                retainedData:
                  type: array
                  description: Data that must be retained for legal reasons
                  items: { type: string }
                  example: ["Invoice records (IT Act, 7 years)", "Tax records (IT Act, 7 years)"]
```

---

## 14. P2 — Field-Level Encryption

### 14.1 Sensitive Fields

Fields requiring encryption at rest (beyond database-level encryption):

| Table | Field | Reason |
|-------|-------|--------|
| `invoice.vendors` | `bank_details` | Account numbers, IFSC |
| `auth.users` | `phone` | PII under DPDP |
| `personal.bank_accounts` | `account_number_masked` | Partial PAN |
| `tax.deductions` | `document_url` | May reference tax documents |

### 14.2 Implementation with Jasypt

```xml
<dependency>
    <groupId>com.github.ulisesbocchio</groupId>
    <artifactId>jasypt-spring-boot-starter</artifactId>
    <version>3.0.5</version>
</dependency>
```

```java
// fintrack-common: EncryptionConverter.java
// JPA AttributeConverter — transparent to all JPA queries

@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private final StringEncryptor encryptor;

    @Override
    public String convertToDatabaseColumn(String plainText) {
        if (plainText == null) return null;
        return "ENC:" + encryptor.encrypt(plainText);
    }

    @Override
    public String convertToEntityAttribute(String cipherText) {
        if (cipherText == null) return null;
        if (!cipherText.startsWith("ENC:")) return cipherText; // Migration: unencrypted legacy
        return encryptor.decrypt(cipherText.substring(4));
    }
}

// Usage in entity:
@Column(name = "bank_details", columnDefinition = "jsonb")
@Convert(converter = EncryptedStringConverter.class)
private String bankDetails;
```

---

## 15. P2 — Mobile Security (Flutter)

### 15.1 Certificate Pinning

```dart
// lib/core/network/api_client.dart (Flutter)

import 'package:dio/dio.dart';
import 'package:dio_certificate_pinning/dio_certificate_pinning.dart';

class ApiClient {
  late final Dio dio;

  ApiClient() {
    dio = Dio(BaseOptions(
      baseUrl: AppConfig.apiBaseUrl,
      connectTimeout: const Duration(seconds: 30),
      receiveTimeout: const Duration(seconds: 30),
    ));

    // Certificate pinning — add your cert SHA-256 fingerprint
    dio.interceptors.add(CertificatePinningInterceptor(
      allowedSHAFingerprints: [
        'AA:BB:CC:DD:...',    // Current certificate
        'EE:FF:00:11:...',    // Backup certificate (for rotation)
      ]
    ));

    // Add auth interceptor
    dio.interceptors.add(AuthInterceptor());
  }
}
```

### 15.2 Secure Token Storage (Flutter)

```dart
// lib/core/auth/token_storage.dart

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

class TokenStorage {
  static const _storage = FlutterSecureStorage(
    aOptions: AndroidOptions(
      encryptedSharedPreferences: true,  // Uses Android Keystore
    ),
    iOptions: IOSOptions(
      accessibility: KeychainAccessibility.first_unlock_this_device,
    ),
  );

  // NEVER use SharedPreferences or local files for tokens
  static Future<void> saveRefreshToken(String token) async {
    await _storage.write(key: 'refresh_token', value: token);
  }

  static Future<String?> getRefreshToken() async {
    return await _storage.read(key: 'refresh_token');
  }

  static Future<void> clearAll() async {
    await _storage.deleteAll();
  }
}
```

---

## 16. Production Infrastructure

### 16.1 Recommended Stack by Scale

```
EARLY PRODUCTION (0-1,000 users)
─────────────────────────────────
 App:        Single VPS — Hetzner CX31 (2 vCPU, 8GB) — €10/mo
             OR Railway.app — $20/mo (easier ops)
 Database:   Managed PostgreSQL — Supabase Pro ($25/mo)
             OR Railway PostgreSQL ($10/mo)
 Redis:      Upstash Redis ($0 to $10/mo, pay-per-use)
 Storage:    Backblaze B2 ($6/TB/mo) or AWS S3
 CDN:        Cloudflare free tier
 SSL:        Let's Encrypt (free)
 Monitoring: Grafana Cloud free tier (10k metrics, 50GB logs)
 Total:      ~$50-80/month

GROWTH (1,000-10,000 users)
─────────────────────────────────
 App:        2x Hetzner CX41 + load balancer (~€40/mo)
             OR AWS ECS Fargate (auto-scaling, ~$80/mo)
 Database:   AWS RDS PostgreSQL t3.medium + 1 read replica (~$100/mo)
 Redis:      AWS ElastiCache t3.micro (~$30/mo)
 Storage:    AWS S3 Standard (~$10/mo)
 Monitoring: Grafana Cloud Pro ($29/mo)
 Total:      ~$250-300/month

SCALE (10,000+ users)
─────────────────────────────────
 App:        Kubernetes (EKS) — 3-10 pods auto-scaling
 Database:   AWS RDS PostgreSQL r6g.large + 2 read replicas + PITR
 Redis:      AWS ElastiCache cluster mode
 Storage:    AWS S3 + CloudFront CDN
 Queue:      AWS SQS or Kafka MSK
 Total:      $1,000-3,000/month depending on load
```

### 16.2 Production docker-compose.yml

```yaml
version: '3.8'

services:
  app:
    image: ghcr.io/yourorg/fintrack-app:${APP_VERSION}
    restart: unless-stopped
    ports: ["8080:8080"]
    environment:
      SPRING_PROFILES_ACTIVE: prod
      JAVA_OPTS: >
        -Xms512m -Xmx1g
        -XX:+UseG1GC
        -XX:MaxGCPauseMillis=200
        -Dfile.encoding=UTF-8
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health/liveness"]
      interval: 30s
      timeout: 10s
      retries: 3
      start_period: 60s
    deploy:
      resources:
        limits:
          memory: 1.5g
          cpus: '1.0'
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy

  postgres:
    image: postgres:16-alpine
    restart: unless-stopped
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./scripts/init-db.sql:/docker-entrypoint-initdb.d/init.sql
    environment:
      POSTGRES_DB: fintrack
      POSTGRES_USER: fintrack_app
      POSTGRES_PASSWORD_FILE: /run/secrets/db_password
    secrets: [db_password]
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U fintrack_app"]
      interval: 10s
      timeout: 5s
      retries: 5
    shm_size: 256mb         # Shared memory for PostgreSQL

  redis:
    image: redis:7-alpine
    restart: unless-stopped
    command: >
      redis-server
      --requirepass-file /run/secrets/redis_password
      --maxmemory 512mb
      --maxmemory-policy allkeys-lru
      --save 900 1           # Persistence: save if 1 key changed in 15min
      --save 300 10
    volumes:
      - redis_data:/data
    secrets: [redis_password]
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]

  nginx:
    image: nginx:alpine
    restart: unless-stopped
    ports: ["80:80", "443:443"]
    volumes:
      - ./nginx/nginx.conf:/etc/nginx/nginx.conf:ro
      - ./nginx/ssl:/etc/nginx/ssl:ro
      - certbot_data:/var/www/certbot
    depends_on: [app]

secrets:
  db_password:
    file: ./secrets/db_password.txt
  redis_password:
    file: ./secrets/redis_password.txt

volumes:
  postgres_data:
  redis_data:
  certbot_data:
```

### 16.3 Nginx Configuration

```nginx
# nginx/nginx.conf

upstream fintrack_app {
    server app:8080;
    keepalive 32;
}

server {
    listen 443 ssl http2;
    server_name api.fintrack.app;

    ssl_certificate     /etc/nginx/ssl/fullchain.pem;
    ssl_certificate_key /etc/nginx/ssl/privkey.pem;
    ssl_protocols       TLSv1.2 TLSv1.3;
    ssl_ciphers         HIGH:!aNULL:!MD5;

    # Security headers
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;
    add_header X-Content-Type-Options    "nosniff" always;
    add_header X-Frame-Options           "DENY" always;
    add_header X-XSS-Protection          "1; mode=block" always;
    add_header Referrer-Policy           "strict-origin-when-cross-origin" always;

    # Request size limit (OCR file uploads max 10MB + overhead)
    client_max_body_size 12m;

    # Rate limiting zones
    limit_req_zone $binary_remote_addr zone=auth:10m rate=10r/m;
    limit_req_zone $binary_remote_addr zone=api:10m  rate=60r/m;

    location /api/v1/auth/ {
        limit_req zone=auth burst=5 nodelay;
        proxy_pass http://fintrack_app;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location /api/ {
        limit_req zone=api burst=20 nodelay;
        proxy_pass         http://fintrack_app;
        proxy_http_version 1.1;
        proxy_set_header   Connection "";
        proxy_set_header   Host              $host;
        proxy_set_header   X-Real-IP         $remote_addr;
        proxy_set_header   X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header   X-Forwarded-Proto $scheme;
        proxy_read_timeout 120s;             # Allow time for async jobs
    }

    location /actuator/ {
        # Internal only — block external access
        allow 10.0.0.0/8;
        allow 172.16.0.0/12;
        deny all;
        proxy_pass http://fintrack_app;
    }
}

server {
    listen 80;
    return 301 https://$host$request_uri;
}
```

---

## 17. Implementation Timeline

```
WEEK 1 — P0 Critical (data correctness)
  Day 1-2: Atomic SQL budget updates (G-01 final fix)
  Day 2-3: Idempotency filter + schema
  Day 3-4: Soft delete migration + base entity
  Day 5:   Login brute-force protection

WEEK 2 — P0 Infrastructure
  Day 1-2: Secret management (AWS Secrets Manager or Doppler)
  Day 2-3: Backup script + PITR setup
  Day 3-4: JWT rotation support
  Day 5:   File validation pipeline + pre-signed URLs

WEEK 3 — P1 Async + Security
  Day 1-3: Async job infrastructure (job_queue + processor)
  Day 3-4: Row-Level Security on all tenant tables
  Day 5:   API versioning + deprecation headers

WEEK 4 — P1 Observability + CI/CD
  Day 1-2: Structured logging (Logstash encoder)
  Day 2-3: Prometheus metrics (custom business metrics)
  Day 3-4: Grafana dashboards + alert rules
  Day 5:   GitHub Actions pipeline (full flow)

WEEK 5-6 — P1 Polish + P2 Start
  Day 1-2: ShedLock for distributed jobs
  Day 2-3: Production docker-compose + nginx config
  Day 3-4: DPDP compliance endpoints (consent, deletion)
  Day 5-6: Field-level encryption for PII fields

WEEK 7-8 — Hardening + Launch Prep
  Day 1-2: Flutter certificate pinning + secure storage
  Day 2-3: Load testing (k6) + fix findings
  Day 4-5: Final security review + penetration test
  Day 6-8: Staged rollout: 10% → 50% → 100% traffic

TOTAL: 8 weeks from gap roadmap completion to production
```

### Priority Matrix

```
                HIGH IMPACT        LOW IMPACT
                ┌────────────────┬────────────────┐
 LOW EFFORT     │ Atomic updates │ Deprecation    │
                │ Soft delete    │ headers        │
                │ Pre-signed URLs│ Status page    │
                ├────────────────┼────────────────┤
 HIGH EFFORT    │ Backup + PITR  │ Full WAF       │
                │ Async jobs     │ Pen test       │
                │ CI/CD pipeline │ SOC2 audit     │
                │ Observability  │                │
                └────────────────┴────────────────┘
                   Do First          Do Later
```

---

> **Document version**: prod_improvement v1.0
> **Alignment**: Continues from README.md (system design) and GAPS-AND-ROADMAP.md (27-gap fix plan)
> **Next step after this doc**: Lower env regression testing → staged production rollout