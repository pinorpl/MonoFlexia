# MonoFlexia — Architecture & Developer Guide

This document is intended for developers maintaining or extending MonoFlexia. It covers architectural decisions, module structure, data model, security internals, and contribution guidelines.

For the user-facing API reference, see [`docs/api-guide.md`](api-guide.md).

---

## Table of contents

1. [Why a modular monolith](#1-why-a-modular-monolith)
2. [Project structure](#2-project-structure)
3. [Bounded contexts and layering](#3-bounded-contexts-and-layering)
4. [Authentication flow](#4-authentication-flow)
5. [Data model](#5-data-model)
6. [Architectural decisions (ADRs)](#6-architectural-decisions-adrs)
7. [Technology stack](#7-technology-stack)
8. [Development setup](#8-development-setup)  *(quick reference — full guide in [`docs/development.md`](development.md))*

---

## 1. Why a modular monolith

MonoFlexia is designed as a **single deployable JVM process** divided into isolated bounded contexts that communicate through in-process service injection — not HTTP. This is a deliberate trade-off:

| Concern | Microservices | Modular monolith (chosen) |
|---------|--------------|--------------------------|
| Operational complexity | High (service discovery, networking) | Low (one process, one DB) |
| Local dev experience | Requires orchestration | `./mvnw spring-boot:run` |
| Transaction boundaries | Distributed (saga / 2PC) | Single ACID transaction |
| Refactoring to services later | Already separated | Package boundaries are clear; extraction is possible |

The rule is: **no HTTP calls between bounded contexts**. If a context needs data from another, it calls a Spring bean — not a REST endpoint.

---

## 2. Project structure

```
src/main/java/com/monoflexia/
├── MonoFlexiaApplication.java          Entry point
│
├── user/                               User bounded context
│   ├── domain/
│   │   ├── User.java                   JPA entity (UUID PK, JSONB roles & properties)
│   │   ├── Email.java                  Value object (record)
│   │   ├── Password.java               Value object with static factories ofRaw / ofHash
│   │   ├── UserRepository.java         Port (plain Java interface — no Spring)
│   │   └── exception/
│   │       ├── UserAlreadyExistsException.java
│   │       └── InvalidCredentialsException.java
│   ├── application/
│   │   ├── AuthService.java            Use cases: register, login
│   │   └── dto/
│   │       ├── RegisterRequest.java    Validated record
│   │       ├── LoginRequest.java
│   │       └── AuthResponse.java
│   └── infrastructure/
│       ├── persistence/
│       │   ├── UserJpaRepository.java  Spring Data JPA
│       │   └── UserRepositoryAdapter.java  Implements UserRepository port
│       ├── security/
│       │   └── JwtTokenProvider.java   RS256 token generation (Nimbus JOSE+JWT)
│       └── web/
│           └── AuthController.java     POST /api/v1/auth/**
│
├── dynamic/                            Dynamic content bounded context
│   ├── domain/
│   │   ├── EntityDefinition.java       Content type definition
│   │   ├── AttributeDefinition.java    Typed field descriptor (STRING/NUMBER/BOOLEAN/DATE)
│   │   ├── DynamicRecord.java          Content record with JSONB properties
│   │   ├── EntityDefinitionRepository.java  Port
│   │   ├── DynamicRecordRepository.java     Port
│   │   └── exception/
│   │       ├── EntityNotFoundException.java
│   │       └── InvalidPropertyException.java
│   ├── application/
│   │   ├── EntityService.java          Use cases: createEntity, addAttribute, list, getById
│   │   ├── RecordService.java          Use cases: createRecord (with validation), list, getById
│   │   └── dto/                        Request/response records
│   └── infrastructure/
│       ├── persistence/                JPA repos + adapters
│       └── web/
│           ├── EntityDefinitionController.java  /api/v1/dynamic/entities
│           └── DynamicRecordController.java     /api/v1/dynamic/records
│
└── infrastructure/                     Cross-cutting concerns
    ├── config/
    │   ├── SecurityConfig.java         SecurityFilterChain, JwtDecoder, CORS, RBAC rules
    │   ├── JwtProperties.java          @ConfigurationProperties — key paths, expiry, issuer
    │   └── OpenApiConfig.java          Springdoc Bearer security scheme
    └── error/
        ├── GlobalExceptionHandler.java @RestControllerAdvice — maps domain exceptions to HTTP
        └── ErrorResponse.java          Uniform error envelope (record)
```

### Key layering rule

Dependencies flow **inward only**:

```
infrastructure  →  application  →  domain
   (Spring)        (use cases)    (pure Java)
```

The domain layer has zero dependencies on Spring, JPA, or any framework. This makes it trivially unit-testable with plain Java.

---

## 3. Bounded contexts and layering

### 3.1 User context

**Domain** — `User` is the aggregate root. `Email` and `Password` are value objects that encapsulate formatting and hashing concerns. `UserRepository` is a port (plain interface) that the domain uses; the actual implementation (`UserRepositoryAdapter`) lives in infrastructure and delegates to `UserJpaRepository` (Spring Data).

**Application** — `AuthService` orchestrates the two use cases:
- `register`: checks uniqueness, hashes the password via `PasswordEncoder`, persists the user, issues a JWT.
- `login`: looks up by email, verifies the BCrypt hash, issues a JWT.

`AuthService` has no knowledge of HTTP or JPA; it only calls the `UserRepository` port and `JwtTokenProvider`.

**Infrastructure** — `JwtTokenProvider` uses the Nimbus JOSE+JWT library to build and sign RS256 tokens. The private key is loaded from the path configured in `JwtProperties`. `AuthController` delegates directly to `AuthService` with no business logic of its own.

### 3.2 Dynamic content context

**Domain** — `EntityDefinition` is the aggregate root for content schemas; it owns a collection of `AttributeDefinition`. `DynamicRecord` stores freeform content in a JSONB `properties` map.

**Application** — `RecordService.createRecord()` performs two-phase validation before persisting:
1. Required fields: every `AttributeDefinition` with `required=true` must be present in `properties`.
2. Type coercion: values are checked against the declared `dataType` (STRING → `instanceof String`, NUMBER → `instanceof Number`, etc.).

Extra fields not declared in the schema are currently accepted. See [`docs/development.md`](development.md) for how to change this behaviour.

### 3.3 Shared infrastructure

`SecurityConfig` centralises the entire security surface:
- Stateless session (no `HttpSession`).
- Public routes: `/api/v1/auth/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/actuator/health`.
- `POST /api/v1/dynamic/**` restricted to `ROLE_ADMIN`.
- All other routes require any authenticated principal.
- The JWT converter reads the `roles` claim and prefixes each value with `ROLE_` to match Spring's `GrantedAuthority` convention.

`GlobalExceptionHandler` maps every domain exception to a deterministic HTTP status and a uniform `ErrorResponse` envelope. The generic `Exception` handler logs the full stack trace server-side but returns only `"An unexpected error occurred"` to the caller.

---

## 4. Authentication flow

```
Client                      AuthController        AuthService          JwtTokenProvider
  │                               │                    │                      │
  │  POST /auth/login             │                    │                      │
  │──────────────────────────────▶│                    │                      │
  │                               │  login(request)    │                      │
  │                               │───────────────────▶│                      │
  │                               │                    │  findByEmail()       │
  │                               │                    │─────────────────┐    │
  │                               │                    │  BCrypt.matches()│    │
  │                               │                    │◀────────────────┘    │
  │                               │                    │  generateToken(user) │
  │                               │                    │─────────────────────▶│
  │                               │                    │                      │ RS256 sign
  │                               │                    │◀─────────────────────│
  │◀──────────────────────────────│                    │                      │
  │  200 { token, userId, ... }   │                    │                      │
```

**Token claims:**

| Claim | Value |
|-------|-------|
| `sub` | User UUID |
| `username` | Username string |
| `email` | Email address |
| `roles` | JSON array, e.g. `["USER","ADMIN"]` |
| `iss` | `monoflexia` |
| `iat` | Issue timestamp |
| `exp` | Issue time + `jwt.expiration-hours` (default 24h) |

**Validation path (incoming requests):**

`NimbusJwtDecoder` (configured with the RSA public key) decodes and verifies the signature. `JwtAuthenticationConverter` maps the `roles` claim to `GrantedAuthority` objects. No session is created.

---

## 5. Data model

### Schema `user_service`

```sql
users (
  id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
  username      VARCHAR(50)  UNIQUE NOT NULL,
  email         VARCHAR(255) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  roles         JSONB        NOT NULL DEFAULT '["USER","ADMIN"]',
  properties    JSONB        NOT NULL DEFAULT '{}',
  created_at    TIMESTAMP    NOT NULL DEFAULT NOW()
)
```

`roles` is stored as JSONB to allow flexible role assignments without a join table. `properties` is an open map for future per-user metadata (avatar, locale, etc.).

### Schema `dynamic_model`

```sql
entity_definition (
  id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
  name        VARCHAR(100) UNIQUE NOT NULL,
  description TEXT,
  created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
)

attribute_definition (
  id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  entity_id      UUID        NOT NULL REFERENCES entity_definition(id),
  attribute_name VARCHAR(100) NOT NULL,
  data_type      VARCHAR(20)  NOT NULL,   -- STRING | NUMBER | BOOLEAN | DATE
  required       BOOLEAN      NOT NULL DEFAULT FALSE
)

dynamic_record (
  id             UUID      PRIMARY KEY DEFAULT gen_random_uuid(),
  entity_id      UUID      NOT NULL REFERENCES entity_definition(id),
  core_record_id UUID,                   -- optional link to a user record
  properties     JSONB     NOT NULL DEFAULT '{}',
  created_at     TIMESTAMP NOT NULL DEFAULT NOW()
)
```

A GIN index on `dynamic_record.properties` (`jsonb_path_ops`) enables efficient containment queries (`@>`) without full-table scans.

### Why JSONB instead of a traditional EAV table?

See [ADR-002](#adr-002-jsonb-over-eav-for-dynamic-properties) below.

---

## 6. Architectural decisions (ADRs)

### ADR-001: Modular monolith over microservices

**Status:** Accepted  
**Context:** The project is in early development with a small team and no existing operational infrastructure.  
**Decision:** Ship as a single Spring Boot process with package-level module separation. Bounded contexts communicate through injected Spring beans, not HTTP.  
**Consequences:** Lower operational overhead; acceptable risk because module boundaries are enforced by package structure and port interfaces. Migration to microservices remains feasible — each bounded context already has its own repository ports and application services.

---

### ADR-002: JSONB over EAV for dynamic properties

**Status:** Accepted  
**Context:** The CMS must support user-defined content schemas where the set of attributes is unknown at compile time.  
**Decision:** Store record properties as a single JSONB column rather than an Entity–Attribute–Value table.  
**Reasoning:**
- EAV requires a join per attribute to reconstruct a record; JSONB retrieves the full record in one row.
- PostgreSQL's GIN indexes provide fast containment and path queries on JSONB with no application-level work.
- Schema validation (required fields, type checking) is enforced in `RecordService`, not in the DB schema, keeping the DB simple.  
**Consequences:** Full-text search across properties requires `pg_trgm` or an external index (Elasticsearch). This is accepted for the initial version.

---

### ADR-003: RS256 (asymmetric) JWT over HS256

**Status:** Accepted  
**Context:** Token signing algorithm choice for stateless authentication.  
**Decision:** Use RS256 with a 2048-bit RSA key pair.  
**Reasoning:**
- With HS256, any service holding the shared secret can both verify *and* forge tokens. RS256 separates these capabilities: only the monolith (holder of the private key) can sign; any downstream consumer with the public key can verify.
- Better alignment with the OAuth2 resource server model used by Spring Security.  
**Consequences:** Key management is more involved than a shared secret. Dev keys are included in the classpath for local development **only** — they must never be used in production.

---

### ADR-005: In-process rate limiting with Bucket4j + Caffeine

**Status:** Accepted
**Context:** Auth endpoints need protection against brute-force without the operational overhead of Redis.
**Decision:** Use `bucket4j-core` with a Caffeine-backed `ConcurrentHashMap` for per-IP token buckets. Buckets expire after 1 hour of inactivity to bound memory.
**Consequences:** Rate limiting is local to the JVM instance — a multi-instance deployment requires a distributed store (Bucket4j + Redis). Acceptable for the single-process monolith.

---

### ADR-004: No message broker or search engine in initial version

**Status:** Accepted  
**Context:** The specification considered RabbitMQ and Elasticsearch for async processing and full-text search.  
**Decision:** Omit both from the initial version.  
**Reasoning:** PostgreSQL JSONB with GIN indexes satisfies the search requirements for early-stage data volumes. Adding a broker introduces deployment and operational complexity that is not justified yet.  
**Consequences:** Full-text search is limited to PostgreSQL's native capabilities. When volumes or search complexity grow, Elasticsearch can be introduced as a read model fed by Debezium CDC or a domain event mechanism.

---

## 7. Technology stack

| Concern | Technology | Version |
|---------|-----------|---------|
| Runtime | Java, Spring Boot | 21, 3.3.5 |
| Web | Spring MVC | — |
| Security | Spring Security, OAuth2 Resource Server, Nimbus JOSE+JWT | — |
| Persistence | Spring Data JPA, Hibernate 6 | — |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | (managed by Spring Boot) |
| API docs | Springdoc OpenAPI (WebMVC UI) | 2.6.0 |
| Testing | JUnit 5, Mockito, Testcontainers (PostgreSQL) | — |
| Containerisation | Docker, Docker Compose | — |
| Build | Maven | 3.9+ |

---

## 8. Development setup

Full instructions are in [`docs/development.md`](development.md). Quick reference:

```bash
# Start only the database (for local Spring Boot run)
docker compose up postgres -d

# Run the application
./mvnw spring-boot:run

# Run all tests (requires Docker for Testcontainers)
./mvnw test

# Build the Docker image and start everything
docker compose up --build
```
