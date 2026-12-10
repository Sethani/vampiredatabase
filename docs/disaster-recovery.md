# Production disaster recovery and handover

Audience: either authorized maintainer (Ben or Jennifer). Updated 2026-12-10, following release #58. This is an incident runbook, not an automatic restore script. Commands on the VPS require an authorized shell account; database-only and backup-only SSH identities cannot perform host recovery.

## First response

1. Record incident time, symptoms, last known good release and last known good data. Coordinate one incident lead; pause production deployments in GitHub Actions if recovery requires changes.
2. Check https://tantalum.sethani.nl and /api/health, Cloudflare tunnel status and VPS availability. Do not assume a failed public endpoint means database loss.
3. On the existing VPS, use an authorized SSH alias (normally sethani-vps over Tailscale; sethani-vps-public is an optional fallback configured by the operator). Run:

```sh
cd /opt/stacks/vampire-database
git rev-parse HEAD
sh scripts/compose-vps.sh ps
docker inspect vampiredatabase-prod-db-1 --format '{{json .Mounts}}'
docker inspect vampiredatabase-prod-db-1 --format '{{json .HostConfig.PortBindings}}'
```

Inspect bounded service logs privately, without posting credentials or records. Check disk space and Docker health. Do not print .env or resolved Compose configuration. Never use down -v, global pruning, or delete an old database volume during an incident.

If data corruption or compromise is suspected, stop public ingress and application writers, including developer connections, before taking a forensic copy. Preserve the affected data, logs and recovery material separately. Do not let backup rotation overwrite the last good recovery point.

## Recovery inventory

| Item | Location / requirement |
| --- | --- |
| Source and release history | Private Sethani/vampiredatabase repository, production branch |
| Host | Debian 13 VPS, /opt/stacks/vampire-database |
| Database | PostgreSQL 18.7, vampiredatabase-prod_postgres18-data, /var/lib/postgresql |
| Historical volume | vampiredatabase-prod_postgres-data (frozen PostgreSQL 17; not current data) |
| VPS dumps | /opt/backups/vampire-database; daily 03:15 UTC, 14 completed dumps |
| Laptop dump | OneDrive/Backups/VampireDatabase/latest.dump and latest.json |
| Historical full migration material | OneDrive/VampireMigrationBackups/2026-12-08-vps |
| Runtime secrets | Protected .env, secrets/jwt and private recovery capsules |
| Uploaded badges | data/badges |
| Database roles | Private role recovery material, separate from pg_dump |
| Access | VPS provider, GitHub, Cloudflare, Tailscale, OneDrive and password manager |

The rolling dump is NOT a complete host backup. Current badges, JWT keys, runtime configuration, role definitions/verifiers, host/deploy configuration and recovery access must be independently preserved. Historical capsules may predate PostgreSQL 18 or runtime hardening. Do not assume they represent current roles or passwords. Verify cloud upload separately from local OneDrive pinning. Never store secrets in Git, issues or CI artifacts.

## Choose a recovery path

- Application-only failure: preserve database and uploads; investigate logs, repair forward or revert application code through a reviewed release. A code revert does not reverse database migrations.
- Accidental deletion/corruption: choose a known-good dump from before the incident, preserve current data, restore privately and decide whether selective repair is safer than replacing the entire database. Full restore loses changes after the selected recovery point.
- Lost VPS: provision a replacement, recover independent artifacts and reconstruct access and infrastructure before enabling traffic.
- Suspected compromise: use a trusted clean host, revoke compromised access and rotate affected credentials/signing keys/tunnel tokens as appropriate. Do not blindly reuse compromised secrets or restore untrusted executable content.

## Validate a backup before using it

