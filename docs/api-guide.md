# MonoFlexia — API Guide

This guide covers everything you need to integrate with the MonoFlexia API: authentication, content schema management, and record operations. No knowledge of the internal implementation is required.

---

## Base URL

```
http://localhost:8080/api/v1
```

All examples below assume this base URL.

---

## Authentication

MonoFlexia uses **JWT Bearer tokens**. Obtain a token by registering or logging in, then include it in every subsequent request.

### Registration and email verification flow

New accounts require email verification before they can log in.

**Step 1 — Register**

```http
POST /auth/register
Content-Type: application/json

{
  "username": "alice",
  "email": "alice@example.com",
  "password": "S3cur3P@ss!"
}
```

**Response `201 Created`**

```json
{
  "message": "Registration successful. Please check your email to verify your account."
}
```

No access token is issued yet. A verification email is sent to the address provided.

**Step 2 — Verify your email**

Click the link in the email, or call the endpoint directly with the token from the link:

```http
GET /auth/verify?token=<verification-token>
```

**Response `200 OK`**

```json
{
  "message": "Email verified successfully. You can now log in."
}
```

If the token is missing, expired, or malformed you will receive `400 Bad Request`.

**Step 3 — Login**

```http
POST /auth/login
Content-Type: application/json

{
  "email": "alice@example.com",
  "password": "S3cur3P@ss!"
}
```

**Response `200 OK`**

```json
{
  "token": "eyJhbGciOiJSUzI1NiJ9...",
  "tokenType": "Bearer",
  "userId": "a1b2c3d4-...",
  "username": "alice",
  "email": "alice@example.com",
  "roles": ["USER"]
}
```

Attempting to log in before verifying your email returns `403 Forbidden`.

### Using the token

Include the token in the `Authorization` header for all protected endpoints:

```http
Authorization: Bearer eyJhbGciOiJSUzI1NiJ9...
```

Tokens are valid for **24 hours**. After expiry, log in again to obtain a new one.

---

## Content schemas (entity definitions)

An **entity** is a content type — like "Article", "Product", or "Author". Each entity has a name and a list of typed attributes (fields).

### Create an entity

Requires: **ADMIN**

```http
POST /dynamic/entities
Authorization: Bearer <token>
Content-Type: application/json

{
  "name": "Article",
  "description": "Blog article content type"
}
```

**Response `201 Created`**

```json
{
  "id": "e1e2e3e4-...",
  "name": "Article",
  "description": "Blog article content type",
  "attributes": [],
  "createdAt": "2026-06-08T10:00:00"
}
```

### Add an attribute to an entity

Requires: **ADMIN**

Supported `dataType` values: `STRING`, `NUMBER`, `BOOLEAN`, `DATE`.

```http
POST /dynamic/entities/e1e2e3e4-.../attributes
Authorization: Bearer <token>
Content-Type: application/json

{
  "attributeName": "title",
  "dataType": "STRING",
  "required": true
}
```

**Response `201 Created`**

```json
{
  "id": "f1f2f3f4-...",
  "attributeName": "title",
  "dataType": "STRING",
  "required": true
}
```

### List all entities

Requires: **USER or ADMIN**

```http
GET /dynamic/entities
Authorization: Bearer <token>
```

**Response `200 OK`**

```json
[
  {
    "id": "e1e2e3e4-...",
    "name": "Article",
    "description": "Blog article content type",
    "attributes": [
      { "id": "f1f2f3f4-...", "attributeName": "title", "dataType": "STRING", "required": true }
    ],
    "createdAt": "2026-06-08T10:00:00"
  }
]
```

### Get a single entity

```http
GET /dynamic/entities/{entityId}
Authorization: Bearer <token>
```

---

## Records

A **record** is a single content entry belonging to an entity type. Its fields are defined by the entity's attributes.

### Create a record

Requires: **ADMIN**

The `properties` object must include all fields marked as `required` on the entity. Field values must match the declared `dataType`.

```http
POST /dynamic/records/e1e2e3e4-...
Authorization: Bearer <token>
Content-Type: application/json

{
  "coreRecordId": null,
  "properties": {
    "title": "Hello, MonoFlexia",
    "publishedAt": "2026-06-08"
  }
}
```

**Response `201 Created`**

```json
{
  "id": "r1r2r3r4-...",
  "entityId": "e1e2e3e4-...",
  "properties": {
    "title": "Hello, MonoFlexia",
    "publishedAt": "2026-06-08"
  },
  "createdAt": "2026-06-08T10:05:00"
}
```

### List records for an entity

```http
GET /dynamic/records/{entityId}
Authorization: Bearer <token>
```

### Get a single record

```http
GET /dynamic/records/{entityId}/{recordId}
Authorization: Bearer <token>
```

---

## Field types and formats

| `dataType` | Expected JSON value | Example |
|------------|---------------------|---------|
| `STRING` | JSON string | `"Hello"` |
| `NUMBER` | JSON number | `42` or `3.14` |
| `BOOLEAN` | JSON boolean | `true` or `false` |
| `DATE` | ISO 8601 string (`YYYY-MM-DD`) | `"2026-06-08"` |

---

## Error responses

All errors follow this shape:

```json
{
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Required attribute 'title' is missing",
  "path": "/api/v1/dynamic/records/e1e2e3e4-..."
}
```

| HTTP status | When it occurs |
|-------------|----------------|
| `400` | Malformed request body, failed validation, or invalid/expired verification token |
| `401` | No token provided, or the token is invalid / expired |
| `403` | Valid token but insufficient role — or account not yet verified |
| `404` | The requested entity or record does not exist |
| `409` | A user with the same email or username already exists |
| `422` | A required field is missing or a value has the wrong type |
| `500` | Unexpected server error |

---

## Notes and limitations

- **Registration is open.** Any user who registers receives the `USER` role by default. The `ADMIN` role must be granted separately.
- **No pagination yet.** `GET` list endpoints return all records. For large datasets, filter on the client side until pagination is introduced.
- **Date format.** Always send dates as `YYYY-MM-DD` strings (ISO 8601). Other formats will be rejected.
- **Token expiry.** Tokens expire after 24 hours. There is no token refresh endpoint; re-authenticate with your credentials.
- **`coreRecordId`.** This optional field links a record to a core user record. Pass `null` if not applicable.
