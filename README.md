# restful-webservice — Social REST API

A production-style REST API for users, posts, comments, likes, follows, a home feed, bookmarks, and notifications.
Version 2.x is a full upgrade of the 2018 Spring Boot 2.1 learning project.

## Technology

| Item | Version / tool |
|------|----------------|
| Java | 21 (virtual threads on) |
| Framework | Spring Boot 4.1, Spring Framework 7, Spring Security 7 |
| Persistence | Spring Data JPA (Hibernate 7), Flyway migrations, H2 (dev) or PostgreSQL |
| Security | Stateless JWT (JSON Web Token), HS256, Spring's own Nimbus resource server |
| API docs | OpenAPI 3 with springdoc 3.2 (Swagger UI) |
| Ops | Actuator health probes, metrics, optional ECS JSON logs, Docker, GitHub Actions CI |

## Features

- **Auth**: register, sign in, get a bearer token. Passwords are hashed with BCrypt.
- **Roles**: `USER` and `ADMIN`. Only the owner or an admin can change or delete a resource.
- **Users**: paged list, search by name, profile update (PATCH), password change, soft delete, admin role change.
- **Posts**: create, update, delete, tags, paged search by text, author, and tag, sort by any field (for example `sort=likeCount,desc`).
- **Comments**: add, list (paged), delete (comment author, post owner, or admin).
- **Likes**: idempotent like and unlike, with a unique constraint and a like counter.
- **Follows and home feed**: follow and unfollow (idempotent), follower and following lists, follow stats, and a home feed of followed authors with cursor (keyset) paging that does not skip or repeat posts.
- **Bookmarks**: save and unsave posts (idempotent), list your saved posts.
- **Notifications**: you get a notification when someone likes or comments on your post, or follows you. Unread count and "mark all read".
- **Safe retries**: send an `Idempotency-Key` header on any POST. A retry with the same key and body replays the first response (`Idempotent-Replayed: true`). The same key with a different body returns 422. This follows the IETF Idempotency-Key draft.
- **Errors**: every error is RFC 9457 `application/problem+json`. Validation errors list each bad field.
- **HATEOAS**: single resources include `self`, `author`, `comments`, and `posts` links.
- **Performance**: ETag and `If-None-Match` (304 responses), gzip, page size limit (100), no open-session-in-view.
- **Protection**: per-IP rate limit with `X-RateLimit-*` headers and 429 responses, security headers (CSP, Referrer-Policy, frame options), optimistic locking (409 on conflicting updates).
- **Auditing**: `createdAt`, `updatedAt`, and `version` on every entity.
- **Events**: post, like, and comment actions publish domain events for future notifications or webhooks.
- **i18n**: `Accept-Language` support for English, French, Japanese, and Hindi.
- **Learning demos** (kept from v1): hello endpoints, sparse-field filtering (`?fields=`), and four API versioning styles (URI, parameter, header, media type).

## Run locally

1. Install Java 21.
2. Start the API:
   ```bash
   ./mvnw spring-boot:run
   ```
3. Open Swagger UI: <http://localhost:8080/swagger-ui.html>

The dev profile uses an in-memory H2 database and loads demo data:

| Email | Password | Role |
|-------|----------|------|
| `admin@example.com` | value of `ADMIN_PASSWORD` (dev default `admin12345`) | ADMIN |
| `ab@example.com` | `password123` | USER |
| `cd@example.com` | `password123` | USER |

## Get a token and call the API

1. Get a token:
   ```bash
   curl -s -X POST localhost:8080/api/v1/auth/token \
     -H 'Content-Type: application/json' \
     -d '{"email":"ab@example.com","password":"password123"}'
   ```
2. Copy `accessToken` from the response.
3. Create a post:
   ```bash
   curl -X POST localhost:8080/api/v1/posts \
     -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"title":"Hi","content":"First post","tags":["java"]}'
   ```

## Main endpoints

