# MonoFlexia — Local Development Guide

This guide covers how to run the full stack locally without Docker, run tests, and extend the project.

For architecture and module structure see [`ARCHITECTURE.md`](ARCHITECTURE.md).
For the API reference see [`api-guide.md`](api-guide.md).

---

## Table of contents

1. [Prerequisites](#1-prerequisites)
2. [Running the backend locally](#2-running-the-backend-locally)
3. [Running the frontend locally](#3-running-the-frontend-locally)
4. [Running everything with Docker](#4-running-everything-with-docker)
5. [Running tests](#5-running-tests)
6. [Database — Flyway migrations](#6-database--flyway-migrations)
7. [Environment variables reference](#7-environment-variables-reference)
8. [Adding a backend feature](#8-adding-a-backend-feature)
9. [Adding a frontend page](#9-adding-a-frontend-page)
10. [Granting ADMIN to a user](#10-granting-admin-to-a-user)

---

## 1. Prerequisites

| Tool | Version | Check |
|------|---------|-------|
| Java (JDK) | 21 | `java -version` |
| Maven | 3.9+ (or use `./mvnw`) | `mvn -v` |
| Node.js | 20 LTS | `node -v` |
| pnpm | 9 | `pnpm -v` |
| PostgreSQL | 16 | `psql --version` |
| Docker | 25+ | `docker -v` |
| Docker Compose | v2 | `docker compose version` |

> pnpm install: `npm install -g pnpm@9`

---

## 2. Running the backend locally

### 2.1 Start Mailpit (local SMTP capture)

Email verification is part of the registration flow. For local development, Mailpit captures all outbound email and provides a web UI.

```bash
# Quickest: run Mailpit as a Docker container
docker run -d --name mf-mailpit \
  -p 1025:1025 \
  -p 8025:8025 \
  axllent/mailpit:latest
```

Open `http://localhost:8025` to read captured emails. No authentication required.

`application.yml` already points `spring.mail.host=localhost` / `port=1025` in the default profile — no extra config needed.

> When using `docker compose up`, Mailpit is started automatically as the `mailpit` service.

### 2.2 Start a local PostgreSQL database

```bash
# Option A — Docker (quick)
docker run -d --name mf-postgres \
  -e POSTGRES_DB=monoflexia_db \
  -e POSTGRES_USER=monoflexia_user \
  -e POSTGRES_PASSWORD=localdev \
  -p 5432:5432 \
  postgres:16-alpine

# Option B — native PostgreSQL
createuser monoflexia_user
createdb -O monoflexia_user monoflexia_db
```

### 2.2 Dev RSA keys

Dev keys are included in `backend/src/main/resources/keys/` (classpath). Spring picks them up automatically in the default profile — no env vars needed for local dev.

### 2.3 Run the API

```bash
cd backend

# Using the Maven wrapper (recommended)
./mvnw spring-boot:run

# Or with Gradle wrapper if migrated
# ./gradlew bootRun
```

The API starts on `http://localhost:8080`. Swagger UI is at `http://localhost:8080/swagger-ui.html`.

`application.yml` default datasource: `jdbc:postgresql://localhost:5432/monoflexia_db` with user `monoflexia_user` / password `localdev`.

> To override without touching `application.yml`, set `SPRING_DATASOURCE_PASSWORD=your-password` in your shell.

---

## 3. Running the frontend locally

```bash
cd frontend

# Install dependencies (first time or after lockfile changes)
pnpm install

# Start the dev server
pnpm dev
```

The admin UI starts on `http://localhost:3000`.

By default, `NEXT_PUBLIC_API_URL` is `http://localhost:8080/api/v1`. To override:

```bash
NEXT_PUBLIC_API_URL=http://other-host:8080/api/v1 pnpm dev
```

### Hot reload

Both the Next.js dev server and `spring-boot:run` support hot reload:
- Backend: save a `.java` file → `spring-devtools` restarts the context automatically (add `spring-boot-devtools` to `pom.xml` for best results).
- Frontend: any file save triggers HMR via Turbopack (Next.js 14 default).

---

## 4. Running everything with Docker

Single-command startup:

```bash
# From the monorepo root
cp .env.example .env

# Fill in JWT keys (uses dev keys from classpath for convenience)
export JWT_PRIVATE_KEY_PEM=$(base64 -w0 backend/src/main/resources/keys/private-dev.pem)
export JWT_PUBLIC_KEY_PEM=$(base64 -w0 backend/src/main/resources/keys/public-dev.pem)

# Start all services (postgres + mailpit + backend + frontend)
docker compose up --build
```

Mailpit web UI is available at `http://localhost:8025` when running via Docker Compose.

Stop:
```bash
docker compose down          # keeps postgres volume
docker compose down -v       # also destroys postgres data
```

Rebuild only one service:
```bash
docker compose up --build backend
```

---

## 5. Running tests

### Backend tests

```bash
cd backend

# All tests (unit + integration via Testcontainers)
./mvnw verify

# Unit tests only (fast, no Docker required)
./mvnw test -Dtest="*Test"

# Integration tests only
./mvnw verify -Dit.test="*IT"

# Single class
./mvnw test -Dtest="RecordServiceTest"
```

Testcontainers starts a real PostgreSQL container for integration tests. Docker must be running.

`AuthControllerIT` uses **GreenMail** (in-process SMTP) — no external mail server needed for tests.

#### OWASP dependency check (takes ~5 min on first run)

```bash
./mvnw dependency-check:check -Dskip.dependency.check=false
```

### Frontend tests

```bash
cd frontend

# Unit tests (Jest + Testing Library)
pnpm test

# Watch mode
pnpm test --watch

# Coverage
pnpm test --coverage
```

---

## 6. Database — Flyway migrations

Migrations live in `backend/src/main/resources/db/migration/`. Flyway runs automatically on startup.

| File | Purpose |
|------|---------|
| `V1__init_schemas.sql` | Create `user_service` and `dynamic_model` schemas |
| `V2__user_table.sql` | `users` table + BCrypt column |
| `V3__dynamic_model.sql` | `entity_definition`, `attribute_definition`, `dynamic_record` + GIN index |
| `V4__indexes.sql` | Additional performance indexes |
| `V5__fix_default_user_role.sql` | Set default role to `["USER"]`; migrate old `["USER","ADMIN"]` rows |
| `V6__seed_initial_admin.sql` | Insert initial admin user if table is empty (idempotent) |
| `V7__add_user_enabled.sql` | Add `enabled` column; activate all existing users (admin included) |

To add a migration, create `V8__description.sql` in the same folder. Never edit existing migration files.

To reset the local database:

```bash
docker stop mf-postgres && docker rm mf-postgres
# then re-run step 2.1 — Flyway re-applies all migrations on next startup
```

---

## 7. Environment variables reference

| Variable | Default (local dev) | Required in Docker |
|----------|--------------------|--------------------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/monoflexia_db` | Yes |
| `SPRING_DATASOURCE_USERNAME` | `monoflexia_user` | Yes |
| `SPRING_DATASOURCE_PASSWORD` | `localdev` | Yes |
| `JWT_PRIVATE_KEY_PEM` | _(classpath fallback)_ | Yes |
| `JWT_PUBLIC_KEY_PEM` | _(classpath fallback)_ | Yes |
| `JWT_EXPIRATION_HOURS` | `24` | No (defaults to 24) |
| `JWT_ISSUER` | `monoflexia` | No (defaults to monoflexia) |
| `NEXT_PUBLIC_API_URL` | `http://localhost:8080/api/v1` | Yes (set in docker-compose) |

See `.env.example` at the repository root for all variables.

---

## 8. Adding a backend feature

Follow the bounded-context layering:

1. **Domain** — add an entity or value object in the relevant context package. Use `@Entity`, not any framework-specific annotation in the domain model itself where possible.
2. **Port** — add a repository interface extending `JpaRepository` (or a custom Spring Data interface).
3. **Application** — add a service class `@Service` calling the repository port. DTOs must be Java `record` types.
4. **Infrastructure** — add a `@RestController` that calls the service. Annotate with `@Validated` to trigger Bean Validation.
5. **Migration** — add `Vn__description.sql` if the feature requires schema changes.
6. **Tests** — unit test the service with Mockito; integration test the controller with `MockMvc` + Testcontainers.

### Naming conventions

| Layer | Suffix example |
|-------|---------------|
| Domain entity | `DynamicRecord` |
| Repository port | `DynamicRecordRepository` |
| JPA repo | `DynamicRecordJpaRepository` |
| Service | `RecordService` |
| Controller | `DynamicRecordController` |
| DTO | `CreateRecordRequest`, `DynamicRecordResponse` (records) |

---

## 9. Adding a frontend page

1. Create the page directory in `frontend/src/app/my-section/`.
2. Add `page.tsx` (Server Component by default; add `'use client'` at the top if state or hooks needed).
3. Add data-fetching hooks in `frontend/src/hooks/useMyData.ts` (SWR pattern).
4. Add API functions in `frontend/src/lib/api.ts`.
5. Add TypeScript types in `frontend/src/lib/types.ts`.
6. Add route to the Sidebar `navItems` array in `frontend/src/components/layout/Sidebar.tsx`.
7. Protect the route in `middleware.ts` if it requires authentication (all routes except `/login` and `/register` are protected by default).

### Component guidelines

- Use MUI v6 components (`Box`, `Stack`, `Typography`, `DataGrid`, `Dialog`, etc.) — do not add custom CSS when MUI's `sx` prop covers the need.
- Form state via `react-hook-form` + `zodResolver`. Define the Zod schema in the same file as the form component.
- Role checks: `const { roles } = useAuth();` then `roles.includes('ADMIN')` to show/hide admin controls.

---

## 10. First login

A seed admin user is created automatically by migration V6 if no users exist:

| Field | Value |
|-------|-------|
| Email | `admin@monoflexia.com` |
| Password | `Admin@Flex1!` |

> Change the password after first login in production.

## 11. Granting ADMIN to a user

There is no UI for this — do it directly in PostgreSQL:

```sql
-- Connect to the database
psql -h localhost -U monoflexia_user -d monoflexia_db

-- Grant ADMIN to a specific user
UPDATE user_service.users
SET roles = '["USER","ADMIN"]'::jsonb
WHERE email = 'admin@example.com';
```

The change takes effect on the next login (the token is re-issued with updated roles).
