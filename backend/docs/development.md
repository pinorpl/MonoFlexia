# MonoFlexia — Development Guide

This guide is for developers working on the MonoFlexia codebase. It covers local setup, running tests, adding features, and code conventions.

For architectural context, see [`docs/ARCHITECTURE.md`](ARCHITECTURE.md).
For the API reference, see [`docs/api-guide.md`](api-guide.md).

---

## Prerequisites

| Tool | Minimum version |
|------|-----------------|
| Java (JDK) | 21 |
| Maven | 3.9 |
| Docker | 24 (for Testcontainers and local DB) |

If you have multiple JDK versions installed, make sure `JAVA_HOME` points to Java 21 before running Maven:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # macOS
# or
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk       # Linux
```

---

## Local development

### 1. Start the database only

```bash
docker compose up postgres -d
```

This starts PostgreSQL 16 on `localhost:5432`. Flyway migrations run automatically on the first application start.

### 2. Configure environment

The application reads credentials from environment variables. For local development, the defaults in `application.yml` are sufficient:

```yaml
datasource:
  url: jdbc:postgresql://localhost:5432/monoflexia_db
  username: monoflexia_user
  password: monoflexia_pass
```

Override by setting environment variables if needed:

```bash
export DB_USERNAME=monoflexia_user
export DB_PASSWORD=monoflexia_pass
```

### 3. Run the application

```bash
./mvnw spring-boot:run
```

The API starts at `http://localhost:8080`. Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### 4. Run with Docker Compose (full stack)

```bash
cp .env.example .env
docker compose up --build
```

The `docker` Spring profile (`application-docker.yml`) is activated automatically via `SPRING_PROFILES_ACTIVE=docker` in docker-compose.yml.

---

## Running tests

### All tests

```bash
./mvnw test
```

Integration tests use **Testcontainers** and spin up a real PostgreSQL container. Docker must be running.

### Unit tests only (no Docker required)

```bash
./mvnw test -Dgroups="unit"
```

*(Tag unit tests with `@Tag("unit")` if you want this filter to work.)*

### Test structure

```
src/test/java/com/monoflexia/
├── user/
│   └── AuthServiceTest.java          Unit — Mockito mocks for UserRepository and JwtTokenProvider
├── dynamic/
│   ├── EntityServiceTest.java        Unit — Mockito
│   └── RecordServiceTest.java        Unit — Mockito (covers required field and type validation)
└── integration/
    ├── AuthControllerIT.java         Testcontainers — register, login, invalid credentials
    ├── DynamicEntityIT.java          Testcontainers — create entity, add attribute
    └── DynamicRecordIT.java          Testcontainers — create record, validation errors, list
```

Integration tests:
- Use `@SpringBootTest(webEnvironment = RANDOM_PORT)` and `@AutoConfigureMockMvc`.
- Start a real PostgreSQL container via `@Testcontainers` + `@Container`.
- Override the datasource with `@DynamicPropertySource`.
- Flyway migrations run automatically against the test container.

---

## Database migrations

Migrations live in `src/main/resources/db/migration/` and follow Flyway's `V{n}__{description}.sql` naming convention.

| File | What it does |
|------|-------------|
| `V1__create_user_schema_and_table.sql` | Creates schema `user_service` and table `users` |
| `V2__add_gin_indexes_users.sql` | Unique indexes on `username` and `email` |
| `V3__create_dynamic_model_schema.sql` | Creates schema `dynamic_model`, tables `entity_definition`, `attribute_definition`, `dynamic_record` |
| `V4__add_gin_indexes.sql` | GIN index on `dynamic_record.properties` for fast JSONB queries |

### Adding a new migration

1. Create `V{next_number}__{short_description}.sql` in `db/migration/`.
2. Never edit an already-applied migration file — Flyway checksums them.
3. Test the migration locally by dropping and recreating the DB, then starting the app.

---

## Adding a new bounded context

