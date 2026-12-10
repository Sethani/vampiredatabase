# Individual PostgreSQL administration (#42)

`sethani` and `veerybird` have separate PostgreSQL logins to `vampiredatabase`. Use the same SSH-over-Tailscale tunnel and local endpoint/port already configured in your database client. The VPS endpoint remains **127.0.0.1:15432**; no SSH, Tailscale, Cloudflare or public PostgreSQL exposure changes are needed.

Initial credentials are stored privately on the owner's laptop in `%LOCALAPPDATA%\VampireDatabaseAccess\sethani.json` and `veerybird.json`. Deliver the partner's credential through an approved private channel; never post passwords, credential files or screenshots of them in Issues, PRs or chat. These are initial credentials, not a continuously updated password manager. Neither account shares the application password.

## Permissions and identities

For the subsequent runtime hardening, emergency-administrator recovery and restricted backup identity, see [database-hardening.md](database-hardening.md). Its explicit cutover replaces application use of the bootstrap superuser described below; the personal developer roles remain unchanged. Current personal credentials are held in the developers' password managers; the initial local JSON files are not required to remain present.

Both logins are members of the non-login `vd_app_admin` database owner. It owns this application database and the existing application tables/sequences/schema, while future normal application/developer DDL also runs as this owner. This allows both developers to read all application/authentication data and create, alter, grant privileges on or remove application objects, including objects created by the other developer.

The developer logins have no SUPERUSER, CREATEDB, CREATEROLE, REPLICATION, BYPASSRLS or role-membership administration powers. They do not gain ownership of the bootstrap `postgres` database or other cluster objects. Existing extension internals such as operator-owned pgcrypto remain operator-managed. The protected audit schema is readable, but ordinary developer roles cannot delete or rewrite its records.

The database-specific default role is `vd_app_admin`; therefore a GUI may show that as the active role. The authenticated identity remains personal:

```sql
SELECT session_user, current_user;
-- sethani / vd_app_admin, or veerybird / vd_app_admin
```

Use the owner role for DDL so objects remain shared. `SET ROLE NONE` returns to the personal role when needed, for example to change your own password; `RESET ROLE` restores the login's configured default. Do not create application objects under an incidental personal owner unless you deliberately want to manage their ownership/grants separately.

`vampire` remains the separate, existing bootstrap/service login. Its password was rotated to a new randomly generated value, and API/backup consumers were recreated with the matching configuration. Its pre-existing bootstrap superuser attribute was not expanded or removed in this change; service sessions default to the application owner role, but this is not a security boundary for that legacy superuser identity. Migrating the service to a separate non-superuser login is a further hardening change, not a reason to grant cluster superuser to the developers.

## Audit trail

```sql
SELECT occurred_at, actor, active_role, operation, object_identity, transaction_id
FROM vd_audit.events
ORDER BY id DESC
LIMIT 100;
```

For `sethani` and `veerybird`, the audit records successful committed INSERT/UPDATE/DELETE/TRUNCATE statements and database-local schema DDL/drop metadata. Records use `session_user`, preserving personal attribution through SET ROLE. New normal application tables, including tables in new user schemas, receive statement triggers automatically. Existing public tables are enrolled during setup.

Records contain identity, operation, object, transaction, backend PID and timestamp. They contain **no SQL text, parameter values, row images, passwords or credential verifiers**. Personal connections disable raw statement/error-statement/parameter logging. Application traffic continues using the application's existing actor/history mechanism; it is not duplicated as developer activity.

This is a practical developer change trail, not immutable forensic logging. Statement events do not include row counts and can include zero-row statements. Rolled-back transactions roll back their audit entries. Reads, failed operations and changes to cluster-level roles/databases are not captured by PostgreSQL's database event triggers. Operator credential/access changes have private operation receipts. Database owners can alter/drop their own data triggers (the DDL is recorded), and destructive database-wide administration can remove history; do not treat this as protection against a malicious administrator. Do not enable raw SQL logging to fill those gaps because it can disclose credentials.

