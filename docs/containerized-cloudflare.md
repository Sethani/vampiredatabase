# Dedicated Cloudflare connector (optional)

> Historical migration/rollback documentation. For the current Debian VPS procedure and merged-PR/manual deployment triggers, use [vps-migration.md](vps-migration.md). Runtime selectors, Tailscale/Portainer access and backup settings require operator confirmation.

Production cutover completed on 2026-12-02 in [runner deployment 46914305151](https://github.com/Sethani/vampiredatabase/actions/runs/46914305151). The selected mode is `tunnel-container`; public HTTPS is healthy, HTTP redirects preserve path/query, and a public request was observed through the dedicated connector's request counter. Web, API, database and connector publish no host ports. The original PostgreSQL volume and 11 users / 309 people / 37 schema migrations are preserved. The Windows Cloudflared service remains running for other projects.

The existing host-level tunnel and Certbot modes remain supported. This is a separate, optional production mode; it is not required for local development or synthetic testing. The existing production hostname is tantalum.sethani.nl.

## Prepare

1. Create a NEW remotely managed tunnel for VampireDatabase in Cloudflare. Do not reuse the Windows tunnel token: replicas must be able to reach the same origins. Keep the Windows connector running for other projects.
2. Store the new token in the production checkout's ignored .env (protected ACL, not shared with developers; preferably keep secrets outside OneDrive and use a protected deployment environment). Add TUNNEL_TOKEN=<dedicated token>. Optionally set CLOUDFLARED_IMAGE to a tested pinned image tag/digest; default is the tested 2026.11.2 image pinned by digest. Do not print resolved Compose configuration or container environment to logs.
   Use only the long encoded value after `--token` in Cloudflare's Docker installation command. Do not copy the full `docker run` command, the 36-character tunnel ID, or a masked value with asterisks. You do not need to start a second manual Docker container: the Compose service starts the connector after the token is saved. Once the connector is ready, Cloudflare can finish the published web route.
3. Keep all existing PROD_DB_PASSWORD, JWT_KEY_DIRECTORY, badge/backup paths and other production settings unchanged. Confirm backup and restore, and record the current route and production revision.
4. Verify Compose supports !reset using the following read-only command from the production checkout after integrating the code:
   `docker compose -p vampiredatabase-prod -f docker-compose.tunnel.yml -f docker-compose.tunnel-container.yml config --quiet`
   The override removes the web host-port mapping and adds an ingress network shared only by web and cloudflared; API/DB remain on the existing default network. Cloudflare token is required only when this override is selected.

## Cutover (requires owner approval)

For a transition without intentionally dropping the current route, stage the new connector while keeping the existing web container and its 8090 binding intact:

1. Integrate with a `[skip ci]` installation commit and keep `PROD_WEB_MODE=tunnel` until the route is ready.
2. From production, run `docker compose -p vampiredatabase-prod -f docker-compose.tunnel.yml -f docker-compose.tunnel-container.yml up -d --no-deps cloudflared`. Do not run `up` for web at this point.
3. Attach the current web container to `vampiredatabase-prod_tunnel-ingress` with alias `web` using `docker network connect --alias web vampiredatabase-prod_tunnel-ingress vampiredatabase-prod-web-1` if it is not already attached. This temporary attachment does not restart web or affect its existing network/port.
4. Check `docker exec vampiredatabase-prod-cloudflared-1 cloudflared tunnel --metrics 127.0.0.1:2000 ready`, then verify the private ingress can reach `http://web:80/api/health`.
5. The owner moves the public hostname to the dedicated tunnel with HTTP service `web:80`, no path filter, preserving the existing HTTPS redirect and cache/security rules. Verify public HTTPS before retiring the old loopback binding.
6. Select `PROD_WEB_MODE=tunnel-container` and deploy through the runner. Compose now reconciles the temporary attachment and removes the host port. Keep the Windows service running.

Avoid production pushes during this short staging window: the current tunnel mode removes an unselected connector as an orphan. After cutover, normal pushes manage it through tunnel-container mode.

The runner also reloads Nginx after deployment to refresh its cached API address and checks the actual Nginx API route in tunnel modes. A failed Nginx reload fails the job.

The general cutover requirements also apply:


- Integrating the code into production automatically deploys the current selected mode. Do not change PROD_WEB_MODE until ready. Keep PROD_DEPLOY_TRANSPORT=runner.
- In Cloudflare, arrange the new tunnel's route for tantalum.sethani.nl with service URL http://web:80 and no path restriction. The existing hostname cannot simultaneously point at two different tunnel IDs. Move the existing route/DNS during the cutover, not beforehand; preserve existing cache/security settings. Expect a brief outage while the new connector starts and the route moves.
- Set PROD_WEB_MODE=tunnel-container and manually run Deploy production (operation deploy). This selects the base tunnel file plus the container override, with the same project and persistent storage.
- Verify Cloudflare connector health, public HTTPS/login/refresh, expected records, badges, backups and lack of published origin port. Compose waits for cloudflared readiness, using its loopback-only metrics endpoint. This proves an edge connection, not public routing or application login; verify those independently. The connector runs with a read-only filesystem, no Linux capabilities and no privilege escalation.
- For a pre-cutover external test, use a separate isolated Compose project and synthetic or private test data with separate storage, a separate test tunnel/token and Access-protected hostname. Do not expose known sample credentials. Never run two different stacks with the same production tunnel token.

## Rollback

Set PROD_WEB_MODE=tunnel and deploy the current production revision. The original host loopback binding returns and the dedicated connector is removed by --remove-orphans. Move tantalum.sethani.nl back to the original Windows tunnel and its previous origin URL. Keep the Windows service and its token available throughout. Certbot rollback remains available per docs/cloudflare-tunnel.md. Never use down -v or delete the production database volume.

## Validation status

Reviewed against production 379e72f. All 27 mocked deployment scenarios and the read-only runner check pass on Windows, including Nginx reload failure. A synthetic stack was built and run with the container overlay and cloudflared scaled to zero: web publishes no host port, ingress can reach web/API, and ingress cannot resolve the API directly. No real tunnel token was used in that synthetic stack.

The pinned cloudflared 2026.11.2 image and its built-in readiness command were inspected. Production Compose validates quietly with the dedicated token from production .env; no token value was printed. The existing rotating dumps, runtime settings and badges were archived before a new backup was created. That fresh dump restored successfully in a network-isolated verifier with 11 users, 309 people and 37 schema migrations; SHA256 4D753C8BDC7B43CB2033FF38395136EA9E491D881893A822DE26B28A56FF587A.

The dedicated connector must be staged and ready before the owner moves the public route. Keep the Windows connector and current route available until then. Public login, route verification and the runner deployment complete the live cutover; internal readiness alone does not establish that the public route works.
