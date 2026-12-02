# Cloudflare Tunnel deployment — development handoff

## Goal
Use the existing host-level cloudflared connector and sethani.nl for external HTTPS without local TLS certificates or port forwarding. Keep current production and CI deployment unchanged until validated. The proposed public hostname is vampire.sethani.nl; confirm with owner before publishing.

## Added files
- docker-compose.tunnel.yml: standalone alternative to production Compose. Retains API, PostgreSQL, backup, badge storage and secure refresh cookies. Nginx is bound to 127.0.0.1:8090 by default (TUNNEL_WEB_PORT overrides it). No Certbot service or certificate mounts.
- docker/nginx/tunnel.conf: HTTP-only origin, production frontend and API routes, forwarded HTTPS scheme. Does not expose development Swagger routes.
- This document: instructions and outstanding validation.

## Safe development test
First validate syntax with:
```powershell
docker compose -f docker-compose.tunnel.yml config --quiet
```
For a separate test stack, use a separate project name and preferably a separate checkout with synthetic data; project names isolate named volumes but not bind-mounted frontend badges or backups. Do not mount or overwrite production data. Before starting, verify port 8090 is available.
```powershell
docker compose -p vampire-tunnel-test -f docker-compose.tunnel.yml up -d --build
curl.exe -I http://127.0.0.1:8090/
```
Legacy import defaults to false deliberately. Confirm clean schema initialization and test users using the existing seed mechanism, not production personal data. HTTP-only local login may not work with secure cookies: validate login via external HTTPS.

