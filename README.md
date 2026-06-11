# MonoFlexia

A headless CMS with a modular monolith backend (Spring Boot) and a web management UI (Next.js). Define content schemas at runtime, manage records through a REST API, and administer everything from the browser.

## What's included

| Service | Technology | Port |
|---------|-----------|------|
| API (backend) | Java 21 · Spring Boot 3.3 · PostgreSQL 16 | `8080` |
| Admin UI (frontend) | Next.js 14 · Material UI v6 · TypeScript | `3000` |
| Database | PostgreSQL 16 | internal |

## Quick start — Docker

The only prerequisite is **Docker** and **Docker Compose**.

```bash
# 1. Copy the environment file and fill in required secrets
cp .env.example .env

# 2. Set your RSA JWT keys (required — see .env.example for instructions)
export JWT_PRIVATE_KEY_PEM=$(base64 -w0 backend/src/main/resources/keys/private-dev.pem)
export JWT_PUBLIC_KEY_PEM=$(base64 -w0 backend/src/main/resources/keys/public-dev.pem)
#echo "JWT_PRIVATE_KEY_PEM=${JWT_PRIVATE_KEY_PEM}" >> .env
#echo "JWT_PUBLIC_KEY_PEM=${JWT_PUBLIC_KEY_PEM}" >> .env

# 3. Start everything
docker compose up --build
```

| URL | What |
|-----|------|
| `http://localhost:3000` | Admin UI |
| `http://localhost:8080/swagger-ui.html` | API docs (dev only) |
| `http://localhost:8080/actuator/health` | Health check |

## Documentation

| Document | Audience | Contents |
|----------|----------|---------|
| [`docs/api-guide.md`](docs/api-guide.md) | Integrators · API consumers | Endpoint reference, auth, request/response examples |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Developers | Architecture decisions, module structure, data model |
| [`docs/development.md`](docs/development.md) | Developers | Local setup, running tests, adding features |

## Project structure

```
cmsJavaMonolito/
├── backend/      Java 21 · Spring Boot API
├── frontend/     Next.js 14 · Admin UI
├── docs/         Project-level documentation
└── docker-compose.yml
```

## Roles

| Role | Permissions |
|------|-------------|
| `USER` | Read entities and records |
| `ADMIN` | Everything + create entities, add attributes, create records |

New accounts receive the `USER` role. `ADMIN` must be granted explicitly.

## License

MonoFlexia is copyright (c) 2024 Roberto Pino de la Luz and licensed under the
**Business Source License 1.1** until the Change Date (2029-06-10), after which
it becomes Apache 2.0.

See [LICENSE](LICENSE) for full details.