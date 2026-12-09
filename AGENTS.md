# Repository instructions

## Branch workflow

- Ben's development and ordinary automated maintenance (including Dependabot version updates): dev-ben.
- Jen's development: dev-jen. Preserve Jen's independent work; do not merge it elsewhere until explicitly approved.
- Integrate approved development changes via pull requests into testing, then run CI and acceptance tests.
- Release only by an explicitly owner-approved pull request from testing into production. Never push directly to production or testing, never merge a development or Dependabot branch directly into production, and never auto-merge a release without approval.
- Sync shared fixes from production/testing back into the development branches using ordinary merges, preserving unique work. Do not force-push, reset shared history, or delete permanent branches.

## Validation

- Use Java 25 and the Maven wrapper or Maven. Run mvn -B -ntp -DskipITs=false verify; the existing Quarkus tests use a temporary PostgreSQL 18 Testcontainers database.
- Check Compose configurations and build images with synthetic CI credentials and isolated project names. CI must never connect to the production database, SSH host or Cloudflare tunnel.
- Treat jOOQ and OpenAPI generator upgrades individually. Review generated-source changes and run all applicable tests. Do not silently discard tracked generated sources.
- Production runs PostgreSQL 18 through the explicit runtime selectors installed by the [major-upgrade operator](docs/postgres-upgrade.md). Preserve these selectors and the active PostgreSQL 18 volume; legacy Compose defaults remain on 17 for recovery. jOOQ 3.21 requires PostgreSQL 18; check the [upstream support matrix](https://www.jooq.org/download/support-matrix) for future updates.
- Do not merge a failing or unverified dependency update. Keep unrelated dependency upgrades separate.

## Production safety

- Production is hosted on the Debian VPS; see docs/vps-migration.md for the current runbook (older Windows instructions are rollback/legacy).
- Deployment runs after a merged same-repository testing-to-production PR or an explicit manual workflow operation; a direct production push is not a deployment trigger. Do not change production refs, Actions deployment settings, secrets, or live services without explicit owner approval.
- Never run down -v, volume pruning, destructive database commands or legacy import against production. Preserve database volumes, badges, backups, JWT keys and tunnel identity.
- Never start a second connector for an independent production database. Never commit or print real .env values, credentials or private keys.
- Use project-scoped Compose commands; do not disturb other VPS projects.
- Document untested changes and blockers honestly.
- PostgreSQL major upgrades: read [docs/postgres-upgrade.md](docs/postgres-upgrade.md). Never reuse a previous major's data volume. Preserve all non-template databases, roles/verifiers, database-specific settings, ownership and audit history. Test only synthetic fixtures in CI; live rehearsal/cutover requires explicit owner authorization.

## Bug investigation (#45)

- Read [docs/bug-investigation.md](docs/bug-investigation.md) for reproduction, execution approvals, diagnostics and the issue-to-PR workflow.
- Prefer backend/integration tests when adequate. For browser behavior use `npm ci`, `npx playwright install chromium`, then `npm run browser:test`.
- Interactive synthetic environment: `npm run browser:up`; inspect with `browser:status` and `browser:logs`; remove only that environment with `browser:down`.
- Docker/browser execution may need a narrowly scoped approval outside the sandbox. Never change Docker security or assume local access establishes cloud access.
- Preserve existing Dev/Test and unrelated containers. Never use production endpoints/data/credentials for reproduction; never print generated account passwords or signing keys.

## Offsite backups (#41)

- Read [docs/offsite-backup.md](docs/offsite-backup.md). The installed laptop task maintains one newest verified database dump in OneDrive; it does not change VPS retention or historical migration archives.
- Run `node --test scripts/test-offsite-backup.mjs` for synthetic regression checks. CI must never run the live puller or task installer.
- Production-derived dumps are private recovery data, separate from the synthetic #45 workflow. Restore verification uses an isolated no-network PostgreSQL container, then removes only that verifier.
- The live local task is installed outside this checkout. Updating repository scripts does not update the installed runtime until its scoped installer is explicitly run.

## Individual database administration (#42)

- Read [docs/database-access.md](docs/database-access.md). `sethani` and `veerybird` use personal PostgreSQL logins through the existing tunnel; `session_user` is the audit identity even when `current_user` is the shared non-login database owner.
- Tests: `node scripts/test-database-access.mjs` and `python scripts/test-database-rotation.py`; these use synthetic isolated resources, never production.
- The guarded `database-access.mjs` operator workflow changes live database roles/auditing and rotates the application secret. It requires explicit owner authorization, is never run by CI/deployment, and must not overwrite previously issued personal credentials.
- Keep credential files, SQL verifiers and private recovery capsules out of logs, chat and Git. Never enable raw SQL audit logging to capture passwords. Preserve existing SSH/Tailscale/Cloudflare configuration and the loopback binding.