## Password rotation and revocation

Change your own password using a password prompt, not a literal embedded in SQL or command arguments. In psql:

```text
SET ROLE NONE;
\password sethani
RESET ROLE;
```

Use `veerybird` for that account. Update the database client's saved secret afterward. Password changes are independent of the other developer and application.

An operator can revoke one developer, leaving the other and the application intact. Use the existing bootstrap administrator locally through the approved SSH access, return from its default owner role with `SET ROLE NONE`, then:

```sql
ALTER ROLE sethani NOLOGIN;
REVOKE vd_app_admin FROM sethani;
SELECT pg_terminate_backend(pid)
FROM pg_stat_activity
WHERE usename = 'sethani' AND pid <> pg_backend_pid();
```

Change the exact account name for veerybird. NOLOGIN alone does not close existing sessions, so terminate only the revoked user's backends. Preserve the role rather than dropping it and its ownership/history blindly. Re-enabling requires a reviewed membership/login grant and a new private password.

## Operator workflow and recovery

This is deliberately **not** a Flyway migration or automatic deployment action. Initial setup requires explicit owner authorization:

```text
npm ci
node scripts/database-access.mjs prepare
node scripts/database-access.mjs apply --apply-production
```

`prepare` refuses to overwrite existing credentials. `apply` sends the reviewed SQL and SCRAM verifiers over host-key-checked SSH stdin, without plaintext passwords in SQL/process arguments/output. The new application password is used only for the private runtime environment. The operation takes the existing deployment lock, checks the exact loopback binding, verifies health, makes a fresh database backup and stores private original environment/role/verifier recovery material under the project's ignored `secrets/db-access-<operation>` directory. It applies the role/ownership/audit setup transactionally, creates the individual credentials, then coordinates the application password with its environment and restarts only API/backup. PostgreSQL, storage, keys and tunnel services are preserved. Nginx reloads its existing configuration to resolve the recreated API address.

Password rotation verifies API readiness and a backup using the new credential; failures restore the original matching password/environment and services. A resumed incomplete operation first restores its saved matching baseline. A completed operation has an idempotent receipt. SSH hangup does not interrupt the bounded server operation. Do not blindly retry without its saved operation state after a failure; inspect the private receipt/recovery directory. Recovery snapshots contain secrets: keep them private and never attach them to a report. A role/schema setup failure rolls back its SQL transaction; undoing a successfully installed ownership/audit scheme is a separate reviewed action, not a destructive database restore.

After successful verification the temporary local application-password material is removed. Only the two personal credential files and a non-secret receipt remain. `node scripts/database-access.mjs verify` checks the existing personal credentials through a temporary loopback SSH forward, rejects wrong passwords, creates/updates/drops a nonsensitive probe table and checks attribution; its audit metadata remains as verification evidence. It does not change permanent SSH/tunnel configuration.

The database dump contains the audit schema/data but not PostgreSQL cluster roles. For disaster recovery, bootstrap the normal `vampire` operator, restore with appropriate ownership handling, apply the reviewed role setup and issue new personal credentials. Do not assume the old migration archive's application password is still current. The operator recovery capsule preserves the pre-change configuration separately. The laptop's #41 offsite task continues copying only the newest completed dump and needs no database password.

## Verification

`node scripts/test-database-access.mjs` uses a dedicated no-network PostgreSQL 18 container with synthetic data, the full schema, SCRAM authentication, shared ownership, denied cluster powers, credential rotation/revocation and metadata-only auditing. `python scripts/test-database-rotation.py` tests successful coordination and rollback at every failure stage, including retry from a partially updated environment. CI runs only these synthetic checks and never invokes the live operator CLI. Local Codex may need narrowly scoped approval outside the sandbox for Docker, SSH and private LocalAppData writes.