| Method | Path | Access |
|--------|------|--------|
| POST | `/api/v1/auth/register` | Public |
| POST | `/api/v1/auth/token` | Public |
| GET | `/api/v1/users?q=&page=&size=&sort=` | Public |
| GET | `/api/v1/users/{id}`, `/api/v1/users/me` | Public / signed in |
| PATCH, DELETE | `/api/v1/users/{id}` | Self or admin |
| PUT | `/api/v1/users/me/password` | Signed in |
| PUT | `/api/v1/users/{id}/role?role=ADMIN` | Admin |
| GET | `/api/v1/posts?q=&authorId=&tag=` | Public |
| POST | `/api/v1/posts` | Signed in |
| PUT, DELETE | `/api/v1/posts/{id}` | Owner or admin |
| PUT, DELETE | `/api/v1/posts/{id}/like` | Signed in |
| GET, POST | `/api/v1/posts/{id}/comments` | Public / signed in |
| DELETE | `/api/v1/posts/{id}/comments/{commentId}` | Comment author, post owner, or admin |
| PUT, DELETE | `/api/v1/users/{id}/follow` | Signed in |
| GET | `/api/v1/users/{id}/followers`, `/following`, `/follow-stats` | Public |
| GET | `/api/v1/feed?cursor=&size=` | Signed in |
| PUT, DELETE | `/api/v1/posts/{id}/bookmark` | Signed in |
| GET | `/api/v1/me/bookmarks`, `/api/v1/me/notifications` | Signed in |
| POST | `/api/v1/me/notifications/read-all` | Signed in |
| GET | `/actuator/health` | Public |
| GET | `/actuator/metrics`, `/actuator/prometheus` | Admin |

## Configuration

Set these environment variables in every real environment. Do not commit real values.

| Variable | Purpose |
|----------|---------|
| `JWT_SECRET` | JWT signing key. Minimum 32 characters. |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Database connection (PostgreSQL in production). |
| `ADMIN_PASSWORD` | Password of the seeded admin user. |
| `SEED_DATA` | `false` to stop demo data loading. |
| `RATE_LIMIT` | Requests per minute per IP (default 120). |
| `LOG_FORMAT` | `ecs` for JSON logs (Elastic Common Schema). |

## Run with Docker and PostgreSQL

1. Make a `.env` file next to `compose.yaml` with `DB_PASSWORD`, `JWT_SECRET`, and `ADMIN_PASSWORD`.
2. Start the stack:
   ```bash
   docker compose up --build
   ```

## Test

```bash
./mvnw verify
```

To run the same tests on PostgreSQL (verified on PostgreSQL 16):

```bash
DB_URL=jdbc:postgresql://localhost:5432/social DB_USER=social DB_PASSWORD=... ./mvnw verify
```

The 13 integration tests cover auth, validation errors, ownership rules, likes, comments, ETags, admin-only endpoints, the OpenAPI document, follows and the cursor feed, bookmarks and notification clean-up, and Idempotency-Key replay and mismatch.

## Changes from v1

- Spring Boot 2.1 snapshot → 4.1. `javax.*` → `jakarta.*`. Java 8 → 21.
- springfox (no longer maintained) → springdoc-openapi.
- The in-memory `UserDaoService` and `/jpa/users` endpoints → one database-backed `/api/v1` API with DTO records.
- Old `WebSecurityConfigurerAdapter` (removed in Spring Security 6) → `SecurityFilterChain` with JWT.
- `data.sql` → versioned Flyway migrations.
- JUnit 4 → JUnit 5 integration tests.

## Next steps

- Built-in API versioning of Spring Framework 7 (`ApiVersionConfigurer`) with deprecation headers.
- Refresh tokens with rotation and reuse detection.
- PostgreSQL full-text search (`tsvector` + GIN index) in place of `LIKE`.
- Shared stores (Redis or a table) for rate limits and idempotency keys when you run more than one instance.
- Testcontainers tests against PostgreSQL.

## License

[MIT](LICENSE) © 2026 Aditya Tripathi
