# Staged runner and Cloudflare migration

> Historical migration/rollback documentation. For the current Debian VPS procedure and merged-PR/manual deployment triggers, use [vps-migration.md](vps-migration.md). Runtime selectors, Tailscale/Portainer access and backup settings require operator confirmation.

Updated 2026-12-02. Development checkout: `C:\code\vampiredatabase` (`dev-ben`). Production checkout: `C:\Users\Laptop\OneDrive\code\vampiredatabase` (`production`).

Production is live at **https://tantalum.sethani.nl**, using either the Windows connector (`tunnel`, HTTP 127.0.0.1:8090) or the [dedicated container connector](containerized-cloudflare.md) (`tunnel-container`, private HTTP web:80 with no published origin port). Check the Actions PROD_WEB_MODE variable for the active connector mode. Both owner-approved stages passed: [runner with Certbot](https://github.com/Sethani/vampiredatabase/actions/runs/46877529676), then [Cloudflare cutover](https://github.com/Sethani/vampiredatabase/actions/runs/46878277828). [PR #17](https://github.com/Sethani/vampiredatabase/pull/17) is merged. The owner confirmed normal login, existing data and badges. Actions use `PROD_DEPLOY_TRANSPORT=runner` and `PROD_WEB_MODE=tunnel` or `tunnel-container`; normal pushes to production deploy automatically. This documentation/test-tools commit deliberately exercises that normal push trigger; inspect its associated [Actions run](https://github.com/Sethani/vampiredatabase/actions/workflows/deploy-production.yml).

The original production containers were found stopped for seven days and were restarted from their existing images after database backup verification. The original HTTPS origin at sethani.ddns.net returned 200. The database still has 11 users, 309 people and 37 schema migrations. Cloudflare DNS and HTTPS for tantalum.sethani.nl are responding, with the homepage and API health returning 200. The owner configured the route to HTTP 127.0.0.1:8090. The hostname-specific wildcard redirect was externally verified: both the homepage and /api/health?migration_probe=1 return 301 to the corresponding HTTPS URL with path and query preserved.

A stopped-volume read-only copy was started without networking, dumped, restored into a separate verification database and count-checked. The dump and badges are preserved in `C:\Users\Laptop\OneDrive\VampireMigrationBackups\2026-12-02`, outside normal retention; the dump SHA256 is `8CAFA53C482AAFCDEE001AE035CBDCC0FD936AE2CA252C9828311F39E37AFA00`. The post-cutover dump was also restored and count-checked: `production-after-cutover.dump`, SHA256 `3A12B0BD4CC00CCACF2FCF84A63B616F90D5EDA8A0E6B99516FBA21817DE3D21`. The owner also explicitly authorized private-key and runtime-configuration backups in this folder.

The original `vampiredatabase-prod-20261018-031500.dump` and `vampiredatabase-prod-20261122-031500.dump` files were rotated out by the existing two-dump retention when deployment backups ran; they were not separately archived first. Current verified pre/post-migration snapshots are preserved outside that rotation. If the older historical recovery points are needed, check OneDrive on the web > Recycle Bin, restore those files if available, then move them to the migration archive before another backup rotation. Local restoration and copied hashes are verified; completed OneDrive upload is not independently verified.

