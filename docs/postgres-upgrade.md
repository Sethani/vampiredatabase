# PostgreSQL 17 to 18

This is an explicitly authorized production maintenance operation, separate from ordinary deployment. The runtime target is pinned to PostgreSQL 18 Alpine digest `sha256:4239b4eefbca93fc6c8acc998198c6fdccfdf74d1c05f4aebf882998bdc01411`. Dev, Test, browser and Java/access fixtures use PostgreSQL 18. Existing local environments are not reset automatically; refresh them deliberately using their own documented workflow.

Major versions require logical restore or pg_upgrade, not reuse of an old data directory. This operator chooses a logical restore into **new** volume `vampiredatabase-prod_postgres18-data`, mounted at `/var/lib/postgresql` (PGDATA `/var/lib/postgresql/18/docker`). The original PostgreSQL 17 volume `vampiredatabase-prod_postgres-data` is retained for recovery. See [PostgreSQL upgrade documentation](https://www.postgresql.org/docs/18/upgrading.html) and the [official Docker image storage change](https://hub.docker.com/_/postgres).

## Runtime and release safety

Default/legacy production configurations remain on PostgreSQL 17. Releasing this tooling alone does not migrate a running database. The reviewed operator changes only these four private `.env` selectors after a successful rehearsal and validated frozen restore:

```text
POSTGRES_IMAGE=postgres:18-alpine@sha256:4239b4eefbca93fc6c8acc998198c6fdccfdf74d1c05f4aebf882998bdc01411
POSTGRES_DATA_VOLUME_NAME=vampiredatabase-prod_postgres18-data
POSTGRES_DATA_MOUNT=/var/lib/postgresql
POSTGRES_BACKUP_IMAGE=vampiredatabase-prod-backup:pg18
```

Application/password/JWT/badge/backup configuration is preserved. Deployment checks the selected existing volume rather than assuming the old volume is active. Never unset these selectors after migration: that would point subsequent deployments back at the frozen PostgreSQL 17 database. Cloudflare, Tailscale, SSH and `127.0.0.1:15432` are unchanged. This operation does not demote or rotate the bootstrap account and does not change either developer password.

## Rehearsal and cutover

On the VPS through existing administrative SSH access, use one new 32-character hexadecimal operation ID for all steps:

```text
python3 scripts/postgres-upgrade.py --mode preflight --operation OPERATION_ID
python3 scripts/postgres-upgrade.py --mode rehearse --operation OPERATION_ID
python3 scripts/postgres-upgrade.py --mode upgrade --operation OPERATION_ID --apply-production
```

Preflight checks the source major, volume and host binding, inventories every non-template database (including `postgres` and `vps_backup_check`), and preloads the pinned target image. Rehearsal creates private logical database/role snapshots under `secrets/pg18-OPERATION_ID`, then restores the same snapshots into isolated, no-network PostgreSQL 17 and 18 fixtures. It compares all table contents/counts, sequences and large objects, extension inventories, roles/password verifiers/memberships, database-specific login settings, ownership, grants and audit trigger metadata. A rolled-back two-developer DDL/DML probe checks attribution. Its audit identity sequence is explicitly restored afterward, because sequence increments do not roll back. Rehearsal fixtures are removed. Live production writes continue throughout rehearsal.

Cutover holds the deployment lock and prebuilds the version-matched backup image before downtime. It stops only web/API/backup, closes non-superuser database connections and terminates existing client sessions, then makes final snapshots and restores every non-template database into the new volume in a no-network staging container. It repeats data/access/audit comparisons before switching the database container to that validated volume. Existing roles and SCRAM verifiers are restored privately, preserving passwords. Application and backup are checked privately while web and direct developer access remain closed, then traffic is reopened and a non-secret completion receipt is written.

The historical 17-to-18 operator requires `vampire` as its only bootstrap superuser. After [runtime hardening](database-hardening.md), that assumption no longer holds: `vampire` is NOLOGIN and emergency administration uses `vd_emergency_admin`. Do not rerun this historical operator unchanged after hardening. Future major upgrades need a separately reviewed rehearsal/operator update. During maintenance, never override the temporary read-only setting. Personal developer connections are refused during the brief outage. No production connector is created for the staging database.

## Recovery boundary

Failures before the traffic commit automatically restore the original environment, original PostgreSQL 17 volume and database access limits, then restart application services. Failed target data and recovery snapshots are retained for diagnosis, never pruned globally. An interrupted attempt is deliberately not retried blindly: inspect its capsule, selected environment, running major/mount, and `cutover-started` / `traffic-commit` / `completed.json` markers first. SSH hangup does not stop the bounded operation.

After traffic may have resumed on 18, **do not simply switch back to 17**: new writes would be lost. Repair forward or plan a separate controlled recovery accounting for those writes. Keep the original volume and snapshots until deliberately retired. Recovery files contain verifiers/environment secrets and production data; never print them or attach them to chat/Issues/CI. Do not copy recovery capsules into the OneDrive directory managed as the single newest application dump.

After cutover verify HTTPS health, both personal logins through the unchanged tunnel, attribution, backup generation and the one-file laptop offsite refresh. Fully restore that newest dump into a no-network PostgreSQL 18 verifier before declaring recovery verified. Database dumps do not include cluster roles; preserve private role recovery material separately.

## Synthetic verification

```text
python scripts/test-postgres-upgrade.py --docker
python scripts/test-vps-compose.py
node scripts/test-database-access.mjs
mvn -B -ntp -DskipITs=false verify
npm run browser:test
```

CI never invokes the production CLI. Migration tests import only helper functions, use synthetic isolated PostgreSQL 17/18 containers, compare data/credentials/ownership/audit behavior and test the precommit rollback/postcommit no-rollback boundary. Local Docker/Maven/SSH may require narrowly scoped execution outside the sandbox. Never use production data for browser regression tests.
