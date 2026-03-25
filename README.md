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

- Add badge support to index tags, including badge filenames in `frontend/badges/`, person-page badge display based on visible direct/inherent index-tag matches, and search output by badge category.
- Boons should be sortable by fulfilled state, boon size/type, and granted date.
- Search layout/template editing still needs admin-managed defaults beyond personal saved layouts.
- `current_ind` still needs to become an explicit current/former toggle in editing and display.
- Admin pages still need cleaner user/person permission assignment workflows where needed.
- Admin person history is currently broken and needs to work before the rollback workflow can be improved.
- Boon history should be polished further if the current first pass needs UX improvement.
- Workbench should be rebuilt to behave more like the mobile-friendly search editor instead of using large multi-select forms.
- Dragging for the show-fields and order controls is still broken.
