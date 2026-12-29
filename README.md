# Vampire Database

## Current workflow

Production runs on the Debian VPS; [docs/vps-migration.md](docs/vps-migration.md) is the operational runbook. The Certbot/Windows production commands below are legacy/rollback material, not the current VPS procedure. Never run destructive production resets for bug reproduction.

Public database-backed availability monitoring has a separate [setup and activation runbook](docs/availability-monitoring.md). Source changes do not activate monitoring; the reviewed operational installation requires owner approval.

For GitHub bug investigation (#45), execution permissions, isolated synthetic accounts and browser regression tests, read [docs/bug-investigation.md](docs/bug-investigation.md). Start with `npm ci`, `npx playwright install chromium`, then `npm run browser:test`; use `npm run browser:up` for interactive investigation.

Offsite database backup (#41): [docs/offsite-backup.md](docs/offsite-backup.md) describes the laptop's hourly Tailscale pull, keeping one checksum-verified `latest.dump` in `OneDrive\Backups\VampireDatabase`.

Personal database administration (#42): [docs/database-access.md](docs/database-access.md) describes the scoped `sethani`/`veerybird` accounts, metadata-only audit trail, private credential handoff and safe application-password rotation.

PostgreSQL 18: [docs/postgres-upgrade.md](docs/postgres-upgrade.md) describes the rehearsed major upgrade, new storage volume, preserved credentials/auditing and rollback boundary. Dev/Test use PostgreSQL 18; production changes only through the explicitly authorized operator.

Production-data bug reproduction (#44): [docs/snapshot-testing.md](docs/snapshot-testing.md) describes a private local copy with original users/permissions, test-only passwords, separate signing keys and browser checks. Start with `npm run snapshot:up`, then `npm run snapshot:test`. Use `snapshot:refresh -- --from-baseline --revision working-tree` to check a fix against the same data.

## Local Java build

Use Java 25 and the Maven wrapper to select the pinned Maven 3.10.3 distribution.
Run `./mvnw -B -ntp -DskipITs=false verify` on Linux/macOS, or
`.\mvnw.cmd -B -ntp -DskipITs=false verify` in Windows PowerShell. Full tests
require a local Docker Engine for isolated PostgreSQL Testcontainers fixtures.

Install `unzip` before using the Unix wrapper with the pinned ZIP checksum.
Without it, the wrapper selects a different archive format and checksum validation
rejects that archive. Keep checksum validation enabled. Wrapper scripts have
explicit platform line endings, and the Unix launcher is executable in Git.
The wrapper does not replace system Maven or change the separately pinned Docker
build image.

## Environment Model

Development:

- uses [`docker-compose.dev.yml`](docker-compose.dev.yml)
- is destructive by design
- uses temporary PostgreSQL storage
- applies schema and baseline reference data
- applies a dev-only fake data seed with a configurable number of people, linked tags, boons, and events
- does not import legacy people data
- can run at the same time as production

Testing:

- uses [`docker-compose.test.yml`](docker-compose.test.yml)
- is destructive by design, just like development
- uses temporary PostgreSQL storage
- applies schema and baseline reference data
- applies the same fake data seed as development
- does not import legacy people data
- bootstraps users from the committed `sampleusers/test/` JSON files

Production:

- uses `docker-compose.tunnel.yml`, `docker-compose.tunnel-container.yml` and `docker-compose.vps.yml` via `scripts/compose-vps.sh`
- disables legacy import by default; the Certbot production files below are retained for rollback
- keeps PostgreSQL data in a named Docker volume
- writes database dumps into the configured `BACKUP_DATA_PATH` (VPS path recorded in the runbook; confirm runtime settings with the operator)
- runs automated PostgreSQL backups in a dedicated `backup` service
- uses a dedicated Cloudflare connector for public HTTPS, with private application/database networking and IPv4-loopback database administration only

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
- `sampleusers/sample.json` sample format for environment-specific sample-user files
- `sampleusers/test/` committed test-environment sample users
- `sampleusers/dev/` ignored local developer sample users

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
- sample user bootstrap
  - enabled by `APP_SAMPLE_USERS_ENABLED`
  - reads JSON files from `APP_SAMPLE_USERS_FOLDER`
  - intended for destructive environments such as dev and test
- `db/migration/seed`
  - used only for production legacy import
  - enabled only when production is started without the `docker-compose.prod.nolegacy.yml` override

Development rebuilds include the fake people seed on top of baseline data.
Production is the only environment that should import the legacy dataset.

## Protocol: Start Dev

### TLDR

  - Optional: Pull dev branche
  - Start docker
  - Optional: Modify user(s) and .env
  - Powershell command
    - cd {directory}
    - docker compose ...
  - After change: Git commit + push
  - Optional: Merge to test

### Detailed version
Start or rebuild development:

```text
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml up -d --build --force-recreate
```

After startup:

- frontend is available at `http://localhost:8085`
- the PostgreSQL container defaults to `127.0.0.1:5432` on the host (`DEV_DB_PORT` overrides it)
- inside the container network, PostgreSQL is still on `db:5432`
- the dev database is recreated on each forced rebuild
- fake seeded people default to `40`
- fake seeded boons default to `14`
- fake seeded events default to `16`
- all three can be overridden from `.env` or the shell
- sample users are loaded from the folder pointed to by `DEV_USER_FOLDER`
- because the dev seed runs only during destructive rebuilds, changing counts requires a fresh rebuild, not just an API restart
- because sample users are loaded on startup, changing the JSON files takes effect on the next container start

Example `.env` overrides:

```dotenv
APP_FLYWAY_DEV_SEED_PERSON_COUNT=120
APP_FLYWAY_DEV_SEED_BOON_COUNT=60
APP_FLYWAY_DEV_SEED_EVENT_COUNT=40
DEV_USER_FOLDER=./sampleusers/dev
TEST_USER_FOLDER=./sampleusers/test
```

How sample users work:

- `docker-compose.dev.yml` mounts `${DEV_USER_FOLDER}` into the API container at `/app/sampleusers/current`
- `docker-compose.test.yml` mounts `${TEST_USER_FOLDER}` into the API container at `/app/sampleusers/current`
- the API startup runner reads every `*.json` file in that folder and upserts the user by username
- each file also replaces the user's permission grants and data-security grants from the JSON contents
- production does not enable this runner by default

Setup for development users:

1. Create one JSON file per local developer inside `sampleusers/dev/`.
2. Keep the file names stable and descriptive, for example `alice.json` or `bob-admin.json`.
3. Point `DEV_USER_FOLDER` in `.env` to the folder you want mounted for dev.
4. Rebuild the dev stack after changing the folder path.
5. Restart the API container after changing user JSON contents.

Recommended dev folder behavior:

- `sampleusers/dev/` is ignored by git, so developers can keep private local accounts there
- each developer can keep one or more personal login files in that folder
- because dev is destructive, those accounts are reapplied automatically on every rebuild

Setup for test users:

1. Put the shared test accounts in `sampleusers/test/`.
2. Commit those JSON files so the whole team gets the same test logins.
3. Point `TEST_USER_FOLDER` in `.env` to that folder, or leave the default value.
4. Start the test stack with [`docker-compose.test.yml`](docker-compose.test.yml).

Recommended test folder behavior:

- `sampleusers/test/` should contain stable shared accounts for QA and acceptance checks
- keep those files committed so everyone uses the same usernames, rights, and data-security grants
- because test is also destructive, those accounts are reapplied automatically on each rebuild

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

Sample user JSON format:

```json
{
  "username": "example",
  "password": "example1!",
  "email": "example@example.com",
  "rights": ["Read", "Write"],
  "data-security": "None"
}
```

Supported values:

- `rights`: `"All"`, `"None"`, or an array of permission names
- `data-security`: `"All"`, `"None"`, or an array of data-security names
- `display name` is currently set to the username during bootstrap
- usernames are used as the upsert key
- changing a file updates that account on next startup
- removing a file does not automatically delete the user from the database

Example development user:

```json
{
  "username": "Alice",
  "password": "Alice123!",
  "email": "alice@example.com",
  "rights": ["Read", "Write"],
  "data-security": "None"
}
```

Example test admin:

```json
{
  "username": "Admin",
  "password": "12345enz!",
  "rights": "All",
  "data-security": "All"
}
```

## Protocol: Start Test

Start or rebuild testing:

```text
docker compose -p vampiredatabase-test -f docker-compose.test.yml up -d --build --force-recreate
```

After startup:

- frontend is available at `http://localhost:8086`
- the PostgreSQL container listens on `localhost:5434` on the host
- the test database is recreated on each forced rebuild
- fake seeded people, boons, and events use the same defaults and overrides as development
- sample users are loaded from the folder pointed to by `TEST_USER_FOLDER`

Useful follow-up checks:

```text
docker compose -p vampiredatabase-test -f docker-compose.test.yml ps
docker compose -p vampiredatabase-test -f docker-compose.test.yml logs --tail=200 api
```

Expected sample-user log lines:

```text
Sample user bootstrap enabled. Folder: /app/sampleusers/current. Files: [...]
Sample user applied from admin.json: Admin
```

## Legacy / rollback: Start Prod with Certbot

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

## Legacy / rollback: Automated Prod Backups

These are the base Compose defaults. The VPS runbook records daily backups and fourteen retained dumps through runtime configuration; an operator must confirm actual current schedule, retention and offsite copies.

Production includes a dedicated `backup` service in [`docker-compose.prod.yml`](docker-compose.prod.yml). It runs cron inside its own container and writes dumps into the existing `./backups/` host mount.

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

## Protocol: Automated Prod Deploys

Current VPS deployment uses `scripts/deploy-vps.sh` and `scripts/compose-vps.sh`; see the VPS runbook. GitHub Actions deploys after an owner-approved merged same-repository `testing` to `production` PR, or an explicit manual operation on production. Direct pushes do not trigger this workflow. The following PowerShell/Certbot setup is retained only for legacy rollback.

Server-side deploy script:

- [`scripts/deploy-prod.ps1`](scripts/deploy-prod.ps1) is the legacy Windows deploy script
- [`scripts/deploy-prod.sh`](scripts/deploy-prod.sh) fetches `origin/production`
- it hard-resets the checked-out server repo to that branch tip
- it redeploys production with [`docker-compose.prod.yml`](docker-compose.prod.yml)
- it can optionally include [`docker-compose.prod.nolegacy.yml`](docker-compose.prod.nolegacy.yml) when `USE_NOLEGACY_OVERRIDE=true`

Default server command:

```text
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\deploy-prod.ps1 -Branch production
```

That expands to the same production compose command already documented here:

```text
docker compose -p vampiredatabase-prod -f docker-compose.prod.yml up -d --build --remove-orphans
```

GitHub Actions workflow:

- [`.github/workflows/deploy-production.yml`](.github/workflows/deploy-production.yml) runs after merged `testing` to `production` PRs or manual dispatch; it does not run on direct pushes
- it SSHes into the server and runs the deploy script in the checked-out repo
- the VPS path uses `PROD_DEPLOY_TRANSPORT=vps`; legacy PowerShell/sh transports remain available for separately approved rollback
- `PROD_DEPLOY_MODE` controls legacy transport only; it is not the VPS migration selector

Required GitHub Actions secrets:

- `PROD_SSH_HOST`
- `PROD_SSH_USER`
- `PROD_SSH_PRIVATE_KEY`
- `PROD_REPO_PATH`
- optional: `PROD_SSH_PORT`
- optional: `PROD_DEPLOY_MODE`
  - default is `powershell`
  - set to `sh` only for the legacy SSH shell transport

Recommended server setup:

1. Clone this repository onto the server once.
2. Create the real production `.env` in that server checkout.
3. For an explicitly approved legacy rollback, verify the selected legacy deploy command.
   On Windows:
   `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\deploy-prod.ps1 -Branch production`
   For legacy Linux SSH transport:
   `sh scripts/deploy-prod.sh`
4. Add the GitHub Actions secrets.
5. Release only through an explicitly owner-approved `testing` to `production` PR with passing CI and acceptance checks.

This avoids FTP completely. The server keeps one working checkout and always redeploys from the latest `production` branch state.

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

Only reset disposable development data this way. Production volumes must be preserved; production recovery follows the separately approved VPS runbook. For the isolated browser environment use `npm run browser:down`, which verifies its own project marker before removing generated state.

## Commands In Depth

- `up -d --build` rebuilds images when needed and starts containers in the background.
- `--force-recreate` is what makes dev reliably destructive even though the database uses `tmpfs`.
- `down --remove-orphans` stops the stack cleanly without deleting named volumes.
- `down -v --remove-orphans` also deletes named volumes, which is why it is destructive in production.
- `docker-compose.prod.nolegacy.yml` exists only to disable the production legacy import during restore or special bootstrap cases.
- In dev, host PostgreSQL defaults to `127.0.0.1:5432` (`DEV_DB_PORT` overrides it); Test defaults to `127.0.0.1:5434`.
- Base production Compose does not publish PostgreSQL. The VPS override adds only `127.0.0.1:15432`; administrative access requires a separately configured SSH tunnel, never direct public/Tailscale database access.

## Notes

- Refresh tokens are stored in an `HttpOnly` cookie.
- Backend authorization remains authoritative.
- Keep PostgreSQL major versions compatible across old and new servers when possible.
- For a migrated production database, use `docker-compose.prod.nolegacy.yml`; the legacy seed import is for bootstrap/import scenarios, not for restoring a real production snapshot.

## Pending Work

Recently completed:

- Event participants now have hospitality fields: `hospitality_granted` and `hospitality_comment`.
- Hospitality is visible on the event page and editable on the event editor page.
- New event participants now default `hospitality_granted` to `true`.
- Event and boon editors now return to their list pages after save/cancel instead of a person page.
- Owner-role privacy piercing now shows who a private info field, tag, or note belongs to while keeping it read-only for non-creators.
- Person editor info/tag rows now keep advanced controls in a collapsible tray to reduce UI clutter on desktop and mobile.

- Admin pages still need cleaner user/person permission assignment workflows where needed.
- Boon history should be polished further if the current first pass needs UX improvement.
- Fix broken admin person history and rollback
- Currently accidentally adding a related person to a tag that isn't supposed to have one (Elder/Sire) breaks the website, instead of rmoving it and cleanly adding the child tag pointing to the elder tag.
- Add Duplicate option for persons, events and boons
- When adding domain people to gathering, ignore former tags
- Overzicht boons weergeven als kolommen met Size, Debtor, Creditor en data ipv per card
