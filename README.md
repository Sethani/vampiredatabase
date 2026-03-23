# Vampire Database Scaffold

Three-service dev scaffold for a static frontend, a Quarkus API, and PostgreSQL.

## Stack

- `web`: nginx serving `frontend/` and reverse proxying `/api`, `/q/swagger-ui`, and `/q/openapi`
- `api`: Quarkus + Maven + Java 25
- `db`: PostgreSQL with a persistent Docker volume

The backend is prepared for Flyway-driven schema evolution, jOOQ code generation, JWT access tokens, refresh-token rotation, and hand-edited OpenAPI.

Current generation split:

- Flyway migrations define the executable database schema
- jOOQ is configured to generate database-side Java classes from PostgreSQL when you run the codegen profile
- OpenAPI Generator now produces API-side Java interfaces and request/response models from `openapi/openapi.yaml`
- Handwritten backend code sits in the middle for auth, queries, authorization, and mapping
- Generated code is kept separate from handwritten code under `generated-sources/`

## Project Layout

```text
frontend/                  Static HTML/CSS/JavaScript
docker/
  api/Dockerfile           API container build
  nginx/default.conf       nginx reverse-proxy config
openapi/openapi.yaml       Starter hand-edited OpenAPI spec
generated-sources/
  openapi/                Generated API interfaces and models
  jooq/                   Generated jOOQ database classes
src/main/java/             Quarkus application code
  nl/sol/vampiredatabase/api/         Handwritten API implementations and exception mapping
  nl/sol/vampiredatabase/api/mapper/  Handwritten mapping to generated API models
  nl/sol/vampiredatabase/auth/        Handwritten auth/domain/repository/service code
src/main/resources/
  application.properties
  db/migration/            Flyway migrations
  keys/                    Dev JWT signing keys
src/test/java/             Quarkus + Testcontainers starter tests
docker-compose.yml
pom.xml
```

## Run With Docker Compose

```bash
docker compose up --build
```

Use:

- Frontend: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/q/swagger-ui`
- OpenAPI: `http://localhost:8080/q/openapi`

## One-Command Full Stack Runs

Windows entry points are available at the repo root:

```powershell
.\run-full.cmd
```

Runs the full Docker stack with:

- nginx frontend
- Quarkus API
- PostgreSQL
- schema migration
- seed migration

and resets the Docker database volume first so the seeded state is deterministic.

```powershell
.\run-full-no-seed.cmd
```

Runs the same full Docker stack, but with seed migration disabled. It also resets the Docker
database volume first so you get a clean unseeded database.

## Backend Dev Mode

Start PostgreSQL:

```bash
docker compose up db
```

Run the API locally:

```bash
./mvnw quarkus:dev
```

## Flyway

Flyway runs automatically on API startup.

Starter migration `V1__create_auth_schema.sql` creates only:

- `users`
- `roles`
- `permissions`
- `user_roles`
- `role_permissions`
- `refresh_tokens`

No seed data is included.

## jOOQ Code Generation

The jOOQ plugin is wired but generation is manual:

```bash
export JOOQ_DB_URL=jdbc:postgresql://localhost:5432/vampiredatabase
export JOOQ_DB_USERNAME=vampire
export JOOQ_DB_PASSWORD=vampire
./mvnw -Pjooq-codegen generate-sources
```

Generated sources go to `generated-sources/jooq`.

The repository layer remains handwritten, but it is now written against generated jOOQ table classes rather than string-based table names.

## OpenAPI Code Generation

OpenAPI Generator runs during the Maven build and generates:

- API interfaces in `generated-sources/openapi/src/main/java/nl/sol/vampiredatabase/generated/api`
- API request/response models in `generated-sources/openapi/src/main/java/nl/sol/vampiredatabase/generated/model`

The handwritten implementations now live under `src/main/java/nl/sol/vampiredatabase/api`, and the mapping layer lives under `src/main/java/nl/sol/vampiredatabase/api/mapper`.

## Java Formatting

Handwritten Java is formatted with Spotless using Google Java Format.

Format sources locally:

```bash
./mvnw spotless:apply
```

Check formatting explicitly:

```bash
./mvnw spotless:check
```

Formatting is also verified automatically during `verify`, so `./mvnw verify` and builds that reach the verify phase will fail if handwritten Java is not formatted.

## Testing

```bash
./mvnw test
```

Included starters:

- JUnit 5
- REST Assured
- Testcontainers PostgreSQL integration wiring

## Auth Notes

- Access tokens are returned in JSON for `Authorization: Bearer`
- Refresh tokens are stored in an `HttpOnly` cookie
- Cookie `Secure` defaults to `false` for local HTTP and should be `true` behind TLS
- `/api/me` returns roles, permissions, and clearance level for frontend UX decisions
- Backend authorization remains authoritative

## OpenAPI

The editable source spec lives at `openapi/openapi.yaml`. Maven copies it into the Quarkus classpath during the build so Swagger UI and `/q/openapi` serve the starter contract.
