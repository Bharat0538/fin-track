# APIForge — System Design Document
> A production-grade, Postman-like API Client Platform

---

## Table of Contents

1. [Overview](#1-overview)
2. [Core Features](#2-core-features)
3. [High-Level Architecture](#3-high-level-architecture)
4. [Module Breakdown](#4-module-breakdown)
5. [Technology Stack](#5-technology-stack)
6. [Database Schema Design](#6-database-schema-design)
7. [API Request & Response Design](#7-api-request--response-design)
8. [cURL Parser Design](#8-curl-parser-design)
9. [GraphQL Support Design](#9-graphql-support-design)
10. [OpenAPI Spec Import/Export](#10-openapi-spec-importexport)
11. [Postman Collection Import/Export](#11-postman-collection-importexport)
12. [Request Execution Engine](#12-request-execution-engine)
13. [OpenAPI Specification (Self-Describing API)](#13-openapi-specification-self-describing-api)
14. [Security Design](#14-security-design)
15. [Scalability & Deployment](#15-scalability--deployment)
16. [End-to-End Flow Diagrams](#16-end-to-end-flow-diagrams)

---

## 1. Overview

**APIForge** is a collaborative, browser-based API testing and exploration platform — functionally equivalent to Postman. It enables developers to design, execute, document, and share API requests across teams. The system is built as a **modular monolith** (Spring Boot 3.4.x + JDK 21) with a clear migration path to microservices.

### Design Goals

| Goal | Decision |
|---|---|
| Protocol Agnostic | REST, GraphQL, cURL import, WebSocket |
| Developer Velocity | cURL auto-parse, schema inference, code gen |
| Collaboration | Workspaces, shared collections, versioning |
| Extensibility | Plugin-style middleware pipeline for request execution |
| Standards Compliant | OpenAPI 3.1, Postman Collection v2.1 |

---

## 2. Core Features

```
┌─────────────────────────────────────────────────────────────────┐
│                        CORE FEATURES                            │
├─────────────────────┬───────────────────────────────────────────┤
│ Request Builder     │ Method, URL, Headers, Body, Params, Auth  │
│ cURL Import         │ Paste cURL → auto-populate all fields      │
│ GraphQL Client      │ Schema introspection, query editor         │
│ Environments        │ Variable scoping (global/env/local)        │
│ Collections         │ Organize requests in folders/collections   │
│ History             │ Timestamped execution log                  │
│ Scripts             │ Pre-request & test scripts (JS sandbox)    │
│ OpenAPI Import      │ Swagger/OAS 2.0 & 3.x → collections       │
│ OpenAPI Export      │ Collections → OpenAPI 3.1 YAML/JSON        │
│ Postman Import      │ Postman Collection v2.0 / v2.1             │
│ Postman Export      │ Export to Postman-compatible JSON           │
│ Code Generation     │ curl / JS / Python / Java snippet output   │
│ Auth Manager        │ Basic, Bearer, OAuth2, API Key, AWS Sig v4 │
│ Response Viewer     │ JSON/XML/HTML pretty-print, raw, preview   │
│ Schema Validation   │ Validate response against JSON Schema       │
└─────────────────────┴───────────────────────────────────────────┘
```

---

## 3. High-Level Architecture

```
┌──────────────────────────────────────────────────────────────────────────┐
│                            CLIENT LAYER                                  │
│   React SPA  ──  Request Builder  ──  Collection Tree  ──  Response UI  │
└─────────────────────────────┬────────────────────────────────────────────┘
                              │ HTTPS / WebSocket
┌─────────────────────────────▼────────────────────────────────────────────┐
│                           API GATEWAY                                    │
│              (Spring Cloud Gateway / NGINX)                              │
│       Rate Limiting ─── Auth Filter ─── Request Logging                 │
└──────┬──────────────────┬───────────────────────────┬────────────────────┘
       │                  │                           │
┌──────▼──────┐  ┌────────▼────────┐       ┌─────────▼──────────┐
│  Auth       │  │  Collection &   │       │  Execution         │
│  Service    │  │  Workspace Svc  │       │  Engine Service    │
│             │  │                 │       │                    │
│ JWT/OAuth2  │  │ CRUD for:       │       │ HTTP Client        │
│ API Keys    │  │  - Collections  │       │ cURL Parser        │
│ Sessions    │  │  - Requests     │       │ GraphQL Client     │
└──────┬──────┘  │  - Environments │       │ Script Sandbox     │
       │         │  - History      │       │ Code Generator     │
       │         └────────┬────────┘       └─────────┬──────────┘
       │                  │                          │
┌──────▼──────────────────▼──────────────────────────▼──────────────────┐
│                       PERSISTENCE LAYER                                │
│    PostgreSQL (primary)  ──  Redis (cache/sessions)  ──  MinIO (blobs)│
└────────────────────────────────────────────────────────────────────────┘
```

---

## 4. Module Breakdown

### 4.1 Modules (Modular Monolith)

```
com.apiforge
├── auth/              # Authentication, JWT, OAuth2 flows
├── workspace/         # Workspace & team management
├── collection/        # Collections, folders, requests (CRUD)
├── environment/       # Environment variables & scoping
├── execution/         # HTTP execution engine, response capture
├── history/           # Request history & audit log
├── importer/          # OpenAPI, Postman, cURL parsers
├── exporter/          # OpenAPI, Postman, cURL generators
├── script/            # Pre-request & test script runner
├── codegen/           # Code snippet generator
└── shared/            # DTOs, exceptions, utilities
```

### 4.2 Module Dependency Rules

```
execution  →  collection, environment, script
importer   →  collection, environment
exporter   →  collection
history    →  execution
workspace  →  collection, environment
auth       ←  (no upstream module deps; consumed by all)
```

---

## 5. Technology Stack

| Layer | Technology | Rationale |
|---|---|---|
| Backend | Spring Boot 3.4.x, JDK 21 | Virtual threads, structured concurrency |
| Frontend | React 18, TypeScript, Monaco Editor | VSCode-class editor for scripts/GraphQL |
| Database | PostgreSQL 16 | JSONB for flexible request body storage |
| Cache | Redis 7 | Session store, environment var cache |
| Blob Storage | MinIO / AWS S3 | Collection exports, response body blobs |
| HTTP Client | OkHttp 4 / Java HttpClient | Non-blocking remote request execution |
| Script Engine | GraalVM JS (sandboxed) | Safe JS pre-request & test scripts |
| GraphQL | Netflix DGS / graphql-java | Schema introspection & query execution |
| OpenAPI | Swagger Parser 2.x | OAS 2.0/3.0/3.1 parse & generate |
| Auth | Spring Security, OAuth2 Resource Server | JWT-based, OAuth2 PKCE support |
| Observability | OpenTelemetry, Micrometer, Loki | Traces, metrics, structured logs |

---

## 6. Database Schema Design

### 6.1 Entity Relationship Overview

```
users ──< workspace_members >── workspaces
workspaces ──< collections
collections ──< folders
folders ──< requests  (self-referencing: folder can nest folders)
requests ──< request_headers
requests ──< request_params
requests ──< request_body
requests ──< auth_configs
workspaces ──< environments
environments ──< env_variables
requests ──< execution_history
execution_history ──< response_captures
```

### 6.2 DDL — Core Tables

```sql
-- ============================================================
--  USERS
-- ============================================================
CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL UNIQUE,
    display_name  VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255),
    provider      VARCHAR(50) NOT NULL DEFAULT 'LOCAL',  -- LOCAL | GOOGLE | GITHUB
    provider_id   VARCHAR(255),
    avatar_url    VARCHAR(500),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
--  WORKSPACES
-- ============================================================
CREATE TABLE workspaces (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    owner_id    UUID NOT NULL REFERENCES users(id),
    visibility  VARCHAR(20) NOT NULL DEFAULT 'PRIVATE', -- PRIVATE | TEAM | PUBLIC
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE workspace_members (
    workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    user_id      UUID NOT NULL REFERENCES users(id),
    role         VARCHAR(20) NOT NULL DEFAULT 'VIEWER', -- OWNER | EDITOR | VIEWER
    joined_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (workspace_id, user_id)
);

-- ============================================================
--  COLLECTIONS
-- ============================================================
CREATE TABLE collections (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id  UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    name          VARCHAR(255) NOT NULL,
    description   TEXT,
    version       VARCHAR(50),
    base_url      VARCHAR(2048),              -- optional shared base URL
    created_by    UUID NOT NULL REFERENCES users(id),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
--  FOLDERS  (self-referencing for nesting)
-- ============================================================
CREATE TABLE folders (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    collection_id UUID NOT NULL REFERENCES collections(id) ON DELETE CASCADE,
    parent_id     UUID REFERENCES folders(id),   -- NULL = root level
    name          VARCHAR(255) NOT NULL,
    description   TEXT,
    sort_order    INT NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
--  REQUESTS
-- ============================================================
CREATE TABLE requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    collection_id   UUID NOT NULL REFERENCES collections(id) ON DELETE CASCADE,
    folder_id       UUID REFERENCES folders(id),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    method          VARCHAR(20)  NOT NULL,           -- GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS
    url             VARCHAR(4096) NOT NULL,
    protocol        VARCHAR(20)  NOT NULL DEFAULT 'REST', -- REST | GRAPHQL | WEBSOCKET
    sort_order      INT NOT NULL DEFAULT 0,
    pre_request_script   TEXT,                       -- JS script (GraalVM sandbox)
    post_response_script TEXT,
    created_by      UUID NOT NULL REFERENCES users(id),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
--  REQUEST HEADERS
-- ============================================================
CREATE TABLE request_headers (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id  UUID NOT NULL REFERENCES requests(id) ON DELETE CASCADE,
    key         VARCHAR(255) NOT NULL,
    value       VARCHAR(4096) NOT NULL,
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    description TEXT,
    sort_order  INT NOT NULL DEFAULT 0
);

-- ============================================================
--  REQUEST QUERY PARAMS
-- ============================================================
CREATE TABLE request_params (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id  UUID NOT NULL REFERENCES requests(id) ON DELETE CASCADE,
    key         VARCHAR(255) NOT NULL,
    value       VARCHAR(4096),
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    description TEXT,
    sort_order  INT NOT NULL DEFAULT 0
);

-- ============================================================
--  REQUEST BODY
-- ============================================================
CREATE TABLE request_bodies (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id   UUID NOT NULL REFERENCES requests(id) ON DELETE CASCADE UNIQUE,
    content_type VARCHAR(100) NOT NULL DEFAULT 'application/json',
                                         -- application/json | application/x-www-form-urlencoded
                                         -- multipart/form-data | text/plain | application/graphql
    raw_body     TEXT,                   -- for JSON, XML, text, GraphQL query
    form_data    JSONB,                  -- [{"key":"k","value":"v","type":"text|file"}]
    graphql_variables JSONB              -- for GraphQL: {"variables": {...}}
);

-- ============================================================
--  AUTH CONFIGS
-- ============================================================
CREATE TABLE auth_configs (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id    UUID REFERENCES requests(id) ON DELETE CASCADE,
    collection_id UUID REFERENCES collections(id) ON DELETE CASCADE,
    auth_type     VARCHAR(30) NOT NULL,
                  -- NONE | BASIC | BEARER | API_KEY | OAUTH2 | AWS_SIG_V4 | DIGEST
    config        JSONB NOT NULL DEFAULT '{}',
    -- BASIC:   {"username":"...", "password":"..."}
    -- BEARER:  {"token":"..."}
    -- API_KEY: {"key":"X-API-Key", "value":"...", "in":"header|query"}
    -- OAUTH2:  {"grantType":"...", "authUrl":"...", "tokenUrl":"...",
    --           "clientId":"...", "clientSecret":"...", "scopes":"..."}
    CONSTRAINT auth_target CHECK (
        (request_id IS NOT NULL AND collection_id IS NULL) OR
        (request_id IS NULL AND collection_id IS NOT NULL)
    )
);

-- ============================================================
--  ENVIRONMENTS
-- ============================================================
CREATE TABLE environments (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    name         VARCHAR(255) NOT NULL,
    is_global    BOOLEAN NOT NULL DEFAULT FALSE,
    created_by   UUID NOT NULL REFERENCES users(id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE env_variables (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    environment_id UUID NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    key            VARCHAR(255) NOT NULL,
    value          TEXT,
    initial_value  TEXT,
    is_secret      BOOLEAN NOT NULL DEFAULT FALSE,   -- masked in UI, encrypted at rest
    enabled        BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE(environment_id, key)
);

-- ============================================================
--  EXECUTION HISTORY
-- ============================================================
CREATE TABLE execution_history (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id      UUID REFERENCES requests(id) ON DELETE SET NULL,
    workspace_id    UUID NOT NULL REFERENCES workspaces(id),
    executed_by     UUID NOT NULL REFERENCES users(id),
    -- Snapshot of request at execution time
    method          VARCHAR(20)  NOT NULL,
    url             VARCHAR(4096) NOT NULL,
    request_headers JSONB NOT NULL DEFAULT '[]',
    request_params  JSONB NOT NULL DEFAULT '[]',
    request_body    TEXT,
    auth_type       VARCHAR(30),
    environment_id  UUID REFERENCES environments(id),
    -- Response capture
    status_code     INT,
    response_headers JSONB,
    response_body   TEXT,
    response_body_s3_key VARCHAR(500),   -- for large responses stored in MinIO
    response_size_bytes BIGINT,
    duration_ms     INT,
    -- Script output
    pre_script_log  TEXT,
    post_script_log TEXT,
    test_results    JSONB,               -- [{"name":"...", "passed":true, "error":"..."}]
    -- Status
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                    -- PENDING | SUCCESS | ERROR | TIMEOUT | NETWORK_ERROR
    error_message   TEXT,
    executed_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
--  INDEXES
-- ============================================================
CREATE INDEX idx_requests_collection    ON requests(collection_id);
CREATE INDEX idx_requests_folder        ON requests(folder_id);
CREATE INDEX idx_exec_history_request   ON execution_history(request_id);
CREATE INDEX idx_exec_history_workspace ON execution_history(workspace_id, executed_at DESC);
CREATE INDEX idx_exec_history_user      ON execution_history(executed_by, executed_at DESC);
CREATE INDEX idx_env_variables_env      ON env_variables(environment_id);
CREATE INDEX idx_headers_request        ON request_headers(request_id);
CREATE INDEX idx_params_request         ON request_params(request_id);
```

---

## 7. API Request & Response Design

### 7.1 Base URL & Versioning

```
https://api.apiforge.io/v1
```

### 7.2 Common Headers

```http
Authorization: Bearer <jwt_token>
Content-Type: application/json
X-Workspace-Id: <workspace_uuid>           # required for collection-scoped ops
X-Request-Id: <uuid>                        # idempotency / tracing
```

### 7.3 Standard Response Envelope

```json
{
  "success": true,
  "data": { ... },
  "meta": {
    "requestId": "uuid",
    "timestamp": "2025-06-01T12:00:00Z"
  },
  "error": null
}
```

**Error envelope:**
```json
{
  "success": false,
  "data": null,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "URL is required",
    "details": [
      { "field": "url", "message": "must not be blank" }
    ]
  }
}
```

---

### 7.4 Collections API

#### `POST /v1/collections`
Create a new collection.

**Request:**
```json
{
  "workspaceId": "ws-uuid",
  "name": "Payments API",
  "description": "All payment endpoints",
  "baseUrl": "https://api.payments.io",
  "version": "1.0.0"
}
```

**Response `201`:**
```json
{
  "success": true,
  "data": {
    "id": "col-uuid",
    "workspaceId": "ws-uuid",
    "name": "Payments API",
    "description": "All payment endpoints",
    "baseUrl": "https://api.payments.io",
    "version": "1.0.0",
    "createdBy": "user-uuid",
    "createdAt": "2025-06-01T12:00:00Z",
    "updatedAt": "2025-06-01T12:00:00Z"
  }
}
```

---

#### `GET /v1/collections/{collectionId}/tree`
Returns the full collection tree (folders + requests).

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "id": "col-uuid",
    "name": "Payments API",
    "folders": [
      {
        "id": "folder-uuid",
        "name": "Charges",
        "sortOrder": 0,
        "folders": [],
        "requests": [
          {
            "id": "req-uuid",
            "name": "Create Charge",
            "method": "POST",
            "url": "{{base_url}}/charges",
            "protocol": "REST",
            "sortOrder": 0
          }
        ]
      }
    ],
    "requests": []
  }
}
```

---

### 7.5 Requests API

#### `POST /v1/requests`
Create a request within a collection.

**Request:**
```json
{
  "collectionId": "col-uuid",
  "folderId": "folder-uuid",
  "name": "Create Payment",
  "method": "POST",
  "url": "{{base_url}}/v1/payments",
  "protocol": "REST",
  "headers": [
    { "key": "Content-Type",  "value": "application/json", "enabled": true },
    { "key": "X-Idempotency-Key", "value": "{{$guid}}", "enabled": true }
  ],
  "params": [],
  "body": {
    "contentType": "application/json",
    "rawBody": "{\n  \"amount\": 1000,\n  \"currency\": \"INR\",\n  \"customerId\": \"{{customerId}}\"\n}"
  },
  "auth": {
    "authType": "BEARER",
    "config": {
      "token": "{{access_token}}"
    }
  },
  "preRequestScript": "pm.variables.set('timestamp', Date.now());",
  "postResponseScript": "pm.test('Status is 201', () => pm.response.to.have.status(201));"
}
```

**Response `201`:**
```json
{
  "success": true,
  "data": {
    "id": "req-uuid",
    "collectionId": "col-uuid",
    "folderId": "folder-uuid",
    "name": "Create Payment",
    "method": "POST",
    "url": "{{base_url}}/v1/payments",
    "protocol": "REST",
    "headers": [...],
    "params": [],
    "body": {...},
    "auth": {...},
    "createdAt": "2025-06-01T12:00:00Z"
  }
}
```

---

### 7.6 Execution API

#### `POST /v1/execute`
Execute a request against a remote API.

**Request:**
```json
{
  "requestId": "req-uuid",              // optional — loads saved request
  "environmentId": "env-uuid",          // variable resolution scope
  "overrides": {                         // optional runtime overrides
    "method": "POST",
    "url": "https://api.example.com/payments",
    "headers": [
      { "key": "Authorization", "value": "Bearer live-token", "enabled": true }
    ],
    "params": [],
    "body": {
      "contentType": "application/json",
      "rawBody": "{\"amount\": 500}"
    }
  },
  "followRedirects": true,
  "timeoutMs": 30000,
  "sslVerify": true
}
```

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "historyId": "hist-uuid",
    "request": {
      "method": "POST",
      "url": "https://api.example.com/payments",
      "resolvedUrl": "https://api.example.com/payments",
      "headers": { "Authorization": "Bearer live-token", "Content-Type": "application/json" },
      "body": "{\"amount\": 500}"
    },
    "response": {
      "statusCode": 201,
      "statusText": "Created",
      "headers": {
        "Content-Type": "application/json",
        "X-Request-Id": "abc123"
      },
      "body": "{\"id\":\"pay_xyz\",\"status\":\"created\"}",
      "bodyPretty": "{\n  \"id\": \"pay_xyz\",\n  \"status\": \"created\"\n}",
      "sizeByte": 42,
      "durationMs": 187,
      "contentType": "application/json"
    },
    "scriptResults": {
      "preScript": { "logs": [], "errors": [] },
      "postScript": {
        "logs": ["Test passed: Status is 201"],
        "errors": [],
        "testResults": [
          { "name": "Status is 201", "passed": true, "error": null }
        ]
      }
    }
  }
}
```

---

### 7.7 Environments API

#### `POST /v1/environments`
```json
{
  "workspaceId": "ws-uuid",
  "name": "Production",
  "isGlobal": false,
  "variables": [
    { "key": "base_url",      "value": "https://api.payments.io", "isSecret": false },
    { "key": "access_token",  "value": "sk_live_xxxx",            "isSecret": true }
  ]
}
```

#### `GET /v1/environments/{id}/resolved`
Returns all variables with secrets masked.
```json
{
  "success": true,
  "data": {
    "id": "env-uuid",
    "name": "Production",
    "variables": {
      "base_url":     "https://api.payments.io",
      "access_token": "sk_live_****"
    }
  }
}
```

---

### 7.8 History API

#### `GET /v1/history?workspaceId=&page=0&size=50&requestId=`

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "hist-uuid",
        "method": "POST",
        "url": "https://api.example.com/payments",
        "statusCode": 201,
        "durationMs": 187,
        "executedAt": "2025-06-01T12:05:00Z",
        "executedBy": { "id": "user-uuid", "displayName": "Bharat S." }
      }
    ],
    "totalElements": 142,
    "totalPages": 3,
    "page": 0,
    "size": 50
  }
}
```

---

## 8. cURL Parser Design

### 8.1 Parser Endpoint

#### `POST /v1/parse/curl`
Parses a raw cURL command into a structured request object.

**Request:**
```json
{
  "curl": "curl -X POST 'https://api.example.com/v1/orders' \\\n  -H 'Authorization: Bearer tok_abc' \\\n  -H 'Content-Type: application/json' \\\n  --data-raw '{\"item\":\"book\",\"qty\":2}' \\\n  --compressed"
}
```

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "method": "POST",
    "url": "https://api.example.com/v1/orders",
    "headers": [
      { "key": "Authorization",  "value": "Bearer tok_abc",     "enabled": true },
      { "key": "Content-Type",   "value": "application/json",   "enabled": true },
      { "key": "Accept-Encoding","value": "gzip, deflate, br",  "enabled": true }
    ],
    "params": [],
    "body": {
      "contentType": "application/json",
      "rawBody": "{\"item\":\"book\",\"qty\":2}"
    },
    "auth": {
      "authType": "BEARER",
      "config": { "token": "tok_abc" }
    },
    "options": {
      "compressed": true,
      "followRedirects": false
    }
  }
}
```

### 8.2 Parser Logic (Pseudocode)

```
CurlParser.parse(rawCurl):
  tokens = tokenize(rawCurl)            // handle \ line continuations, quotes
  method = extract(-X, --request)       // default GET
  url    = extractUrl(tokens)           // first non-flag argument
  headers = extractAll(-H, --header)    // key: value pairs
  body    = extract(-d, --data, --data-raw, --data-binary, --data-urlencode)
  auth    = extract(-u, --user)         // -> BASIC auth
  form    = extractAll(-F, --form)      // -> multipart/form-data
  cookies = extract(-b, --cookie)       // -> Cookie header
  compressed = flag(--compressed)       // -> Accept-Encoding: gzip

  // Auto-detect content type from body if no Content-Type header
  if body and no Content-Type header:
    if isJson(body)  -> Content-Type: application/json
    if isXml(body)   -> Content-Type: application/xml
    else             -> Content-Type: text/plain

  // Auto-detect auth type
  if Authorization header present:
    if starts with "Bearer " -> authType = BEARER
    if starts with "Basic "  -> authType = BASIC (decode base64)

  return ParsedRequest { method, url, headers, body, auth, params, options }
```

---

## 9. GraphQL Support Design

### 9.1 GraphQL Execution Endpoint

#### `POST /v1/execute/graphql`

**Request:**
```json
{
  "endpoint": "https://api.example.com/graphql",
  "headers": [
    { "key": "Authorization", "value": "Bearer {{token}}" }
  ],
  "query": "query GetUser($id: ID!) { user(id: $id) { id name email orders { id total } } }",
  "variables": {
    "id": "usr_123"
  },
  "operationName": "GetUser",
  "environmentId": "env-uuid"
}
```

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "graphqlResponse": {
      "data": {
        "user": {
          "id": "usr_123",
          "name": "Bharat Sharma",
          "email": "bharat@example.com",
          "orders": [{ "id": "ord_1", "total": 500 }]
        }
      },
      "errors": null
    },
    "http": {
      "statusCode": 200,
      "durationMs": 94
    }
  }
}
```

### 9.2 Schema Introspection Endpoint

#### `POST /v1/graphql/introspect`

**Request:**
```json
{
  "endpoint": "https://api.example.com/graphql",
  "headers": [{ "key": "Authorization", "value": "Bearer {{token}}" }]
}
```

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "schema": {
      "types": [
        {
          "name": "User",
          "kind": "OBJECT",
          "fields": [
            { "name": "id",    "type": "ID!",     "description": "Unique user ID" },
            { "name": "name",  "type": "String!",  "description": null },
            { "name": "email", "type": "String!",  "description": null },
            { "name": "orders","type": "[Order!]!", "description": "User's orders" }
          ]
        },
        {
          "name": "Query",
          "kind": "OBJECT",
          "fields": [
            { "name": "user",  "type": "User",  "args": [{ "name": "id", "type": "ID!" }] },
            { "name": "users", "type": "[User]", "args": [] }
          ]
        }
      ]
    },
    "sdl": "type User { id: ID! name: String! email: String! orders: [Order!]! }\n..."
  }
}
```

---

## 10. OpenAPI Spec Import/Export

### 10.1 Import OpenAPI

#### `POST /v1/import/openapi`
Accepts OAS 2.0, 3.0.x, or 3.1.x in JSON or YAML.

**Request (`multipart/form-data`):**
```
file:        <openapi.yaml or openapi.json>
workspaceId: ws-uuid
collectionName: "My API (imported)"   (optional override)
```

**Or via URL:**
```json
{
  "specUrl": "https://petstore3.swagger.io/api/v3/openapi.json",
  "workspaceId": "ws-uuid"
}
```

**Response `201`:**
```json
{
  "success": true,
  "data": {
    "collectionId": "col-uuid",
    "name": "Petstore",
    "version": "1.0.17",
    "stats": {
      "totalEndpoints": 19,
      "foldersCreated": 4,
      "requestsCreated": 19,
      "serversImported": 1,
      "schemasImported": 12
    },
    "warnings": [
      "Deprecated endpoints skipped: 2"
    ]
  }
}
```

### 10.2 Import Mapping Rules

```
OAS Path Object    → Folder (grouped by tag or path prefix)
OAS Operation      → Request
  operationId      → request.name
  summary          → request.description
  parameters       → request_headers / request_params  (split by `in`)
  requestBody      → request_body
  security         → auth_config
servers[0].url     → collection.baseUrl / environment variable "base_url"
components.schemas → stored as JSON Schema for response validation
```

### 10.3 Export to OpenAPI

#### `GET /v1/export/openapi/{collectionId}?format=yaml&version=3.1`

**Response `200`:** Returns OpenAPI 3.1 YAML (or JSON):

```yaml
openapi: "3.1.0"
info:
  title: Payments API
  version: "1.0.0"
  description: All payment endpoints
servers:
  - url: https://api.payments.io
paths:
  /v1/payments:
    post:
      operationId: createPayment
      summary: Create Payment
      tags:
        - Payments
      requestBody:
        required: true
        content:
          application/json:
            schema:
              type: object
              properties:
                amount:
                  type: integer
                currency:
                  type: string
      responses:
        "201":
          description: Payment created
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/Payment"
      security:
        - BearerAuth: []
components:
  securitySchemes:
    BearerAuth:
      type: http
      scheme: bearer
  schemas:
    Payment:
      type: object
      properties:
        id:
          type: string
        status:
          type: string
          enum: [created, captured, failed]
```

---

## 11. Postman Collection Import/Export

### 11.1 Import Postman Collection

#### `POST /v1/import/postman`

**Request (`multipart/form-data`):**
```
file:        <postman_collection_v2.1.json>
workspaceId: ws-uuid
```

**Response `201`:**
```json
{
  "success": true,
  "data": {
    "collectionId": "col-uuid",
    "name": "Payments API Tests",
    "stats": {
      "foldersCreated": 3,
      "requestsCreated": 12,
      "environmentsCreated": 1,
      "variablesImported": 8
    }
  }
}
```

### 11.2 Postman v2.1 Mapping

```
Collection.info.name         → collection.name
Collection.item[]            → folder (if item has items[]) OR request
  item.request.method        → request.method
  item.request.url.raw       → request.url
  item.request.header[]      → request_headers
  item.request.url.query[]   → request_params
  item.request.body          → request_body
    body.mode = raw          → body.rawBody
    body.mode = formdata     → body.formData
    body.mode = urlencoded   → body.rawBody (encoded)
    body.mode = graphql      → body.rawBody (GraphQL)
  item.event[pre-request]    → request.preRequestScript
  item.event[test]           → request.postResponseScript
Collection.variable[]        → environment variables
```

### 11.3 Export to Postman

#### `GET /v1/export/postman/{collectionId}`

Returns a Postman Collection v2.1 JSON compatible with Postman desktop import.

---

## 12. Request Execution Engine

### 12.1 Execution Pipeline

```
┌─────────────────────────────────────────────────────────────────────┐
│                      EXECUTION PIPELINE                             │
│                                                                     │
│  1. RESOLVE VARIABLES                                               │
│     Replace {{base_url}}, {{token}}, {{$guid}}, {{$timestamp}}     │
│     Source chain: local → environment → global → built-in          │
│                                                                     │
│  2. BUILD REQUEST                                                   │
│     Merge saved request + runtime overrides                         │
│     Apply auth config → inject headers/params                      │
│                                                                     │
│  3. PRE-REQUEST SCRIPT                                              │
│     Execute in GraalVM JS sandbox                                   │
│     pm.variables.set(), pm.request.addHeader(), pm.sendRequest()   │
│                                                                     │
│  4. HTTP DISPATCH                                                   │
│     OkHttp/Java HttpClient → remote endpoint                       │
│     Capture response: status, headers, body, timing                │
│                                                                     │
│  5. POST-RESPONSE SCRIPT                                            │
│     Execute test script                                             │
│     pm.test(), pm.expect(), pm.response.json()                     │
│     pm.environment.set() → persist back to environment             │
│                                                                     │
│  6. PERSIST HISTORY                                                 │
│     Store request snapshot + response                               │
│     Large bodies (>500KB) → MinIO, store S3 key                    │
│                                                                     │
│  7. RETURN RESPONSE                                                 │
│     Full structured response to client                              │
└─────────────────────────────────────────────────────────────────────┘
```

### 12.2 Built-in Variables

| Variable | Resolves To |
|---|---|
| `{{$guid}}` | Random UUID v4 |
| `{{$timestamp}}` | Unix epoch (seconds) |
| `{{$isoTimestamp}}` | ISO 8601 UTC string |
| `{{$randomInt}}` | Random integer 0–1000 |
| `{{$randomEmail}}` | Random email |
| `{{$randomFirstName}}` | Random first name |

### 12.3 Code Generation

#### `POST /v1/codegen`

**Request:**
```json
{
  "requestId": "req-uuid",
  "language": "python",
  "environmentId": "env-uuid"
}
```

**Response `200`:**
```json
{
  "success": true,
  "data": {
    "language": "python",
    "snippet": "import requests\n\nurl = 'https://api.example.com/v1/payments'\nheaders = {\n    'Authorization': 'Bearer tok_abc',\n    'Content-Type': 'application/json'\n}\npayload = {\n    'amount': 1000,\n    'currency': 'INR'\n}\nresponse = requests.post(url, json=payload, headers=headers)\nprint(response.status_code, response.json())"
  }
}
```

Supported languages: `curl`, `javascript_fetch`, `javascript_axios`, `python_requests`, `java_okhttp`, `java_httpclient`, `go`, `php`.

---

## 13. OpenAPI Specification (Self-Describing API)

This section describes the OpenAPI 3.1 spec for **APIForge's own backend API**.

```yaml
openapi: "3.1.0"
info:
  title: APIForge Backend API
  version: "1.0.0"
  description: |
    Backend API for the APIForge platform — a Postman-like API client.
    Handles collections, request execution, import/export, environments.

servers:
  - url: https://api.apiforge.io/v1
    description: Production
  - url: http://localhost:8080/v1
    description: Local Dev

tags:
  - name: Auth
  - name: Workspaces
  - name: Collections
  - name: Requests
  - name: Execution
  - name: Environments
  - name: History
  - name: Import
  - name: Export
  - name: CodeGen

paths:

  /auth/register:
    post:
      tags: [Auth]
      operationId: register
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/RegisterRequest"
      responses:
        "201":
          $ref: "#/components/responses/AuthResponse"

  /auth/login:
    post:
      tags: [Auth]
      operationId: login
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/LoginRequest"
      responses:
        "200":
          $ref: "#/components/responses/AuthResponse"

  /collections:
    post:
      tags: [Collections]
      operationId: createCollection
      security:
        - BearerAuth: []
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/CreateCollectionRequest"
      responses:
        "201":
          description: Created
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/CollectionResponse"

  /collections/{collectionId}:
    get:
      tags: [Collections]
      operationId: getCollection
      security:
        - BearerAuth: []
      parameters:
        - $ref: "#/components/parameters/CollectionId"
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/CollectionResponse"

  /collections/{collectionId}/tree:
    get:
      tags: [Collections]
      operationId: getCollectionTree
      security:
        - BearerAuth: []
      parameters:
        - $ref: "#/components/parameters/CollectionId"
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/CollectionTreeResponse"

  /requests:
    post:
      tags: [Requests]
      operationId: createRequest
      security:
        - BearerAuth: []
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/CreateRequestPayload"
      responses:
        "201":
          description: Created
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/RequestDetail"

  /execute:
    post:
      tags: [Execution]
      operationId: executeRequest
      security:
        - BearerAuth: []
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/ExecuteRequest"
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/ExecuteResponse"

  /parse/curl:
    post:
      tags: [Execution]
      operationId: parseCurl
      security:
        - BearerAuth: []
      requestBody:
        required: true
        content:
          application/json:
            schema:
              type: object
              required: [curl]
              properties:
                curl:
                  type: string
                  description: Raw cURL command string
      responses:
        "200":
          description: Parsed request structure
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/ParsedRequest"

  /import/openapi:
    post:
      tags: [Import]
      operationId: importOpenApi
      security:
        - BearerAuth: []
      requestBody:
        content:
          multipart/form-data:
            schema:
              type: object
              properties:
                file:
                  type: string
                  format: binary
                workspaceId:
                  type: string
                  format: uuid
          application/json:
            schema:
              type: object
              required: [specUrl, workspaceId]
              properties:
                specUrl:
                  type: string
                  format: uri
                workspaceId:
                  type: string
                  format: uuid
      responses:
        "201":
          description: Import result
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/ImportResult"

  /export/openapi/{collectionId}:
    get:
      tags: [Export]
      operationId: exportOpenApi
      security:
        - BearerAuth: []
      parameters:
        - $ref: "#/components/parameters/CollectionId"
        - name: format
          in: query
          schema:
            type: string
            enum: [yaml, json]
            default: yaml
        - name: version
          in: query
          schema:
            type: string
            enum: ["3.0", "3.1"]
            default: "3.1"
      responses:
        "200":
          description: OpenAPI spec file
          content:
            application/yaml:
              schema:
                type: string
            application/json:
              schema:
                type: object

  /import/postman:
    post:
      tags: [Import]
      operationId: importPostman
      security:
        - BearerAuth: []
      requestBody:
        required: true
        content:
          multipart/form-data:
            schema:
              type: object
              required: [file, workspaceId]
              properties:
                file:
                  type: string
                  format: binary
                workspaceId:
                  type: string
                  format: uuid
      responses:
        "201":
          description: Import result
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/ImportResult"

  /export/postman/{collectionId}:
    get:
      tags: [Export]
      operationId: exportPostman
      security:
        - BearerAuth: []
      parameters:
        - $ref: "#/components/parameters/CollectionId"
      responses:
        "200":
          description: Postman collection JSON
          content:
            application/json:
              schema:
                type: object

  /codegen:
    post:
      tags: [CodeGen]
      operationId: generateCode
      security:
        - BearerAuth: []
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/CodeGenRequest"
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/CodeGenResponse"

  /history:
    get:
      tags: [History]
      operationId: getHistory
      security:
        - BearerAuth: []
      parameters:
        - name: workspaceId
          in: query
          required: true
          schema:
            type: string
            format: uuid
        - name: requestId
          in: query
          schema:
            type: string
            format: uuid
        - name: page
          in: query
          schema:
            type: integer
            default: 0
        - name: size
          in: query
          schema:
            type: integer
            default: 50
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/HistoryPage"

components:

  securitySchemes:
    BearerAuth:
      type: http
      scheme: bearer
      bearerFormat: JWT

  parameters:
    CollectionId:
      name: collectionId
      in: path
      required: true
      schema:
        type: string
        format: uuid

  responses:
    AuthResponse:
      description: Auth token pair
      content:
        application/json:
          schema:
            $ref: "#/components/schemas/TokenResponse"

  schemas:

    RegisterRequest:
      type: object
      required: [email, password, displayName]
      properties:
        email:       { type: string, format: email }
        password:    { type: string, minLength: 8 }
        displayName: { type: string }

    LoginRequest:
      type: object
      required: [email, password]
      properties:
        email:    { type: string, format: email }
        password: { type: string }

    TokenResponse:
      type: object
      properties:
        accessToken:  { type: string }
        refreshToken: { type: string }
        expiresIn:    { type: integer, description: Seconds until access token expires }
        tokenType:    { type: string, default: Bearer }

    CreateCollectionRequest:
      type: object
      required: [workspaceId, name]
      properties:
        workspaceId: { type: string, format: uuid }
        name:        { type: string }
        description: { type: string }
        baseUrl:     { type: string, format: uri }
        version:     { type: string }

    CollectionResponse:
      type: object
      properties:
        id:          { type: string, format: uuid }
        workspaceId: { type: string, format: uuid }
        name:        { type: string }
        description: { type: string }
        baseUrl:     { type: string }
        version:     { type: string }
        createdAt:   { type: string, format: date-time }

    CollectionTreeResponse:
      allOf:
        - $ref: "#/components/schemas/CollectionResponse"
        - type: object
          properties:
            folders:
              type: array
              items:
                $ref: "#/components/schemas/FolderNode"
            requests:
              type: array
              items:
                $ref: "#/components/schemas/RequestSummary"

    FolderNode:
      type: object
      properties:
        id:        { type: string, format: uuid }
        name:      { type: string }
        sortOrder: { type: integer }
        folders:
          type: array
          items:
            $ref: "#/components/schemas/FolderNode"
        requests:
          type: array
          items:
            $ref: "#/components/schemas/RequestSummary"

    RequestSummary:
      type: object
      properties:
        id:        { type: string, format: uuid }
        name:      { type: string }
        method:    { type: string }
        url:       { type: string }
        protocol:  { type: string, enum: [REST, GRAPHQL, WEBSOCKET] }
        sortOrder: { type: integer }

    HeaderItem:
      type: object
      properties:
        key:       { type: string }
        value:     { type: string }
        enabled:   { type: boolean, default: true }
        description: { type: string }

    ParamItem:
      type: object
      properties:
        key:     { type: string }
        value:   { type: string }
        enabled: { type: boolean, default: true }

    BodyConfig:
      type: object
      properties:
        contentType:
          type: string
          enum:
            - application/json
            - application/x-www-form-urlencoded
            - multipart/form-data
            - text/plain
            - application/xml
            - application/graphql
        rawBody: { type: string }
        formData:
          type: array
          items:
            type: object
            properties:
              key:   { type: string }
              value: { type: string }
              type:  { type: string, enum: [text, file] }
        graphqlVariables: { type: object }

    AuthConfig:
      type: object
      properties:
        authType:
          type: string
          enum: [NONE, BASIC, BEARER, API_KEY, OAUTH2, AWS_SIG_V4, DIGEST]
        config: { type: object }

    CreateRequestPayload:
      type: object
      required: [collectionId, name, method, url]
      properties:
        collectionId:        { type: string, format: uuid }
        folderId:            { type: string, format: uuid }
        name:                { type: string }
        method:              { type: string, enum: [GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS] }
        url:                 { type: string }
        protocol:            { type: string, enum: [REST, GRAPHQL, WEBSOCKET], default: REST }
        headers:
          type: array
          items: { $ref: "#/components/schemas/HeaderItem" }
        params:
          type: array
          items: { $ref: "#/components/schemas/ParamItem" }
        body:                { $ref: "#/components/schemas/BodyConfig" }
        auth:                { $ref: "#/components/schemas/AuthConfig" }
        preRequestScript:    { type: string }
        postResponseScript:  { type: string }

    RequestDetail:
      allOf:
        - $ref: "#/components/schemas/CreateRequestPayload"
        - type: object
          properties:
            id:        { type: string, format: uuid }
            createdAt: { type: string, format: date-time }
            updatedAt: { type: string, format: date-time }

    ExecuteRequest:
      type: object
      properties:
        requestId:      { type: string, format: uuid }
        environmentId:  { type: string, format: uuid }
        overrides:      { $ref: "#/components/schemas/CreateRequestPayload" }
        followRedirects: { type: boolean, default: true }
        timeoutMs:      { type: integer, default: 30000 }
        sslVerify:      { type: boolean, default: true }

    ExecuteResponse:
      type: object
      properties:
        historyId: { type: string, format: uuid }
        request:
          type: object
          properties:
            method:          { type: string }
            url:             { type: string }
            resolvedUrl:     { type: string }
            headers:         { type: object }
            body:            { type: string }
        response:
          type: object
          properties:
            statusCode:    { type: integer }
            statusText:    { type: string }
            headers:       { type: object }
            body:          { type: string }
            bodyPretty:    { type: string }
            sizeByte:      { type: integer }
            durationMs:    { type: integer }
            contentType:   { type: string }
        scriptResults:
          type: object
          properties:
            preScript:
              type: object
              properties:
                logs:   { type: array, items: { type: string } }
                errors: { type: array, items: { type: string } }
            postScript:
              type: object
              properties:
                logs:        { type: array, items: { type: string } }
                errors:      { type: array, items: { type: string } }
                testResults:
                  type: array
                  items:
                    type: object
                    properties:
                      name:   { type: string }
                      passed: { type: boolean }
                      error:  { type: string }

    ParsedRequest:
      type: object
      properties:
        method:  { type: string }
        url:     { type: string }
        headers:
          type: array
          items: { $ref: "#/components/schemas/HeaderItem" }
        params:
          type: array
          items: { $ref: "#/components/schemas/ParamItem" }
        body:    { $ref: "#/components/schemas/BodyConfig" }
        auth:    { $ref: "#/components/schemas/AuthConfig" }
        options:
          type: object
          properties:
            compressed:      { type: boolean }
            followRedirects: { type: boolean }

    ImportResult:
      type: object
      properties:
        collectionId: { type: string, format: uuid }
        name:         { type: string }
        stats:
          type: object
          properties:
            totalEndpoints:      { type: integer }
            foldersCreated:      { type: integer }
            requestsCreated:     { type: integer }
            environmentsCreated: { type: integer }
            variablesImported:   { type: integer }
        warnings:
          type: array
          items: { type: string }

    CodeGenRequest:
      type: object
      required: [requestId, language]
      properties:
        requestId:     { type: string, format: uuid }
        environmentId: { type: string, format: uuid }
        language:
          type: string
          enum: [curl, javascript_fetch, javascript_axios, python_requests,
                 java_okhttp, java_httpclient, go, php]

    CodeGenResponse:
      type: object
      properties:
        language: { type: string }
        snippet:  { type: string }

    HistoryPage:
      type: object
      properties:
        content:
          type: array
          items:
            type: object
            properties:
              id:          { type: string, format: uuid }
              method:      { type: string }
              url:         { type: string }
              statusCode:  { type: integer }
              durationMs:  { type: integer }
              executedAt:  { type: string, format: date-time }
              executedBy:
                type: object
                properties:
                  id:          { type: string, format: uuid }
                  displayName: { type: string }
        totalElements: { type: integer }
        totalPages:    { type: integer }
        page:          { type: integer }
        size:          { type: integer }
```

---

## 14. Security Design

### 14.1 Authentication Flow

```
User Login → POST /auth/login
           → Validate credentials
           → Issue accessToken (JWT, 15 min) + refreshToken (opaque, 7 days)
           → Store refreshToken hash in Redis (key: refresh:<userId>:<tokenId>)

Token Refresh → POST /auth/refresh
             → Validate refreshToken in Redis
             → Rotate: issue new pair, invalidate old refreshToken
             → One-time-use refresh tokens (rotation prevents replay)
```

### 14.2 JWT Claims

```json
{
  "sub": "user-uuid",
  "email": "bharat@example.com",
  "workspaces": ["ws-uuid-1", "ws-uuid-2"],
  "iat": 1717200000,
  "exp": 1717200900,
  "jti": "token-uuid"
}
```

### 14.3 Secret Variable Encryption

Environment variables marked `is_secret = true`:
- Encrypted at rest using AES-256-GCM
- Encryption key from AWS KMS / Vault
- Masked (`sk_live_****`) in all API responses
- Only decrypted in-memory during execution engine, never returned to client

### 14.4 Script Sandbox Security

Pre/post scripts run in GraalVM JS with:
```
- No file system access
- No network access (except pm.sendRequest via controlled proxy)
- Memory limit: 32MB per execution
- CPU time limit: 5 seconds
- Blocked globals: process, require, __dirname, java, Packages
```

---

## 15. Scalability & Deployment

### 15.1 Infrastructure

```
┌────────────────────────────────────────────────────────────────────┐
│                         AWS / GCP / Azure                          │
│                                                                    │
│  ┌─────────────────┐   ┌─────────────────────────────────────┐    │
│  │   CloudFront /  │   │           ECS / K8s                 │    │
│  │   CDN           │──▶│  ┌──────────────┐  ┌────────────┐  │    │
│  │  (React SPA)    │   │  │ APIForge App │  │  Execution  │  │    │
│  └─────────────────┘   │  │  (3 replicas)│  │  Workers   │  │    │
│                         │  └──────────────┘  └────────────┘  │    │
│                         └─────────────────────────────────────┘    │
│                                    │                               │
│         ┌──────────────────────────┼─────────────────────┐        │
│         ▼                          ▼                     ▼        │
│   ┌──────────┐             ┌──────────────┐      ┌──────────────┐ │
│   │   RDS    │             │  ElastiCache │      │   S3 / MinIO │ │
│   │ Postgres │             │   Redis      │      │   (blobs)    │ │
│   │ (Multi-AZ│             │  (cluster)   │      │              │ │
│   └──────────┘             └──────────────┘      └──────────────┘ │
└────────────────────────────────────────────────────────────────────┘
```

### 15.2 Execution Worker Scaling

Request execution is CPU/network-bound and isolated. Scale strategy:
- Execution workers are stateless; scale horizontally via HPA
- Java 21 Virtual Threads: each HTTP dispatch gets a virtual thread (no blocking)
- Timeout enforcement via `HttpClient.sendAsync()` with `CompletableFuture.orTimeout()`
- Large response bodies (>500KB) streamed directly to MinIO, never fully buffered in memory

### 15.3 Caching Strategy

| Data | Cache | TTL |
|---|---|---|
| Resolved environment variables | Redis `env:{envId}` | 60s (invalidated on write) |
| Collection tree | Redis `tree:{colId}` | 120s |
| JWT public key (JWKS) | In-memory | Until restart |
| GraphQL schema (introspection) | Redis `gql-schema:{endpoint-hash}` | 10 min |

---

## 16. End-to-End Flow Diagrams

### 16.1 Save & Execute Request Flow

```
User                  Frontend           Backend API          Execution Engine      Remote API
 │                       │                    │                      │                  │
 │── Fill request form ──▶│                    │                      │                  │
 │                       │─── POST /requests ─▶│                      │                  │
 │                       │                    │── Save to DB ─────────│                  │
 │                       │◀── 201 req-uuid ───│                      │                  │
 │── Click Send ─────────▶│                    │                      │                  │
 │                       │─── POST /execute ──▶│                      │                  │
 │                       │                    │── Resolve Variables ──▶│                 │
 │                       │                    │   Run Pre-Script ─────▶│                 │
 │                       │                    │   Dispatch HTTP ───────────────────────▶ │
 │                       │                    │                        │◀── Response ─── │
 │                       │                    │   Run Post-Script ─────▶│                │
 │                       │                    │   Persist History ─────▶│                │
 │                       │◀─── 200 response ──│                      │                  │
 │◀── Show Response ──────│                    │                      │                  │
```

### 16.2 cURL Import Flow

```
User                  Frontend           cURL Parser           Collection Service
 │                       │                    │                      │
 │── Paste cURL ─────────▶│                    │                      │
 │                       │─ POST /parse/curl ─▶│                      │
 │                       │                    │── Tokenize & parse ──│
 │                       │◀── ParsedRequest ──│                      │
 │                       │                    │                      │
 │── (auto-populated) ───▶│                    │                      │
 │                       │                    │                      │
 │── Click Save ─────────▶│                    │                      │
 │                       │─────────────────────────── POST /requests ▶│
 │                       │◀──────────────────────────── 201 req-uuid ─│
```

### 16.3 OpenAPI Import Flow

```
User               Frontend             Import Service          Collection Service
 │                    │                       │                       │
 │── Upload spec ────▶│                       │                       │
 │                   │─── POST /import/oas ──▶│                       │
 │                   │                       │── Parse OAS (swagger-  │
 │                   │                       │   parser)              │
 │                   │                       │── Map paths → requests │
 │                   │                       │── Map tags  → folders  │
 │                   │                       │── Map servers → baseUrl│
 │                   │                       │─── createCollection ──▶│
 │                   │                       │─── createFolders ─────▶│
 │                   │                       │─── createRequests(batch)▶│
 │                   │◀─── 201 ImportResult ─│                       │
 │◀── Collection Tree─│                       │                       │
```

---

*Document Version: 1.0.0 | Architecture: Modular Monolith → Microservices | Stack: Spring Boot 3.4.x + JDK 21 + PostgreSQL + Redis*