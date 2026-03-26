# Vampire Database

## Main Commands

The repository now uses Docker Compose directly as the primary interface. No host Java, PowerShell, or `.cmd` wrappers are required for normal operations.

Requirements:

- Docker with `docker compose`

Development start:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml up -d --build --force-recreate
```

Production start:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml up -d --build
```

Production start without legacy seed import:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml -f docker-compose.prod.nolegacy.yml up -d --build
```

Check running services:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml ps
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml ps
```

Show logs:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml logs --tail=200
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml logs --tail=200 api
```

Stop stacks:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml down --remove-orphans
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down --remove-orphans
```

Development is intentionally destructive. `--force-recreate` recreates the temporary PostgreSQL container so the dev database starts clean.

## Environment Model

Development:

- uses [`docker-compose.dev.yml`](/C:/code/vampiredatabase/docker-compose.dev.yml)
- is destructive by design
- uses temporary PostgreSQL storage
- applies schema and baseline reference data
- does not import legacy people data
- can run at the same time as production

Production:

- uses [`docker-compose.prod.yml`](/C:/code/vampiredatabase/docker-compose.prod.yml)
- can optionally use [`docker-compose.prod.nolegacy.yml`](/C:/code/vampiredatabase/docker-compose.prod.nolegacy.yml) to suppress legacy import
- keeps PostgreSQL data in a named Docker volume
- writes database dumps into `./backups/`
- bootstraps Let's Encrypt automatically inside the containers
- keeps cert renewal running in the `certbot` container

## Server Migration

Use a PostgreSQL dump for server migration. Do not treat the production seed import as a backup mechanism.

### 1. Prepare the New Server

Create or update `.env` on the new server before first start. At minimum, verify:

```dotenv
DOMAIN=your-new-domain.example
LETSENCRYPT_EMAIL=admin@example.com
```

If the deployment config grows later, review any other production-facing values in `.env` at the same time.

### 2. Freeze Writes on the Old Server

Stop the write-capable services but keep PostgreSQL running long enough to take the final dump:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml stop web api
```

### 3. Create a Production Dump on the Old Server

The production database container mounts `./backups` into `/backups`, so dumps can be written directly into the repository:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec db pg_dump -U vampire -d vampiredatabase -Fc -f /backups/vampiredatabase-prod.dump
```

### 4. Transfer the Dump to the New Server

Copy the dump to the new host:

```text
scp backups/vampiredatabase-prod.dump user@new-server:/home/user/vampiredatabase/backups/
```

### 5. Restore on the New Server

Start production without legacy seed import:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml -f docker-compose.prod.nolegacy.yml up -d --build
```

Clear the target schema:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec db psql -U vampire -d vampiredatabase -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
```

Restore the dump:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec db pg_restore -U vampire -d vampiredatabase --clean --if-exists /backups/vampiredatabase-prod.dump
```

Restart the API after restore:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml restart api
```

### 6. Verify Before Switching Traffic

Check the containers:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml ps
```

Check API logs:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml logs --tail=200 api
```

Then verify:

- login works
- key pages load through the frontend
- expected production records are present
- admin/history data is still available

### Notes

- Keep PostgreSQL major versions compatible across old and new servers when possible.
- For a migrated production database, use `docker-compose.prod.nolegacy.yml`; the legacy seed import is for bootstrap/import scenarios, not for restoring a real production snapshot.
- Do not run `down -v` on production during migration unless you intentionally want to delete the database volume.

## Destructive Reset

Destroy development stack and data:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml down -v --remove-orphans
```

Destroy production stack and data:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down -v --remove-orphans
```

Use those only when you want to wipe the database volume.

## Repository Layout

Important paths:

- `frontend/` static frontend pages, scripts, styles, assets
- `docker/` nginx and API container files
- `scripts/` support scripts and generators
- `openapi/openapi.yaml` editable API contract source
- `src/main/java/` handwritten Quarkus application code
- `src/main/resources/application.properties` runtime configuration
- `src/main/resources/db/migration/schema/` normal Flyway schema and baseline data migrations
- `src/main/resources/db/migration/seed/` production-only legacy import migration
- `generated-sources/jooq/` generated jOOQ sources
- `generated-sources/openapi/` generated OpenAPI server sources
- `src/test/java/` tests

## Migrations

Flyway schema migrations run automatically on API startup.

There are two migration tracks:

- `db/migration/schema`
  - used by both dev and prod
  - contains schema plus baseline reference/site data
- `db/migration/seed`
  - used only for production legacy import
  - enabled only when production is started without the `docker-compose.prod.nolegacy.yml` override

Development should stay empty apart from baseline data.
Production is the only environment that should import the legacy dataset.

## Generation

jOOQ generation:

```text
./mvnw -Pjooq-codegen generate-sources
```

On Windows:

```text
mvnw.cmd -Pjooq-codegen generate-sources
```

OpenAPI-generated server sources are produced during the Maven build from:

```text
openapi/openapi.yaml
```

## Testing

Run tests:

```text
./mvnw test
```

On Windows:

```text
mvnw.cmd test
```

## Notes

- Refresh tokens are stored in an `HttpOnly` cookie.
- Backend authorization remains authoritative.

## Pending Work

- Search layout/template editing still needs admin-managed defaults beyond personal saved layouts.
- `current_ind` still needs to become an explicit current/former toggle in editing and display.
- Admin pages still need cleaner user/person permission assignment workflows where needed.
- Admin person history is currently broken and needs to work before the rollback workflow can be improved.
- Boon history should be polished further if the current first pass needs UX improvement.
- Workbench should be rebuilt to behave more like the mobile-friendly search editor instead of using large multi-select forms.
