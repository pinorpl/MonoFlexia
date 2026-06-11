# MonoFlexia

**MonoFlexia** is a headless CMS that lets you define content schemas at runtime and manage records through a REST API. Authentication is handled with JWT tokens; all content operations are protected by role-based access.

> **For API integration details** → see [`docs/api-guide.md`](docs/api-guide.md)
> **For contributors and maintainers** → see [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) and [`docs/development.md`](docs/development.md)

---

## Getting started

The only prerequisite is **Docker** and **Docker Compose**.

```bash
# 1. Copy the environment file and fill in your secrets
cp .env.example .env

# 2. Start the API
docker compose up --build
```

The API will be available at `http://localhost:8080`.

Interactive API documentation (Swagger UI) is available at:
`http://localhost:8080/swagger-ui.html`

---

## API at a glance

All endpoints are under `/api/v1/`. Requests that require authentication must include a `Bearer` token in the `Authorization` header.

### Authentication

| Method | Endpoint | Description | Auth required |
|--------|----------|-------------|---------------|
| `POST` | `/api/v1/auth/register` | Create a new account | No |
| `POST` | `/api/v1/auth/login` | Obtain a JWT token | No |

### Content schemas (entity definitions)

| Method | Endpoint | Description | Auth required |
|--------|----------|-------------|---------------|
| `GET` | `/api/v1/dynamic/entities` | List all entity types | Yes |
| `GET` | `/api/v1/dynamic/entities/{id}` | Get one entity type | Yes |
| `POST` | `/api/v1/dynamic/entities` | Create an entity type | Yes — ADMIN |
| `POST` | `/api/v1/dynamic/entities/{id}/attributes` | Add a field to an entity type | Yes — ADMIN |

### Content records

| Method | Endpoint | Description | Auth required |
|--------|----------|-------------|---------------|
| `GET` | `/api/v1/dynamic/records/{entityId}` | List all records of a type | Yes |
| `GET` | `/api/v1/dynamic/records/{entityId}/{id}` | Get a single record | Yes |
| `POST` | `/api/v1/dynamic/records/{entityId}` | Create a record | Yes — ADMIN |

---

## Roles

| Role | What it can do |
|------|----------------|
| `USER` | Read entities and records |
| `ADMIN` | Everything a USER can do, plus create entities, add attributes, and create records |

See [`docs/api-guide.md`](docs/api-guide.md) for request/response examples and authentication details.
