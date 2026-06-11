# MonoFlexia — Architecture & Developer Guide

This document is for developers maintaining or extending MonoFlexia. It covers architectural decisions, module structure, data model, security internals, and contribution guidelines.

For the user-facing API reference, see [`docs/api-guide.md`](api-guide.md).
For local development setup, see [`docs/development.md`](development.md).

---

## Table of contents

1. [Repository structure](#1-repository-structure)
2. [Why a modular monolith](#2-why-a-modular-monolith)
3. [Backend — bounded contexts and layering](#3-backend--bounded-contexts-and-layering)
4. [Frontend — module structure](#4-frontend--module-structure)
5. [Authentication flow](#5-authentication-flow)
6. [Data model](#6-data-model)
7. [Architectural decisions (ADRs)](#7-architectural-decisions-adrs)
8. [Technology stack](#8-technology-stack)
9. [Security hardening applied](#9-security-hardening-applied)

---

## 1. Repository structure

```
cmsJavaMonolito/
├── backend/                        Spring Boot API (Java 21)
│   ├── src/main/java/com/monoflexia/
│   │   ├── user/                   User bounded context
│   │   ├── dynamic/                Dynamic content bounded context
│   │   └── infrastructure/         Cross-cutting: security, error handling
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   ├── application-docker.yml
│   │   ├── db/migration/           Flyway SQL migrations (V1–V5)
│   │   └── keys/                   RSA dev keys (local only — never production)
│   └── Dockerfile
│
├── frontend/                       Next.js 14 Admin UI (TypeScript)
│   ├── src/
│   │   ├── app/                    Next.js App Router pages
│   │   ├── components/             UI components (MUI-based)
│   │   ├── lib/                    api.ts, auth.ts, types.ts
│   │   └── hooks/                  SWR data-fetching hooks
│   └── Dockerfile
│
├── docs/                           Project-level documentation (this folder)
│   ├── api-guide.md                User-facing API reference
│   ├── ARCHITECTURE.md             This file
│   ├── development.md              Local development guide
│   └── local/                      (gitignored) private notes, scratch pads
│
├── docker-compose.yml              Orchestrates postgres + backend + frontend
├── .env.example                    Environment variable template
├── .gitignore
├── README.md                       Project entry point (GitHub)
└── CLAUDE.md                       (gitignored) AI assistant context
```

---

## 2. Why a modular monolith

MonoFlexia is a **single deployable unit** divided into isolated bounded contexts that communicate through in-process Spring bean injection — never HTTP calls between modules.

| Concern | Microservices | Modular monolith (chosen) |
|---------|--------------|--------------------------|
| Operational complexity | High | Low (one JVM process, one DB) |
| Local dev experience | Requires orchestration | `./mvnw spring-boot:run` |
| Transaction boundaries | Distributed (saga) | Single ACID transaction |
| Migration to services | Hard | Feasible — port boundaries are clean |

**Rule:** no HTTP calls between bounded contexts. Cross-context communication is via injected Spring beans only.

---

## 3. Backend — bounded contexts and layering

### Layering rule (hexagonal / ports & adapters)

```
infrastructure  →  application  →  domain
   (Spring)        (use cases)    (pure Java, no framework)
```

### 3.1 User context (`com.monoflexia.user`)

| Layer | Key classes |
|-------|------------|
| Domain | `User` (JPA entity), `Email`/`Password` (value objects), `UserRepository` (port) |
| Application | `AuthService` (register + login use cases), DTOs as Java records |
| Infrastructure | `UserJpaRepository`, `UserRepositoryAdapter`, `JwtTokenProvider`, `AuthController` |

`AuthService` knows nothing about HTTP or JPA — it calls the `UserRepository` port only.

### 3.2 Dynamic content context (`com.monoflexia.dynamic`)

| Layer | Key classes |
|-------|------------|
| Domain | `EntityDefinition`, `AttributeDefinition`, `DynamicRecord` (JSONB), repository ports |
| Application | `EntityService`, `RecordService` (validates required fields + types + strict schema), DTOs |
| Infrastructure | JPA repos, adapters, `EntityDefinitionController`, `DynamicRecordController` |

`RecordService.validateProperties()` enforces:
1. **Undeclared fields** are rejected (strict mode).
2. **Required attributes** must be present.
3. **Type validation**: NUMBER, BOOLEAN, DATE (ISO 8601 via `LocalDate.parse()`).

### 3.3 Shared infrastructure (`com.monoflexia.infrastructure`)

| Class | Responsibility |
|-------|---------------|
| `SecurityConfig` | SecurityFilterChain, JWT decoder with issuer validation, CORS, HTTP security headers, RBAC rules for all HTTP methods |
| `JwtProperties` | `@ConfigurationProperties` — key paths, expiry, issuer |
| `RateLimitService` | Bucket4j + Caffeine in-memory rate limiting (5 login/min, 10 register/10 min per IP) |
| `GlobalExceptionHandler` | Maps domain exceptions to deterministic HTTP statuses; never exposes stack traces |

---

## 4. Frontend — module structure

```
frontend/src/
├── app/                            Next.js App Router
│   ├── layout.tsx                  Root shell: Navbar + Sidebar
│   ├── middleware.ts                Passthrough only (auth handled client-side by AuthGuard)
│   ├── (auth)/login|register       Public auth pages (no sidebar)
│   ├── dashboard/                  Summary: entity count, recent records
│   ├── entities/                   List, detail, create, add attribute
│   └── records/[entityId]/         List (paginated), create (dynamic form)
│
├── components/
│   ├── AuthGuard.tsx               Client-side route guard — reads localStorage, redirects to /login if no valid token
│   ├── ThemeRegistry.tsx           MUI AppRouterCacheProvider + ThemeProvider
│   ├── layout/                     Navbar, Sidebar
│   ├── auth/                       LoginForm, RegisterForm
│   ├── entities/                   EntityList, EntityForm, AttributeForm
│   └── records/                    RecordTable, DynamicRecordForm
│
├── lib/
│   ├── api.ts                      Fetch wrapper: attaches Bearer, handles 401
│   ├── auth.ts                     Token in localStorage, JWT payload parser for roles
│   └── types.ts                    TypeScript types mirroring backend DTOs
│
└── hooks/
    ├── useAuth.ts                  Session state (token + roles)
    ├── useEntities.ts              SWR → GET /dynamic/entities
    ├── useEntity.ts                SWR → GET /dynamic/entities/{id}
    └── useRecords.ts               SWR → GET /dynamic/records/{entityId}?page=N
```

### Role-aware UI

Roles are parsed from the JWT payload (base64 decode, no library needed):

```typescript
// lib/auth.ts
export function parseRoles(token: string): string[] {
  const payload = JSON.parse(atob(token.split('.')[1]));
  return payload.roles ?? [];
}
```

Components check `roles.includes('ADMIN')` to show/hide create buttons and forms.

### Dynamic record form

`DynamicRecordForm` builds a Zod schema at runtime from `attributes[]`:

| `dataType` | Input | Zod rule |
|------------|-------|----------|
| STRING | `<TextField>` | `z.string()` |
| NUMBER | `<TextField type="number">` | `z.coerce.number()` |
| BOOLEAN | `<Checkbox>` | `z.boolean()` |
| DATE | `<DatePicker>` | `z.string().regex(/^\d{4}-\d{2}-\d{2}$/)` |

---

## 5. Authentication flow

```
Client          AuthController      AuthService        JwtTokenProvider
  │                  │                  │                    │
  │ POST /auth/login  │                  │                    │
  │─────────────────▶│                  │                    │
  │                  │ login(request)   │                    │
  │                  │─────────────────▶│                    │
  │                  │                  │ findByEmail()      │
  │                  │                  │ BCrypt.matches()   │
  │                  │                  │ generateToken(user)│
  │                  │                  │───────────────────▶│
  │                  │                  │                    │ RS256 sign + jti
  │◀─────────────────│                  │◀───────────────────│
  │ { token, roles } │                  │                    │
```

**Token claims:** `sub` (userId), `username`, `email`, `roles[]`, `iss=monoflexia`, `jti` (unique), `iat`, `exp`.

**Validation:** `NimbusJwtDecoder` verifies signature + expiry + issuer on every request. The `JwtAuthenticationConverter` maps `roles` → `ROLE_` prefixed `GrantedAuthority`.

**Rate limiting:** 5 login attempts / minute per IP. 429 after that.

---

## 6. Data model

### Schema `user_service`

```sql
users (
  id            UUID PK DEFAULT gen_random_uuid(),
  username      VARCHAR(50)  UNIQUE NOT NULL,
  email         VARCHAR(255) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,           -- BCrypt
  roles         JSONB NOT NULL DEFAULT '["USER"]', -- USER only by default
  properties    JSONB NOT NULL DEFAULT '{}',
  created_at    TIMESTAMP NOT NULL DEFAULT NOW()
)
```

### Schema `dynamic_model`

```sql
entity_definition (id, name UNIQUE, description, created_at)

attribute_definition (
  id, entity_id FK, attribute_name, data_type VARCHAR(20), required BOOLEAN
)

dynamic_record (
  id, entity_id FK, core_record_id UUID nullable,
  properties JSONB NOT NULL DEFAULT '{}',   -- GIN indexed
  created_at
)
```

GIN index on `dynamic_record.properties` (`jsonb_path_ops`) for containment queries.

### Seed data (V6 migration)

An initial admin user is inserted on first startup if the `users` table is empty:

| Field | Value |
|-------|-------|
| email | `admin@monoflexia.com` |
| password | `Admin@Flex1!` |
| roles | `["USER","ADMIN"]` |

> Change this password immediately after first login in production.

---

## 7. Architectural decisions (ADRs)

### ADR-001: Modular monolith over microservices
Single JVM, package-level isolation, in-process communication. Extractable to services when justified by scale.

### ADR-002: JSONB over EAV for dynamic properties
One row per record, GIN-indexed. No join per attribute. Type validation in application layer (`RecordService`), not in the DB schema.

### ADR-003: RS256 (asymmetric) JWT over HS256
Private key signs (backend only). Public key verifies (any consumer). Aligns with OAuth2 resource server model. Dev keys in classpath; production keys via env vars.

### ADR-004: No message broker or search engine in v1
PostgreSQL JSONB + GIN satisfies early-stage search. Elasticsearch via CDC (Debezium) when volumes justify it.

### ADR-005: In-process rate limiting (Bucket4j + Caffeine)
Per-IP token buckets with Caffeine TTL. Sufficient for single-process monolith. Requires Redis for multi-instance deployments.

### ADR-006: MUI v6 for the admin frontend
Admin dashboard use case — tables, forms, dialogs — maps well to MUI's component set. Faster than building from scratch. Tree-shaking keeps bundle size acceptable.

### ADR-007: pnpm for frontend dependency management
Strict module isolation (no phantom dependencies), content-addressable store, faster installs. `pnpm install --frozen-lockfile` in Docker.

---

## 8. Technology stack

| Concern | Technology | Version |
|---------|-----------|---------|
| Backend runtime | Java, Spring Boot | 21, 3.3.5 |
| Backend security | Spring Security, OAuth2 Resource Server, Nimbus JOSE+JWT | — |
| Backend persistence | Spring Data JPA, Hibernate 6, PostgreSQL | 16 |
| Backend migrations | Flyway | managed by Spring Boot |
| Backend rate limiting | Bucket4j core + Caffeine | 8.10.1 |
| Backend API docs | Springdoc OpenAPI | 2.6.0 |
| Backend testing | JUnit 5, Mockito, Testcontainers | — |
| Frontend framework | Next.js (App Router) | 14 |
| Frontend language | TypeScript | 5 (strict) |
| Frontend UI | Material UI | 6 |
| Frontend forms | React Hook Form + Zod | — |
| Frontend fetching | SWR | — |
| Frontend package manager | pnpm | 9 |
| Containerisation | Docker, Docker Compose | — |

---

## 9. Security hardening applied

Complete list of changes applied during the security review (June 2026):

| Severity | Change |
|----------|--------|
| 🔴 Critical | RSA private key externalised to `JWT_PRIVATE_KEY_PEM` env var; cached at startup |
| 🔴 Critical | Default user role changed to `["USER"]`; ADMIN granted explicitly |
| 🔴 Critical | Rate limiting on `/auth/login` (5/min) and `/auth/register` (10/10min) per IP |
| 🔴 Critical | JWT `iss` claim validated on every incoming token |
| 🔴 Critical | `@Data` removed from `User` entity; `passwordHash` excluded from `toString()` |
| 🟠 High | PostgreSQL port not exposed to host in Docker |
| 🟠 High | Swagger UI disabled in `docker` profile |
| 🟠 High | No hardcoded password fallbacks in docker-compose |
| 🟠 High | CORS configured explicitly for `localhost:3000` |
| 🟠 High | HTTP security headers: HSTS, CSP, X-Frame-Options, Referrer-Policy |
| 🟠 High | Pagination (`Pageable`) on all list endpoints; max page size 100 |
| 🟠 High | Max 100 properties per record; request size limit 256KB |
| 🟡 Medium | Generic error message on register (prevents email/username enumeration) |
| 🟡 Medium | Strong password policy: uppercase + digit + special char |
| 🟡 Medium | ISO 8601 format validated for DATE attributes |
| 🟡 Medium | Undeclared properties rejected (strict schema mode) |
| 🟡 Medium | PUT/PATCH/DELETE on dynamic endpoints require ADMIN |
| 🟡 Medium | Structured audit logging for auth events |
| 🟡 Medium | `jti` (UUID) claim added to every token |
| 🟢 Low | OWASP Dependency-Check plugin added (`mvn dependency-check:check`) |
| 🟢 Low | RSA keys cached at startup (single `@PostConstruct` load) |
| 🟢 Low | Docker process runs as non-root user |
