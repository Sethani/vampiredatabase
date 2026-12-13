# Repository instructions

## Branch workflow

- Ben's development and ordinary automated maintenance (including Dependabot version updates): dev-ben.
- Jen's development: dev-jen. Preserve Jen's independent work; do not merge it elsewhere until explicitly approved.
- Integrate approved development changes via pull requests into testing, then run CI and acceptance tests.
- Application, CI, dependency and infrastructure releases require an explicitly owner-approved pull request from testing into production. Never push directly to production or testing, never merge a development or Dependabot branch containing application work directly into production, and never auto-merge without approval except for the verified metadata-only exception below.
- Metadata-only exception (#80), once activated through its approved full release: a dedicated branch based on production may target production directly only when the complete diff is positively classified metadata-only, lightweight validation passes and the no-application-deployment decision is verified. The owner grants standing authorization to create and merge these eligible pull requests without additional human confirmation, including metadata-only synchronization PRs into testing and development branches. Recheck the complete diff and successful checks against the current target immediately before merging; if eligibility, validation or no-deploy behavior is uncertain, stop and request approval. Do not bypass checks, directly push to protected workflow branches, or merge unrelated work. It must not deploy the application. Follow [docs/ci-tiers.md](docs/ci-tiers.md); unknown/mixed changes and changes to this file use full CI. After #81 is separately approved and released, verified frontend-only changes may use the compatible prebuilt-backend CI path described in docs/frontend-ci.md; unknown/unavailable evidence and manual CI still run full checks. Frontend releases retain the ordinary Testing-to-Production route and full deployment until #82 is separately implemented and approved.
- Sync shared fixes from production/testing back into the development branches using ordinary merges, preserving unique work. Do not force-push, reset shared history, or delete permanent branches.

## Validation

- Use Java 25 and the Maven wrapper or Maven. Run mvn -B -ntp -DskipITs=false verify; the existing Quarkus tests use a temporary PostgreSQL 18 Testcontainers database.
- Check Compose configurations and build images with synthetic CI credentials and isolated project names. CI must never connect to the production database, SSH host or Cloudflare tunnel.
- Treat jOOQ and OpenAPI generator upgrades individually. Review generated-source changes and run all applicable tests. Do not silently discard tracked generated sources.
- Production runs PostgreSQL 18 through the explicit runtime selectors installed by the [major-upgrade operator](docs/postgres-upgrade.md). Preserve these selectors and the active PostgreSQL 18 volume; legacy Compose defaults remain on 17 for recovery. jOOQ 3.21 requires PostgreSQL 18; check the [upstream support matrix](https://www.jooq.org/download/support-matrix) for future updates.
- Do not merge a failing or unverified dependency update. Keep unrelated dependency upgrades separate.

## Production safety

- Production is hosted on the Debian VPS; see docs/vps-migration.md for the current runbook (older Windows instructions are rollback/legacy).
- Automatic deployment evaluates a production-branch push only after provider metadata verifies its exact commit is a merged same-repository Production PR; direct pushes without that release association are refused before credential access. Application releases still require testing-to-production; verified metadata PRs skip deployment. Explicit owner manual operations remain available. Do not change production refs, Actions deployment settings, secrets, or live services without explicit owner approval, except for production ref changes through the verified metadata-only pull request exception above.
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
- Preserve existing Dev/Test and unrelated containers. Never use production endpoints or credentials for reproduction; never print generated account passwords or signing keys. For an explicitly requested production-data reproduction, use the separate private #44 snapshot workflow below, never the synthetic browser workflow.

## Production-snapshot bug reproduction (#44)

- Read [docs/snapshot-testing.md](docs/snapshot-testing.md). `snapshot:up` restores a verified local backup into a separate private project, replaces application passwords and clears refresh tokens in no-network memory-only staging, then starts the copy. Original user IDs, permissions, activity flags, security grants and character data are preserved.
- Production-derived data, test accounts, fresh signing keys, captured assets, sanitized baselines and browser artifacts live outside Git/OneDrive under the protected local snapshot directory. Never attach these files or raw diagnostics to Issues/PRs. The existing managed offsite backup is read only.
- `snapshot:assets` is an explicit read-only SSH capture of badge files/current release SHA; never run it in CI. Normal up/test/refresh operations do not connect to production. CI runs only `node scripts/test-snapshot-env.mjs`, which creates its own synthetic input.
- Use `snapshot:test` for private browser checks and `snapshot:inspect -- --account account-001` for a fresh isolated browser context. Add issue regressions in `snapshot-browser/`; fixtures restrict browser requests to the allocated loopback origin. Baseline tests use real restored profiles, not synthetic role grants.
- Verify a fix with `snapshot:refresh -- --from-baseline --revision working-tree`: this resets data from the same saved sanitized baseline and builds the local fix. A plain `snapshot:refresh` reads the selected source backup again. Both rotate test credentials/keys and replace the old project only after the new one is healthy.
- Cleanup only through `snapshot:down`; `--pending` removes an interrupted new preparation while preserving the previous active copy. Never prune global Docker resources or touch the existing Dev/Test/tunnel projects. Java/API behavior changes still require normal unit/integration verification.

## Offsite backups (#41)

- Independent heartbeat monitoring (#61): read [docs/backup-monitoring.md](docs/backup-monitoring.md). Only successful scheduled VPS backups may ping the daily check; manual/deployment runs must not. Laptop success requires a verified archive with source age at most 36 hours, while its external absence alert is seven days. Never print ping URLs or add provider management keys to runtime/CI. Monitoring failure must preserve backup success, retention and current security. Use only a separate temporary check for synthetic live email tests; keep #61 open until real scheduled delivery and both-recipient failure/recovery email acceptance.

- Read [docs/offsite-backup.md](docs/offsite-backup.md). The installed laptop task maintains one newest verified database dump in OneDrive; it does not change VPS retention or historical migration archives.
- Run `node --test scripts/test-offsite-backup.mjs` for synthetic regression checks. CI must never run the live puller or task installer.
- Production-derived dumps are private recovery data, separate from the synthetic #45 workflow. Restore verification uses an isolated no-network PostgreSQL container, then removes only that verifier.
- The live local task is installed outside this checkout. Updating repository scripts does not update the installed runtime until its scoped installer is explicitly run.

## Individual database administration (#42)

- Runtime hardening: read [docs/database-hardening.md](docs/database-hardening.md). Never retire bootstrap login until the owner confirms emergency-password storage and login. PostgreSQL's original bootstrap role must remain a superuser internally; application access moves to `vd_runtime`, then bootstrap login is disabled. Run only the explicit reviewed operator, never a deployment/Flyway action. Existing bootstrap-dependent recovery operators require adaptation after this cutover.

- Read [docs/database-access.md](docs/database-access.md). `sethani` and `veerybird` use personal PostgreSQL logins through the existing tunnel; `session_user` is the audit identity even when `current_user` is the shared non-login database owner.
- Tests: `node scripts/test-database-access.mjs` and `python scripts/test-database-rotation.py`; these use synthetic isolated resources, never production.
- The guarded `database-access.mjs` operator workflow changes live database roles/auditing and rotates the application secret. It requires explicit owner authorization, is never run by CI/deployment, and must not overwrite previously issued personal credentials.
- Keep credential files, SQL verifiers and private recovery capsules out of logs, chat and Git. Never enable raw SQL audit logging to capture passwords. Preserve existing SSH/Tailscale/Cloudflare configuration and the loopback binding.
