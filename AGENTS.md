# Repository instructions

## Branch workflow

- Ben's development and ordinary automated maintenance (including Dependabot version updates): dev-ben.
- Jen's development: dev-jen. Preserve Jen's independent work; do not merge it elsewhere until explicitly approved.
- Integrate approved development changes via pull requests into testing, then run CI and acceptance tests.
- Release only by an explicitly owner-approved pull request from testing into production. Never push directly to production or testing, never merge a development or Dependabot branch directly into production, and never auto-merge a release without approval.
- Sync shared fixes from production/testing back into the development branches using ordinary merges, preserving unique work. Do not force-push, reset shared history, or delete permanent branches.

## Validation

- Use Java 25 and the Maven wrapper or Maven. Run mvn -B -ntp -DskipITs=false verify; the existing Quarkus tests use a temporary PostgreSQL 17 Testcontainers database.
- Check Compose configurations and build images with synthetic CI credentials and isolated project names. CI must never connect to the production database, SSH host or Cloudflare tunnel.
- Treat jOOQ and OpenAPI generator upgrades individually. Review generated-source changes and run all applicable tests. Do not silently discard tracked generated sources.
- Do not merge a failing or unverified dependency update. Keep unrelated dependency upgrades separate.

## Production safety

- Production is hosted on the Debian VPS; see docs/vps-migration.md for the current runbook (older Windows instructions are rollback/legacy).
- A production push currently triggers deployment. Do not change production refs, Actions deployment settings, secrets, or live services without explicit owner approval.
- Never run down -v, volume pruning, destructive database commands or legacy import against production. Preserve database volumes, badges, backups, JWT keys and tunnel identity.
- Never start a second connector for an independent production database. Never commit or print real .env values, credentials or private keys.
- Use project-scoped Compose commands; do not disturb other VPS projects.
- Document untested changes and blockers honestly.
