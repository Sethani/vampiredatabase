# Vampire Database

## Environment Model

Development:

- uses [`docker-compose.dev.yml`](/C:/code/vampiredatabase/docker-compose.dev.yml)
- is destructive by design
- uses temporary PostgreSQL storage
- applies schema and baseline reference data
- applies a dev-only fake data seed with a configurable number of people, linked tags, boons, and events
- does not import legacy people data
- can run at the same time as production

Production:

- uses [`docker-compose.prod.yml`](/C:/code/vampiredatabase/docker-compose.prod.yml)
- can optionally use [`docker-compose.prod.nolegacy.yml`](/C:/code/vampiredatabase/docker-compose.prod.nolegacy.yml) to suppress legacy import
- keeps PostgreSQL data in a named Docker volume
- writes database dumps into `./backups/`
- runs automated PostgreSQL backups in a dedicated `backup` service
- bootstraps Let's Encrypt automatically inside the containers
- keeps cert renewal running in the `certbot` container

## Repository Layout

Important paths:

- `frontend/` static frontend pages, scripts, styles, assets
- `docker/` nginx and API container files
- `scripts/` support scripts and generators
- `openapi/openapi.yaml` editable API contract source
- `src/main/java/` handwritten Quarkus application code
- `src/main/resources/application.properties` runtime configuration
- `src/main/resources/db/migration/schema/` normal Flyway schema and baseline reference/site data migrations
- `src/main/resources/db/migration/dev-seed/` development-only fake data seed migrations
- `src/main/resources/db/migration/seed/` production-only legacy import migration
- `generated-sources/jooq/` generated jOOQ sources
- `generated-sources/openapi/` generated OpenAPI server sources
- `src/test/java/` tests
- `backups/` local dump directory used by the production PostgreSQL container

## Migration Tracks

Flyway schema migrations run automatically on API startup.

- `db/migration/schema`
  - used by both dev and prod
  - contains schema plus baseline reference/site data
- `db/migration/dev-seed`
  - used only for development fake data
  - enabled by `APP_FLYWAY_DEV_SEED_MIGRATE_AT_START`
  - person count controlled by `APP_FLYWAY_DEV_SEED_PERSON_COUNT` and defaults to `40`
  - boon count controlled by `APP_FLYWAY_DEV_SEED_BOON_COUNT` and defaults to `14`
  - event count controlled by `APP_FLYWAY_DEV_SEED_EVENT_COUNT` and defaults to `16`
- `db/migration/seed`
  - used only for production legacy import
  - enabled only when production is started without the `docker-compose.prod.nolegacy.yml` override

Development rebuilds include the fake people seed on top of baseline data.
Production is the only environment that should import the legacy dataset.

## Protocol: Start Dev

Start or rebuild development:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml up -d --build --force-recreate
```

After startup:

- frontend is available at `http://localhost:8085`
- the PostgreSQL container listens on `localhost:5433` on the host
- inside the container network, PostgreSQL is still on `db:5432`
- the dev database is recreated on each forced rebuild
- fake seeded people default to `40`
- fake seeded boons default to `14`
- fake seeded events default to `16`
- all three can be overridden from `.env` or the shell
- if `DEV_SEEDED_USER` and `DEV_SEEDED_PASSWORD` are set, the dev seed also creates or updates that login and grants it `Admin`
- `DEV_SEEDED_EMAIL` is optional and is stored on that seeded user when provided
- because the dev seed runs only during destructive rebuilds, changing counts requires a fresh rebuild, not just an API restart

Example `.env` overrides:

```dotenv
APP_FLYWAY_DEV_SEED_PERSON_COUNT=120
APP_FLYWAY_DEV_SEED_BOON_COUNT=60
APP_FLYWAY_DEV_SEED_EVENT_COUNT=40
DEV_SEEDED_USER=DevAdmin
DEV_SEEDED_PASSWORD=ChangeMe123!
DEV_SEEDED_EMAIL=admin@example.com
```

How the seeded dev login works:

- `docker-compose.dev.yml` passes `DEV_SEEDED_USER`, `DEV_SEEDED_PASSWORD`, and `DEV_SEEDED_EMAIL` into the API container
- on startup, the dev-seed Flyway runner hashes the plaintext password and injects the values as migration placeholders
- the dev-only seed migration inserts that user into `users`, or updates it if the username already exists
- the same migration grants the seeded user the `Admin` permission
- because this happens inside the destructive dev seed, changing these values takes effect on the next forced dev rebuild

Shell override example:

```text
$env:APP_FLYWAY_DEV_SEED_PERSON_COUNT=120
$env:APP_FLYWAY_DEV_SEED_BOON_COUNT=60
$env:APP_FLYWAY_DEV_SEED_EVENT_COUNT=40
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml up -d --build --force-recreate
```