Copy the selected dump and metadata to private working storage outside the rolling backup directory. On Windows:

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath "<private-copy-of-dump>"
```

Compare against the matching latest.json checksum or independently recorded manifest. Check archive age, size and source. If metadata and dump disagree, investigate; do not overwrite either. A checksum proves transfer integrity, not logical correctness.

Use the isolated PostgreSQL 18 restore procedure in [offsite-backup.md](offsite-backup.md): no network, no published ports, disposable storage, pg_restore --exit-on-error --clean --if-exists --no-owner --no-acl into an isolated database. Check tables, sequences, migration history and application data with scripts/db-fingerprint.py using its reviewed invocation. Record checksum, restore time and results privately. The no-owner/no-acl verification is NOT a complete production restore. For application-level reproduction use [snapshot-testing.md](snapshot-testing.md), which deliberately replaces passwords and sessions; never promote that sanitized database to production.

## Reconstruct a lost host

1. Confirm the old host cannot serve or accept writes; disable its connector and revoke access if necessary. Never run two independent writable databases behind the same Cloudflare tunnel.
2. Provision Debian and Docker/Compose, authorized individual SSH accounts, Tailscale and verified host keys. Recreate least-privilege SSH forwarding and deploy access; do not expose PostgreSQL publicly. Update clients' trusted host keys only after independent verification. Ensure the replacement has sufficient disk for live data, staging and backups.
3. Clone the private repository at the chosen compatible production revision into /opt/stacks/vampire-database using a read-only repository deploy key. Follow [vps-migration.md](vps-migration.md) for private paths, permissions and Compose architecture. Restore protected runtime configuration, badges and JWT material. Keep Cloudflare stopped. Confirm current PostgreSQL selectors from [postgres-upgrade.md](postgres-upgrade.md), including the explicit PG18 volume, image and mount. Do not default back to PG17.
4. In a separate isolated staging project, reconstruct cluster roles and database settings from verified private recovery material before restoring the application dump with production ownership and grants preserved. Inspect role scripts before execution: do not replay CREATE ROLE statements blindly over existing bootstrap roles. If current role recovery material is missing, have an authorized PostgreSQL administrator reconstruct roles/grants and issue fresh credentials before proceeding. Use [database-access.md](database-access.md) and [database-hardening.md](database-hardening.md) as the role specification, not as blindly rerunnable bootstrap scripts.
5. Verify vd_runtime has no cluster privileges, the original vampire bootstrap role is NOLOGIN, vd_emergency_admin works, vd_app_admin ownership and personal developer grants are correct, and audit attribution works. Preserve audit history. Restore matching application credentials privately; coordinate rotations if necessary. Do not rerun the historical 17-to-18 or original database-access operators unchanged.
6. Restore into the intended new production storage only after staging validation and explicit operator approval. Keep the failed/old volume and selected dump intact. Start db, API, web and backup privately using the reviewed VPS Compose configuration; do not start cloudflared yet. Confirm no unintended public ports, DB binding only 127.0.0.1:15432, correct mounts, healthy API, login, representative records, permissions and badges. Check migrations against the chosen code revision.
7. Recreate the restricted Actions deployment entrypoint and read-only GitHub deploy key following [vps-migration.md](vps-migration.md). Update GitHub Actions PROD_SSH_HOST, PROD_SSH_HOST_FINGERPRINT, PROD_SSH_USER, PROD_SSH_PRIVATE_KEY and port if needed; retain PROD_DEPLOY_TRANSPORT=vps and PROD_WEB_MODE=tunnel-container. Recreate .vps-active only after validation. Run Deploy production / check-vps on production before approving a deployment.
8. Restore the existing remotely managed Cloudflare tunnel token or rotate/reissue it through authorized Cloudflare access. Verify origin http://web:80 and hostname tantalum.sethani.nl. Enable only the replacement connector after confirming the old connector is stopped/revoked. Check public HTTPS, API health and authenticated functionality.
9. Recreate the restricted backup reader and laptop identity following [database-hardening.md](database-hardening.md). Update the Tailscale address/host-key mapping in the laptop installer for the new host. Verify denied shell/forwarding, fresh archive generation, offsite copy and full isolated restore. Resume deployment workflow only after acceptance.

This replacement-host procedure is a reviewed-documentation starting point, not a previously executed full bare-host recovery. Stop and seek review if role material, secrets, image selectors or actual infrastructure differ.

## Backup operation and acceptance

On the existing healthy VPS, an authorized operator can request a fresh dump:

```sh
cd /opt/stacks/vampire-database
sh scripts/compose-vps.sh exec -T backup /opt/vampiredatabase/backup/run-backup.sh
```

On the backup laptop:

```powershell
Get-ScheduledTaskInfo -TaskName VampireDatabaseOffsiteBackup
Get-Content "$env:LOCALAPPDATA\VampireDatabaseBackup\state\status.json"
Start-ScheduledTask -TaskName VampireDatabaseOffsiteBackup
```

Verify completion, source timestamp, matching hash and OneDrive cloud synchronization. A successful scheduled run is not proof of a new source dump or a full restore. Preserve the previous verified archive if a new copy fails. See [offsite-backup.md](offsite-backup.md).

Before declaring recovery complete: confirm correct release and storage, private and public health, representative login/read/write permissions, audit actor attribution, badges, restricted database connectivity, fresh backup and isolated restore, and a single active production connector. Record recovery point, actual data loss, downtime, checks and unresolved problems privately. Do not claim zero data loss without evidence.

## Maintainer handover and drills

Owner action required: confirm Jennifer has independent authorized access to the provider console, repository, Cloudflare, Tailscale, current backup and necessary recovery secrets (including emergency database access) through a secure shared recovery arrangement. Do not share personal SSH private keys; issue separate identities. Her existing database tunnel alone is insufficient for host recovery. Record the location of recovery materials in the password manager, not their contents here. Verify account recovery/MFA access and keep a protected offline recovery option.

Recommended: quarterly isolated restore and annual replacement-host rehearsal, plus a drill after major infrastructure changes. Record the archive checksum, elapsed time and missing prerequisites. Current daily dumps and eight-hour offsite polling imply potential data loss of a day or more during outages; there is no guaranteed recovery time or recovery point until measured. Keep replication deferred unless availability requirements justify it.