Follow the same layering pattern as `user` and `dynamic`:

```
src/main/java/com/monoflexia/{context}/
├── domain/
│   ├── {Aggregate}.java              JPA entity — no Spring annotations in domain
│   ├── {Context}Repository.java      Port (plain Java interface)
│   └── exception/
├── application/
│   ├── {Context}Service.java         Use cases — depends only on domain ports
│   └── dto/                          Records for requests and responses
└── infrastructure/
    ├── persistence/
    │   ├── {Context}JpaRepository.java      Spring Data JPA
    │   └── {Context}RepositoryAdapter.java  Implements the domain port
    └── web/
        └── {Context}Controller.java   REST controller — delegates to service, no business logic
```

**Checklist for a new context:**

- [ ] Domain layer has zero Spring or JPA imports (except `jakarta.persistence` on entities).
- [ ] Repository port is a plain interface in the domain package.
- [ ] Application service receives the port via constructor injection (Lombok `@RequiredArgsConstructor`).
- [ ] New Flyway migration for any new tables.
- [ ] Unit tests for the service (mock the ports).
- [ ] Integration test for the controller (Testcontainers).
- [ ] `GlobalExceptionHandler` updated if new domain exceptions are introduced.
- [ ] Both `api-guide.md` (user) and `ARCHITECTURE.md` (developer) updated.

---

## Code conventions

### General

- **Records** for all DTOs and value objects.
- **Lombok** is allowed only for: `@Slf4j`, `@Builder`, `@RequiredArgsConstructor`, `@Getter`, `@Setter`. Do **not** use `@Data` on JPA entities — it generates a `toString()` that may leak sensitive fields and an `equals`/`hashCode` that breaks Hibernate dirty tracking.
- Explicit imports only — no wildcard `import *`.
- Meaningful names; avoid abbreviations unless they are universally understood (`id`, `dto`, etc.).

### JPA entities

- Use `@GeneratedValue(strategy = GenerationType.UUID)` with a `UUID` PK.
- Map JSONB columns with `@JdbcTypeCode(SqlTypes.JSON)`.
- Provide `@Builder.Default` for collections and timestamps to avoid null surprises.
- Exclude sensitive fields (e.g. `passwordHash`) from `toString()`.

### Error handling

- Domain exceptions extend `RuntimeException` and are declared in `domain/exception/`.
- All domain exceptions must be mapped in `GlobalExceptionHandler` with a deterministic HTTP status.
- Never let a `500` reach the client with internal details — the generic handler already prevents this.

### Security

- No business logic in controllers — they validate input (`@Valid`) and delegate.
- RBAC rules are centralised in `SecurityConfig`. Do not duplicate them with `@PreAuthorize` unless fine-grained method-level control is needed.
- Never log sensitive values: passwords, tokens, or hashes.

---

## Configuration reference

### `application.yml` (local / default)

| Key | Default | Description |
|-----|---------|-------------|
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/monoflexia_db` | DB connection URL |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Schema managed by Flyway; Hibernate only validates |
| `jwt.private-key-path` | `classpath:keys/private-dev.pem` | Path to RSA private key — **dev only** |
| `jwt.public-key-path` | `classpath:keys/public-dev.pem` | Path to RSA public key |
| `jwt.expiration-hours` | `24` | Token lifetime |
| `jwt.issuer` | `monoflexia` | Value of the `iss` JWT claim |

### `application-docker.yml` (Docker profile)

Overrides datasource URL to use the `postgres` service name inside the Docker network. Swagger UI and API docs are disabled in this profile to reduce the attack surface.

---

## Useful commands

```bash
# Check Flyway migration status
./mvnw flyway:info

# Compile only (fast feedback)
./mvnw compile

# Package without tests
./mvnw package -DskipTests

# View Spring Boot auto-configuration report
./mvnw spring-boot:run -Dspring-boot.run.arguments="--debug"
```