Useful follow-up checks:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml ps
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml logs --tail=200
```

## Protocol: Start Prod

Stop the existing production stack without deleting data:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down --remove-orphans
```

Start production:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml up -d --build
```

After startup:

- the site should be reachable on the domain defined by `DOMAIN` in `.env`
- nginx serves on ports `80` and `443`
- certbot keeps trying initial issuance until a certificate exists, then switches to renewals

If you need production without legacy import:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml -f docker-compose.prod.nolegacy.yml up -d --build
```

Useful follow-up checks:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml ps
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml logs --tail=200 api
```

## Protocol: Automated Prod Backups

Production includes a dedicated `backup` service in [`docker-compose.prod.yml`](/C:/code/vampiredatabase/docker-compose.prod.yml). It runs cron inside its own container and writes dumps into the existing `./backups/` host mount.

Behavior:

- runs `pg_dump` from the `backup` container against `db:5432`
- writes to `./backups/` through the existing `/backups` volume mount
- creates a temporary `.in-progress.dump` first
- promotes the dump to a timestamped `.dump` only after `pg_dump` succeeds
- keeps the newest 2 successful dumps by default and deletes older ones afterwards

It starts together with production:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml up -d --build
```

Useful backup-specific environment variables for `.env`:

- `BACKUP_CRON=15 3 * * 0` weekly schedule in cron format
- `BACKUP_RETENTION_COUNT=2` number of successful dumps to keep

To trigger an immediate manual backup from the host:

```text
sh scripts/backup-prod.sh
```

That helper script simply calls the backup container directly.

To trigger it without the helper script:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec -T backup /opt/vampiredatabase/backup/run-backup.sh
```

To inspect the cron container:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml logs --tail=200 backup
```

After first deploy, trigger one manual backup and confirm fresh dumps appear in `backups/`.

## Protocol: Server Migration

Use a PostgreSQL dump for server migration. Do not treat the production seed import as a backup mechanism.

### 1. Prepare the New Server

Create or update `.env` on the new server before first start. At minimum, verify:

```dotenv
DOMAIN=your-new-domain.example
LETSENCRYPT_EMAIL=admin@example.com
```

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

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml ps
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml logs --tail=200 api
```

Then verify:

- login works
- key pages load through the frontend
- expected production records are present
- admin/history data is still available

## Commands: Generation And Testing

jOOQ generation on Unix-like systems:

```text
./mvnw -Pjooq-codegen generate-sources
```

jOOQ generation on Windows:

```text
mvnw.cmd -Pjooq-codegen generate-sources
```

Run tests on Unix-like systems:

```text
./mvnw test
```

Run tests on Windows:

```text
mvnw.cmd test
```

OpenAPI-generated server sources are produced during the Maven build from:

```text
openapi/openapi.yaml
```

## Protocol: Destructive Resets

Destroy development stack and data:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml down -v --remove-orphans
```

Destroy production stack and data:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml down -v --remove-orphans
```

Use those only when you intentionally want to wipe the database volume.

## Commands In Depth

- `up -d --build` rebuilds images when needed and starts containers in the background.
- `--force-recreate` is what makes dev reliably destructive even though the database uses `tmpfs`.
- `down --remove-orphans` stops the stack cleanly without deleting named volumes.
- `down -v --remove-orphans` also deletes named volumes, which is why it is destructive in production.
- `docker-compose.prod.nolegacy.yml` exists only to disable the production legacy import during restore or special bootstrap cases.
- In dev, host PostgreSQL access is on `localhost:5433`, not `5432`, because `5432` remains the container-side port.
- The production PostgreSQL service is not published to the host by compose; normal access is through the container network or `docker compose exec`.

## Notes

- Refresh tokens are stored in an `HttpOnly` cookie.
- Backend authorization remains authoritative.
- Keep PostgreSQL major versions compatible across old and new servers when possible.
- For a migrated production database, use `docker-compose.prod.nolegacy.yml`; the legacy seed import is for bootstrap/import scenarios, not for restoring a real production snapshot.

## Pending Work

- `current_ind` still needs to become an explicit current/former toggle in editing and display.
- Admin pages still need cleaner user/person permission assignment workflows where needed.
- Boon history should be polished further if the current first pass needs UX improvement.

## Likely Stale TODOs

These older TODOs appear to be implemented already and should be treated as verification items rather than open work:

- Admin-managed home-page layouts now appear to support general-use layouts plus shared and personal defaults.
- Admin person history and rollback now have a dedicated page and frontend flow, so the old “currently broken” note looks stale.
- Workbench is no longer a live frontend page, so the old “rebuild workbench” note is stale unless a replacement page is planned.