Docker Desktop denies its engine pipe to NETWORK SERVICE. The owner ran `scripts/install-desktop-runner-task.ps1` as Administrator: the old runner service is stopped/disabled and the `VampireDatabaseProductionRunner` scheduled task runs with a limited interactive token as the Desktop user. Keep that user signed in and Docker Desktop running. The task starts at that user's logon and stores no password. The installer compiles scripts/desktop-runner.cs into DesktopRunner.exe in the runner directory and uses that GUI executable directly as the task action. It launches the listener without PowerShell or cmd, keeps the listener console hidden, preserves update/retry behavior, and captures output in _diag/desktop-runner.stdout.log and desktop-runner.stderr.log. Temporary NETWORK SERVICE ACL grants have been removed. Do not solve this by exposing an unauthenticated Docker TCP port or granting the runner administrator/SYSTEM privileges. See [Docker's pipe permission model](https://docs.docker.com/desktop/setup/install/windows-permission-requirements/).

## Phase 1: runner transport, existing Certbot website

The production-push trigger remains enabled in the prepared workflow. `PROD_DEPLOY_TRANSPORT=runner` selects the Windows runner with labels `self-hosted`, `Windows`, `vampire-prod`. Unset or `ssh` selects the existing SSH fallback. `PROD_WEB_MODE` unset or `certbot` uses **docker-compose.prod.yml** (the original TLS/proxy setup, plus the Phase 2 optional runtime key mount for safe rollback). Transport and website mode are independent; tunnel mode requires runner transport. Invalid selector values fail validation.

Runner deployments operate in `PROD_REPO_PATH`, never the runner `_work` directory. They verify the production branch, Git authentication and Docker access; reject tracked checkout changes and superseded workflow revisions; require the existing `vampiredatabase-prod_postgres-data` volume; create a backup through the running backup service before resetting Git; validate Compose; deploy the triggering SHA; and check API readiness. Failure stops subsequent operations. A failed readiness check reports failure but does not automatically undo application/schema changes.

`check-runner` does not fetch, reset, rebuild, back up, or alter containers/data. Its Docker check confirms access, not production volume existence or a successful production deployment. Git may refresh local index metadata. Mock tests do not establish service-account permissions.

### Repeat runner setup on another host (completed on this host)

1. Review and approve the Phase 1 changes. Integrate **only** `.github/workflows/deploy-production.yml` and `scripts/deploy-prod.ps1` for the runner transition; do not merge unrelated application or tunnel changes. The earlier handoff commit alone does not include the fixes in this working tree. Prepare the final reviewed changes as a dedicated commit/PR.
2. Before that approved integration, temporarily disable **Deploy production** in GitHub Actions (workflow menu > Disable workflow). Otherwise the integration push itself deploys through SSH when the transport variable is unset. Freeze production pushes for this short setup window. Re-enable the workflow immediately after integration; re-enabling alone does not deploy. This preserves automatic deployment after setup while allowing the read-only check first.
3. Settings > Actions > Runners: verify the repository-scoped runner is online/Idle and add `vampire-prod` if absent. The local service `actions.runner.Sethani-vampiredatabase.vampiredatabase-production` was observed Running. Labels route jobs; they do not authorize code. Restrict repository write access and protect `production`; never schedule untrusted PR code on this runner. If the repository is public, isolate/restrict this runner before enabling it.
4. Settings > Secrets and variables > Actions: verify `PROD_REPO_PATH` is the OneDrive production checkout above. Retain all `PROD_SSH_*` secrets and `PROD_DEPLOY_MODE`. Set `PROD_SSH_HOST_FINGERPRINT` to the server SHA256 host-key fingerprint obtained directly from the trusted server (for example `ssh-keygen -lf C:/ProgramData/ssh/ssh_host_ed25519_key.pub -E sha256`); do not establish trust from an unverified remote key scan. The SSH action accepts the existing fallback without it, but host authenticity is not pinned until this secret is set. Keep `PROD_WEB_MODE` unset. Do not copy production data into the runner workspace.
5. In Windows Services, inspect the runner's **Log On** account. That account needs read/write access to the production checkout and its bind-mounted badges/backups, Git and Docker CLI on PATH, and access to the intended Docker daemon/context. Docker Desktop must be running in its supported account/session. Use a least-privilege dedicated account; do not disable Git safety globally or switch to administrator to hide permission problems. The workflow scopes Git safe-directory trust to this exact checkout and uses its short-lived read-only GITHUB_TOKEN for this repository; no saved Git credentials or global safety bypass is needed. Do not embed tokens in Git remote URLs.
6. Actions > Deploy production > Run workflow: choose branch `production`, operation `check-runner`. Correct account permissions/credentials until it passes. This is the first actual runner-account validation and needs no DNS activation. Verify `docker context show` under that account targets the existing production engine.
7. Under the same account, inspect production read-only: `docker compose -p vampiredatabase-prod -f docker-compose.prod.yml ps`, `docker volume inspect vampiredatabase-prod_postgres-data`, and the database container's mounts. Verify this is the existing database volume and that badges and backups resolve inside the **OneDrive** checkout. If the actual project/volume differs, stop and reconcile it; do not rename a project or create an empty replacement volume. The existing stopped production containers and their mount labels were inspected and matched the OneDrive checkout; they have since been restarted.
8. Create a fresh production backup using `docker compose -p vampiredatabase-prod -f docker-compose.prod.yml exec -T backup /opt/vampiredatabase/backup/run-backup.sh`. Copy the dump, badge directory and necessary protected runtime configuration to an **off-host** destination. Verify restoration in a separate isolated database, never over production. Cron retains only two dumps by default; an off-host cutover snapshot must not depend on that retention folder. Record current commit, container images, Compose project, mounts and website behavior.
9. Set Actions repository variable `PROD_DEPLOY_TRANSPORT=runner`. With explicit deployment approval, manually run operation `deploy` on `production`. Verify the job, existing HTTPS website/login, expected database records, badges and backup output. All later pushes to `production` automatically use the runner. No Cloudflare change is involved.
10. Keep SSH forwarding until this succeeds. Keep HTTP/HTTPS forwarding throughout Phase 1. Leave unrelated gaming/project forwards unchanged. Optional SSH-forward removal comes only after verification and must be reversible.

### Phase 1 rollback

Restore SSH reachability to its existing **direct** endpoint, unset `PROD_DEPLOY_TRANSPORT` or set `ssh`, and leave `PROD_WEB_MODE` unset/`certbot`. Manually deploy only with approval. Keep the existing SSH credentials and scripts. Do not use a proxied Cloudflare website hostname as the SSH endpoint. If application changes need reverting, revert them on `production` and deploy that new commit; the runner refuses rerunning an older workflow against a newer branch tip. A transport rollback does not roll back database migrations.

## Phase 2: live tunnel deployment

`docker-compose.tunnel.yml` is standalone; do not combine it with production Compose. It keeps the same service names, DB user/name, `postgres-data` volume and default badge/backup bind paths. Under project `vampiredatabase-prod`, those resolve to the original production storage. The database and API publish no host ports. Only `127.0.0.1:${TUNNEL_WEB_PORT:-8090}` is published. There are no certificate mounts or Certbot service. Web readiness checks the API; PostgreSQL has a readiness check.

Tunnel mode requires runtime configuration in the production checkout's ignored `.env` (restrict its Windows ACL to administrators and the deployment account). Append these values; retain the existing DOMAIN/LETSENCRYPT_EMAIL and other configuration for Certbot rollback:

```dotenv
# Use the EXISTING database password. Changing this does not change an initialized DB password.
PROD_DB_PASSWORD=<existing production password>
# Private directory outside Git and preferably outside OneDrive; contains the two PEM files.
JWT_KEY_DIRECTORY=C:/protected/vampire-jwt
TUNNEL_WEB_PORT=8090
APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START=false
# Only override these if they point to the existing persistent locations:
# BADGE_DATA_PATH=./frontend/badges
# BACKUP_DATA_PATH=./backups
```

Generate a unique RSA key pair **only as part of an approved production key rotation**. With the JDK installed, `java scripts/GenerateDevJwtKeys.java C:/protected/vampire-jwt` creates `privateKey.pem` and `publicKey.pem` if both are absent. Protect the directory ACL and back it up securely. Do not copy the synthetic keys or the committed signing key into production runtime storage. A new signing key invalidates existing access tokens; plan logout/re-login and assess refresh-token revocation if the old key may have been used maliciously. Local modes retain existing key defaults. The Phase 2 Certbot configuration also mounts JWT_KEY_DIRECTORY when provided, so a web-mode rollback preserves the rotated signing key. Without that setting it uses the original resource keys. Tunnel mode requires the external key directory. A unique production key pair was generated under `C:/Users/Laptop/AppData/Local/VampireDatabase/production-jwt` and is activated by tunnel deployment. The existing PostgreSQL password was preserved.

The origin Nginx fixes the upstream HTTPS scheme, strips `Forwarded` and forwarded host/port headers, replaces the client-supplied forwarding chain, rejects cross-site/foreign-Origin API requests, adds API `no-store`, and blocks `/q/`. Quarkus in tunnel mode accepts only X-Forwarded headers from the `web` service. This uses service DNS to avoid a fixed Docker subnet; the lookup cost is acceptable here. Client IP headers are not used for authorization; logged addresses at the origin may identify the connector/Docker gateway rather than the real visitor. See [Quarkus proxy guidance](https://quarkus.io/guides/http-reference/#reverse-proxy).

### Repeat the isolated local validation

From the development checkout, with Docker running, Java 25 and Python installed:

```powershell
java scripts/GenerateDevJwtKeys.java target/tunnel-test-keys
$env:PROD_DB_PASSWORD='synthetic-test-only'
$env:JWT_KEY_DIRECTORY='./target/tunnel-test-keys'
$env:TUNNEL_WEB_PORT='8090' # choose another free port if needed
# This exact project and override isolate badges, backups AND the database.
docker compose -p vampire-tunnel-validation -f docker-compose.tunnel.yml -f docker-compose.tunnel-test.yml config --quiet
docker compose -p vampire-tunnel-validation -f docker-compose.tunnel.yml -f docker-compose.tunnel-test.yml up -d --build --wait --wait-timeout 180
python scripts/validate-tunnel.py
# Optional local TLS cookie validation requires cryptography:
# python -m pip install cryptography
python scripts/validate-tunnel-https.py
# Deployment control-flow tests require PyYAML (python -m pip install PyYAML if missing).
python scripts/test-deployment.py
# Stop only the synthetic project. Keep its volumes for inspection.
docker compose -p vampire-tunnel-validation -f docker-compose.tunnel.yml -f docker-compose.tunnel-test.yml down
```

The test override seeds only fake data/sample users, uses named test volumes instead of production bind mounts, and schedules backups every minute for validation. **Never use it in production or publish this test stack.** Its known sample passwords are deliberately test-only. Never use `down -v`, volume pruning, or `docker system prune` on production. The smoke test restores to a second database inside the isolated test container, verifies row/migration counts, then drops only that restored test database. It manually sends Secure cookies over loopback HTTP to exercise server behavior; this is **not** a browser HTTPS validation. The separate `validate-tunnel-https.py` script adds a short-lived self-signed local TLS proxy and a certificate-verifying cookie jar, testing automatic Secure-cookie refresh, HTTP suppression and logout without DNS. Its temporary listener binds only loopback and stops on completion; test certificates stay under ignored `target/`.

### Local development for Ben and Jen

Both keep their own checkout/branch, local sample-user folder and synthetic data; Cloudflare is unnecessary. Existing `docker-compose.dev.yml` and `docker-compose.test.yml` retain seed settings, sample-user imports, ephemeral DB storage and non-Secure local refresh cookies. Default URLs remain `http://localhost:8085` and `http://localhost:8086`. Ports now bind only to loopback and can be overridden with `DEV_WEB_PORT`, `DEV_DB_PORT`, `TEST_WEB_PORT`, `TEST_DB_PORT`. Use distinct Compose project names for simultaneous projects, e.g. `docker compose -p vampire-ben -f docker-compose.dev.yml up -d --build`. Named projects alone do not isolate bind mounts: separate checkouts or explicit separate storage are needed. Separate PCs can keep the same default ports.

### Repeat cutover on another host and external checks

1. Verify Cloudflare marks `sethani.nl` Active; leave Theory7 registration intact. The Windows `Cloudflared` service was observed Running, but that does not prove DNS/route readiness.
2. Configure Cloudflare Access for `vampire-test.sethani.nl` **before** publishing a test application, with an explicit allow policy. Use a private test dataset with unique credentials, not the sample-user stack above. The owner confirmed the production hostname as **`tantalum.sethani.nl`**. Cloudflare Access is optional for production and must not be added as an extra user login unless requested.
3. On the existing host-level connector create an HTTP published route to `127.0.0.1:<unique project port>` with no path filter. Never target a LAN address. Enable edge HTTPS redirect and bypass caching for `/api/*` and authenticated content; do not enable blanket Cache Everything. Verify anonymous Access denial, then app login/refresh/logout, role restrictions, Origin rejection, badge upload and application links in a real browser over HTTPS. Access does not replace app authentication.
4. Verify the origin port cannot be reached from another LAN device or WAN. Keep each project's own loopback port and hostname; no shared application/database is required. Test reconnecting after Ethernet/Wi-Fi changes. Tunnel and runner outbound connections should reconnect; existing live connections can drop. No router HTTP/HTTPS forwarding is needed for the eventual tunnel route.
5. With separate cutover approval, integrate the reviewed Phase 2 files (tunnel Compose/Nginx, runtime JWT settings, badge permission fix; dev/test/test-tool changes may stay independent). Configure protected runtime keys and the existing DB password, verify legacy-import choice explicitly, and take/restore-check a new off-host backup including badges. Verify resolved mount paths and existing volume with `config --quiet` and targeted inspect commands; do not print resolved secret-bearing configuration into logs.
6. Only after the independent runner and test-hostname checks pass, set `PROD_WEB_MODE=tunnel` and deploy with approval. Keep project `vampiredatabase-prod`. `--remove-orphans` stops the old Certbot service, but does not delete its named volumes; Nginx is replaced and 80/443 host bindings are released. Brief downtime is possible. Verify production HTTPS, login, existing records, uploads and scheduled backups before removing website router forwards.
7. Tunnel rollback: restore original router 80/443 forwarding and direct website DNS as needed, set `PROD_WEB_MODE=certbot` (or unset), and deploy with approval using the same project/DB volume. Retained certificate volumes are reused; check certificate validity/renewal and the original hostname. If using SSH transport too, restore its direct endpoint and forwarding. Do not roll back DB schemas by restoring an old database unless a separately reviewed recovery requires it.
8. Later hosting moves require a connector on the actual new host, verified database/badge migration and backup restore, then hostname repointing. The hostname is independent of host/LAN address.

## Validation evidence and security review

Validated on 2026-12-02 in `C:\code` only:

- Production, tunnel + synthetic override, dev and test Compose syntax; API image built with Java 25; Nginx `nginx -t`; healthy synthetic tunnel startup.
- Homepage/API routing, hidden OpenAPI, unauthorized admin denial, authorized admin access, login, Secure/HttpOnly cookie attributes, refresh rotation/reuse rejection, logout/revocation, foreign-Origin and cross-site denial, no-store responses, spoofed forwarding headers accepted without disrupting routing.
- Local TLS test passed with certificate validation and a real cookie jar: same-origin login, automatic Secure-cookie refresh, no HTTP cookie transmission, logout cookie removal. This still does not verify the public Cloudflare edge or real browser behavior.
- Actual multipart badge upload and static retrieval. Found/fixed copied multipart files retaining Linux 0600 permissions, which prevented Nginx reads; stored public badges now use 0644 on POSIX filesystems, with Windows handling unchanged.
- Fake users and at least 40 fake people; minute-scheduled backup creation observed in logs; custom-format dump restored into an isolated second database with matching user/person/migration counts. Production cron remains unchanged (Sunday 03:15 in the container timezone, UTC unless configured; two dumps retained by default).
- Concurrent dev/test/tunnel hosting at 18085/18086/8090 with distinct project storage, dev/test DB ports 15432/15434; both local logins succeeded with non-Secure development refresh cookies.
- Windows bind-mount chmod verified independently in an isolated target directory; production and tunnel Compose resolve identical database, badge, backup and JWT mounts for rollback.
- Mocked runner control flow: 16 scenarios across certbot/tunnel, covering successful exact-SHA deploy, failed fetch, dirty checkout, superseded SHA, missing production volume, failed backup/config/up, plus read-only check behavior. PowerShell script syntax and Git whitespace checks passed. Synthetic stacks were stopped after validation; their named volumes remain for inspection.

Review limitations and remaining work:

- The existing committed JWT private key is compromised by definition for anyone with repository access. Tunnel mode requires external unique keys; the approved cutover rotates to those keys, and the Phase 2 Certbot rollback configuration preserves them. Default production DB credentials likewise remain unchanged to preserve access. Changing an environment password alone does not rotate PostgreSQL credentials.
- The original Certbot renewal watcher reloads on certificate presence changes, not on every renewal. Review its renewal/reload behavior separately while retaining the existing Phase 1 configuration. Certificate volumes are preserved through tunnel cutover.
- Real runner access and both actual deployment stages passed. Public HTTPS routing, no-store API responses, hidden OpenAPI, unauthorized admin/login/refresh rejection, foreign-Origin denial and spoofed-forwarding request handling passed. The owner confirmed real browser login, existing data and badges. Public HTTP-to-HTTPS redirection preserves path/query. Both original certificate volumes and the production PostgreSQL volume remain. An independent LAN/WAN origin-port probe and an Ethernet/Wi-Fi switch test were not performed; do those only when a brief connectivity interruption is acceptable. No Cloudflare Access policy was added to production, so users retain the normal application login.
- Nginx/Quarkus runtime tests do not prove every spoofed header is ignored; the forwarding trust boundary is also reviewed in configuration. Application-wide auth/security auditing was outside this migration; Origin protection here is at the tunnel ingress, with CORS disabled and API/DB ports unpublished.
- SSH fallback is retained; the PowerShell script now checks native exit codes and Compose syntax rather than continuing after failed Git commands. The existing remote hard reset behavior remains, so review checkout changes before a rollback.