## Cloudflare dashboard
After the domain becomes active, create a published application route on the existing connector:
- Hostname: vampire-test.sethani.nl for testing (final hostname subject to owner approval)
- Type: HTTP
- URL: 127.0.0.1:8090 (only if connector runs on the same host, outside Docker)
- No path filter
Protect the test hostname with Cloudflare Access before publishing it, and verify that unauthenticated requests are denied. Keep app authentication and authorization independent from Access.
Enable HTTPS redirects at Cloudflare and bypass edge caching for /api/* and authenticated responses. Do not enable a blanket Cache Everything rule.
Never commit tunnel tokens or credentials. If cloudflared runs inside Docker instead, use a shared private Docker network and web:80 rather than host loopback.

## Confirmed owner requirements (2026-12-02)
- The purpose is to eliminate repeated HTTP/HTTPS router port-forwarding changes, both when multiple projects run simultaneously and when the laptop changes between docked Ethernet and Wi-Fi (different LAN IPs). The host-level connector must target loopback, not a changing LAN IP. Expect automatic reconnection after network changes, not uninterrupted connections.
- sethani.nl is registered; Cloudflare nameserver activation was pending at last report. A Windows host-level tunnel is already installed and connected. Do not assume DNS or public routing has been tested.
- Keep dev-ben and dev-jen independently usable on separate PCs. Existing local Compose, localhost login, sample users, fake data, non-Secure development refresh cookies, and testing workflow must remain unchanged. No cloudflared, Cloudflare account, or public DNS needed for local application functionality.
- Preserve push-to-production automatic deployment. Owner now wants to migrate SSH deployment to the repository-scoped Windows self-hosted runner, separately and BEFORE switching the website to Cloudflare. Keep existing SSH deployment selectable as rollback.
- The optional runner workflow on dev-ben mirrors the existing checkout and Compose deployment procedure with explicit exit-code checks. It defaults to the existing docker-compose.prod.yml and preserves the vampiredatabase-prod project name. The old SSH scripts and workflow steps are retained. The transport and website mode are independent repository variables; see staged migration below.
- The old SSH fallback uses its existing direct endpoint. Do not point it at a proxied Cloudflare website hostname. The self-hosted runner uses outbound connectivity and does not depend on the laptop's LAN address.
- Eventually production may move to dedicated hosting or a home server. Keep hostname and hosting machine independent; use a connector on the actual hosting machine. Separate projects can have independent routes and ports. Do not require the initiative tracker or other projects to share the database deployment.
- Keep SSH forwarding until a successful runner deployment is verified. Keep HTTP/HTTPS forwarding until Cloudflare HTTPS, login, backups and automatic deployment are separately verified. Leave unrelated gaming forwards alone.

## Staged runner migration (before Cloudflare DNS activation)

The workflow .github/workflows/deploy-production.yml on dev-ben now has two deployment transports. Existing SSH remains the default. Runner mode uses the existing production checkout (not the runner's _work directory) and requires the self-hosted, Windows and vampire-prod labels. It checks Git authentication, Docker access and the original Compose configuration. No repository secrets or tokens are committed.

1. Check that the runner is Idle and has the vampire-prod label. Restrict access to trusted developers and protect production; labels are routing, not authorization. Do not run untrusted PRs on the production runner.
2. With the owner's approval, integrate only the staged workflow change into production (commit d0efeb0675e70e5bab239b413f6add4c4ab729b6). Do not merge unrelated dev-ben work merely to install the workflow. The push still triggers the existing SSH deployment if PROD_DEPLOY_TRANSPORT is unset.
3. In Actions > Deploy production > Run workflow, choose production and check-runner. This job does not fetch into or reset the checkout, rebuild containers, or modify the database. It checks access to the existing PROD_REPO_PATH secret, private Git origin, Docker daemon and Compose configuration. Fix service-account permissions and Git credentials if necessary. Do not disable Git safety checks globally or run as administrator just to bypass permissions.
4. After the check passes, go to Settings > Secrets and variables > Actions > Variables. Set PROD_DEPLOY_TRANSPORT to runner. Leave PROD_WEB_MODE unset (or certbot). The existing PROD_REPO_PATH secret remains required.
5. Manually run Deploy production with operation deploy on production. Confirm a successful job, container health, existing website login and persistent database. Subsequent production pushes deploy automatically through the runner. No DNS activation or tunnel configuration is needed.
6. Only after verifying this stage, remove SSH port forwarding if no other service needs it. For rollback, restore SSH reachability and unset PROD_DEPLOY_TRANSPORT; old SSH credentials and scripts remain supported.
7. Later, after the separate Cloudflare deployment has been validated and docker-compose.tunnel.yml and docker/nginx/tunnel.conf are present on production, set PROD_WEB_MODE=tunnel and deploy again. Keep the same Compose project name and backup before cutover. Unset PROD_WEB_MODE or set certbot to return to the original web deployment. Restore the necessary router forwards before rolling back public access.

The runner workflow has not been executed. The Windows service account may lack Docker Desktop access or private Git credentials. Docker Desktop must be running. Do not expose production data just to test the runner.

## Codex follow-up checklist
- Validate Compose and Nginx syntax, build and run with synthetic data.
- Verify API routing, login, refresh cookie Secure behavior, logout, CSRF/origin handling, permissions, badge upload, and application URLs under external HTTPS. Audit Quarkus proxy settings; trust forwarded headers only from the actual proxy and don't rely on client-supplied IP headers for authorization.
- Verify scheduled backup creation and restoration. Review existing default DB credentials and committed JWT signing key; move production secrets to runtime configuration and rotate keys separately with owner approval.
- Test HTTPS-only external traffic and confirm origin port is not exposed to LAN/WAN.
- Before a real migration, take and verify an off-host database backup, preserve the existing Compose project name and postgres-data volume, and identify any bind-mounted persistent data. Stop old web/Certbot only when ready; don't use down -v. Confirm legacy migration setting explicitly. Preserve existing database credentials until a coordinated rotation.
- The staged workflow is prepared on dev-ben only. Validate runner permissions and deployment independently before enabling tunnel mode. Do not merge to production or trigger deployment without owner approval.
- If the application moves to dedicated hosting, install a connector there and repoint the published hostname only after the new instance and migrated database are verified.

## Status
Configuration prepared from dev-ben's existing production Compose/Nginx files. Not built or runtime-tested by ChatGPT; no DNS changes or production deployment performed.
