# Runtime database privileges and restricted backup access

This operator workflow preserves application data, personal developer logins, metadata-only auditing, PostgreSQL 18 storage and the loopback binding. It is not a Flyway migration or an automatic deployment action.

## Emergency access before runtime changes

`node scripts/database-hardening.mjs prepare-admin` creates the separate `vd_emergency_admin` superuser and verifies correct/incorrect passwords through a temporary local SSH forward. Its credential is delivered only in protected `%LOCALAPPDATA%/VampireDatabaseAccess/vd_emergency_admin.json`. Repeating preparation never resets an existing administrator password. Save it in a password manager and personally verify the login before proceeding. Choose database `vampiredatabase`, then `public` for application tables; the default `postgres` database does not contain them. Never paste passwords or upload credential files.

The original bootstrap role `vampire` owns system catalogs, including `pg_authid`; PostgreSQL requires this original role to remain a superuser. Merely changing an ordinary superuser flag would also leave catalog ownership behind. The app therefore moves to a fresh `vd_runtime` login that has no cluster privileges or bootstrap ownership. The original bootstrap role becomes **NOLOGIN**, keeping its required internal ownership without an application-authenticated superuser. The emergency superuser remains separate and usable.

## Reviewed release and explicit cutover

Release the reviewed Compose username selector and completed-backup permission change through Testing, then an explicitly approved Testing-to-Production PR. Defaults preserve the existing deployment until the operator changes `PROD_DB_USER`; database bootstrap settings, password and PostgreSQL 18 selectors are unchanged.

After the owner confirms password-manager storage and successful emergency login:

```text
node scripts/database-hardening.mjs verify-admin
node scripts/database-hardening.mjs migrate-runtime --confirm-admin-saved
```

The operator takes the deployment lock, preserves private environment/role recovery material, makes a pre-change backup and creates `vd_runtime` using the existing app password verifier. It grants the existing `vd_app_admin` ownership role and updates only the API/backup username via `PROD_DB_USER=vd_runtime`. It recreates only API/backup, reloads nginx to resolve the API, verifies readiness and generates a new backup with the non-superuser identity. A full restore in a separate no-network, memory-backed PostgreSQL container must succeed before disabling bootstrap login and terminating old bootstrap sessions. No application password rotation or personal credential reset occurs.

Failure restores the matching original environment, bootstrap role flags and API/backup configuration, then checks readiness. Private capsules under `secrets/runtime-hardening-*` contain secrets; never publish them. If connectivity is interrupted, inspect the latest private receipt before retrying. Completed operations leave a receipt and remove only their own verifier container. Superuser administration and future recovery use `vd_emergency_admin`, not the retired bootstrap login. Do not rerun the legacy database-access/major-upgrade operators without adapting their bootstrap-login assumptions; the historical PostgreSQL 17-to-18 operator is not a generic future upgrader.

## Restricted offsite backup identity

```text
node scripts/backup-identity.mjs prepare
```

This generates a dedicated unencrypted automation key in protected LocalAppData and stages **only its public key** and reviewed installer/helper under `/home/sethani/.local/share/vampire-backup-setup`. It never changes existing developer keys. Root execution is needed; if passwordless sudo is unavailable, the VPS owner runs:

```sh
sudo /home/sethani/.local/share/vampire-backup-setup/install.sh
```

The installer first verifies the updated backup script is running. It creates a password-locked, managed `vd-backup` account, root-owned authorized key/helper, a Tailscale-source restriction and read-only ACLs on the backup directory/completed dumps. It installs Debian's `acl` package if absent. Existing SSH configuration, shell accounts, tunnels and backup retention are unchanged. The account has no sudo or Docker access. The forced command permits only `manifest` and `download <validated completed basename>`; it rejects symlinks, arbitrary paths/commands, PTYs and forwarding. In-progress archives remain private; the backup writer enables inherited read ACLs only after successful completion.

Then run:

```text
node scripts/backup-identity.mjs activate
node scripts/backup-identity.mjs verify
```

Activation streams and hashes an actual archive, checks the PGDMP header/size, tests rejected commands and forwarding, then runs the candidate configuration before replacing the laptop configuration. Failures retain the working old identity. A private prior-config copy supports rollback. Installer updates preserve an activated identity. The runtime keeps exactly one current verified OneDrive dump; the key/config/notification state stay outside OneDrive and Git.

## Checks and development hygiene

CI uses synthetic fixtures only: database access/full-schema dump and restore, hardening rollback at each boundary, reader command/path/symlink restrictions and backup/notification policy. `.vs/` is ignored for all checkouts. Jen's existing tracked workspace files remain untouched on `dev-jen`; when that work is explicitly integrated, remove those IDE files from the index while retaining local copies and all real editor work. Replication remains deferred.
