# Vampire Database

## Main Commands

Normal development start:

```powershell
.\run-dev.cmd
```

Normal production start:

```powershell
.\run-prod.cmd
```

Clean reboot of production without destroying the database:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down --remove-orphans
.\run-prod.cmd
```

Clean reboot of development:

```powershell
.\run-dev.cmd
```

`run-dev.cmd` is intentionally destructive and recreates the dev database every time.

## Environment Model

Development:

- uses [`docker-compose.dev.yml`](/C:/Users/Laptop/OneDrive/code/vampiredatabase/docker-compose.dev.yml)
- is destructive by design
- uses temporary PostgreSQL storage
- applies schema and baseline reference data
- does not import legacy people data
- can run at the same time as production

Production:

- uses [`docker-compose.prod.yml`](/C:/Users/Laptop/OneDrive/code/vampiredatabase/docker-compose.prod.yml)
- keeps PostgreSQL data in a named Docker volume
- imports legacy data on startup by default
- bootstraps Let's Encrypt automatically on first run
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

Take the old server out of service before the final dump so the restored database matches the last live state.

For example, stop the public stack after notifying users:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down --remove-orphans
```

### 3. Create a Production Dump on the Old Server

Create a custom-format dump from the production PostgreSQL container:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec db `
  pg_dump -U vampire -d vampiredatabase -Fc -f /tmp/vampiredatabase-prod.dump
```

Copy the dump out of the container into the repository directory:

```powershell
docker cp vampiredatabase-prod-db-1:/tmp/vampiredatabase-prod.dump .\vampiredatabase-prod.dump
```

If your container name differs, confirm it first:

```powershell
docker ps --format "{{.Names}}"
```

### 4. Transfer the Dump to the New Server

From your local machine or from the old server, copy the dump to the new host:

```powershell
scp .\vampiredatabase-prod.dump user@new-server:/home/user/vampiredatabase/
```

### 5. Start the New Server Without Legacy Seed Import

On the new server, start the stack once without the production legacy import. This allows PostgreSQL and certificates to initialize without overwriting the restored data with the legacy seed migration:

```powershell
.\scripts\start-prod.ps1 -WithoutLegacy
```

### 6. Restore the Dump Into the New Server Database

Copy the dump into the new PostgreSQL container:

```powershell
docker cp .\vampiredatabase-prod.dump vampiredatabase-prod-db-1:/tmp/vampiredatabase-prod.dump
```

Clear the new server database before restore:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec db `
  psql -U vampire -d vampiredatabase -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
```

Restore the dump:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec db `
  pg_restore -U vampire -d vampiredatabase --clean --if-exists /tmp/vampiredatabase-prod.dump
```

### 7. Restart the Application

Restart the production stack without legacy import:

```powershell
.\scripts\start-prod.ps1 -WithoutLegacy
```

### 8. Verify Before Switching Traffic

Check the containers:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml ps
```

Check API logs:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml logs api --tail=200
```

Then verify:

- login works
- key pages load through the frontend
- expected production records are present
- admin/history data is still available

### Notes

- Keep PostgreSQL major versions compatible across old and new servers when possible.
- For a migrated production database, use `-WithoutLegacy`; the legacy seed import is for bootstrap/import scenarios, not for restoring a real production snapshot.
- Do not run destructive `down -v` commands on production during migration unless you intentionally want to delete the database volume.

## Destructive Reset

Destroy development stack and data:

```powershell
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml down -v --remove-orphans
```

Destroy production stack and data:

```powershell
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down -v --remove-orphans
```

Use those only when you want to wipe the database volume.

## Repository Layout

Important paths:

- `frontend/` static frontend pages, scripts, styles, assets
- `docker/` nginx and API container files
- `scripts/` Windows entry points and support scripts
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
  - enabled by the prod startup path

Development should stay empty apart from baseline data.
Production is the only environment that should import the legacy dataset.

## Generation

jOOQ generation:

```powershell
.\mvnw.cmd -Pjooq-codegen generate-sources
```

OpenAPI-generated server sources are produced during the Maven build from:

```text
openapi/openapi.yaml
```

## Testing

Run tests:

```powershell
.\mvnw.cmd test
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
