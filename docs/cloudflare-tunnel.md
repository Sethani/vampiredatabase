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
- Preserve push-to-production automatic deployment over the existing SSH transport (appleboy/ssh-action, PowerShell and sh). Owner is happy to retain SSH port forwarding and existing reachable SSH endpoint. Do not replace with a self-hosted runner or Cloudflare SSH as part of this migration.
- Existing deploy-prod.ps1 accepts -ComposeFile; deploy-prod.sh accepts COMPOSE_FILE. After validation, configure the production workflow to select docker-compose.tunnel.yml for both paths, preserving the existing vampiredatabase-prod project name and database volume. Keep the old deployment selectable for rollback. Validate native command failures propagate to CI. Do not change production workflow before validation or owner approval.
- The SSH endpoint is separate from the website tunnel: do not point the direct SSH action at a normal proxied Cloudflare website hostname. If production remains on a laptop whose LAN IP changes, direct SSH forwarding may still need updating; this migration solves the web-port problem, not SSH mobility.
- Eventually production may move to dedicated hosting or a home server. Keep hostname and hosting machine independent; use a connector on the actual hosting machine. Separate projects can have independent routes and ports. Do not require the initiative tracker or other projects to share the database deployment.
- Keep existing web forwarding until public HTTPS, login, backups and automatic deployment are verified; then remove only obsolete HTTP/HTTPS forwards. Leave SSH and gaming forwards alone.

## Codex follow-up checklist
- Validate Compose and Nginx syntax, build and run with synthetic data.
- Verify API routing, login, refresh cookie Secure behavior, logout, CSRF/origin handling, permissions, badge upload, and application URLs under external HTTPS. Audit Quarkus proxy settings; trust forwarded headers only from the actual proxy and don't rely on client-supplied IP headers for authorization.
- Verify scheduled backup creation and restoration. Review existing default DB credentials and committed JWT signing key; move production secrets to runtime configuration and rotate keys separately with owner approval.
- Test HTTPS-only external traffic and confirm origin port is not exposed to LAN/WAN.
- Before a real migration, take and verify an off-host database backup, preserve the existing Compose project name and postgres-data volume, and identify any bind-mounted persistent data. Stop old web/Certbot only when ready; don't use down -v. Confirm legacy migration setting explicitly. Preserve existing database credentials until a coordinated rotation.
- Keep existing production workflow/scripts unchanged for now. After testing, propose changes to deploy-prod scripts and workflow for the new mode, with rollback instructions. Do not merge to production or trigger deployment without owner approval.
- If the application moves to dedicated hosting, install a connector there and repoint the published hostname only after the new instance and migrated database are verified.

## Status
Configuration prepared from dev-ben's existing production Compose/Nginx files. Not built or runtime-tested by ChatGPT; no DNS changes or production deployment performed.
