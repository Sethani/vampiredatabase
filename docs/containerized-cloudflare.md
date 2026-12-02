# Dedicated Cloudflare connector (optional)

The existing host-level tunnel and Certbot modes remain supported. This is a separate, optional production mode; it is not required for local development or synthetic testing. The existing production hostname is tantalum.sethani.nl.

## Prepare

1. Create a NEW remotely managed tunnel for VampireDatabase in Cloudflare. Do not reuse the Windows tunnel token: replicas must be able to reach the same origins. Keep the Windows connector running for other projects.
2. Store the new token in the production checkout's ignored .env (protected ACL, not shared with developers; preferably keep secrets outside OneDrive and use a protected deployment environment). Add TUNNEL_TOKEN=<dedicated token>. Optionally set CLOUDFLARED_IMAGE to a tested pinned image tag/digest; default is cloudflare/cloudflared:latest. Do not print resolved Compose configuration or container environment to logs.
3. Keep all existing PROD_DB_PASSWORD, JWT_KEY_DIRECTORY, badge/backup paths and other production settings unchanged. Confirm backup and restore, and record the current route and production revision.
4. Verify Compose supports !reset using the following read-only command from the production checkout after integrating the code:
   `docker compose -p vampiredatabase-prod -f docker-compose.tunnel.yml -f docker-compose.tunnel-container.yml config --quiet`
   The override removes the web host-port mapping and adds an ingress network shared only by web and cloudflared; API/DB remain on the existing default network. Cloudflare token is required only when this override is selected.

## Cutover (requires owner approval)

- Integrating the code into production automatically deploys the current selected mode. Do not change PROD_WEB_MODE until ready. Keep PROD_DEPLOY_TRANSPORT=runner.
- In Cloudflare, arrange the new tunnel's route for tantalum.sethani.nl with service URL http://web:80 and no path restriction. The existing hostname cannot simultaneously point at two different tunnel IDs. Move the existing route/DNS during the cutover, not beforehand; preserve existing cache/security settings. Expect a brief outage while the new connector starts and the route moves.
- Set PROD_WEB_MODE=tunnel-container and manually run Deploy production (operation deploy). This selects the base tunnel file plus the container override, with the same project and persistent storage.
- Verify Cloudflare connector health, public HTTPS/login/refresh, expected records, badges, backups and lack of published origin port. The runner's internal web/API check does not prove external connector health. Verify independently.
- For a pre-cutover external test, use a separate isolated Compose project and synthetic or private test data with separate storage, a separate test tunnel/token and Access-protected hostname. Do not expose known sample credentials. Never run two different stacks with the same production tunnel token.

## Rollback

Set PROD_WEB_MODE=tunnel and deploy the current production revision. The original host loopback binding returns and the dedicated connector is removed by --remove-orphans. Move tantalum.sethani.nl back to the original Windows tunnel and its previous origin URL. Keep the Windows service and its token available throughout. Certbot rollback remains available per docs/cloudflare-tunnel.md. Never use down -v or delete the production database volume.

## Validation status

Proposed changes based on the current production branch. Mocked deployment tests have been extended but not executed by ChatGPT; run python scripts/test-deployment.py on Windows with PyYAML and PowerShell installed. Validate Compose with a dummy token and isolated environment before live cutover. No live token, DNS, deployment or application changes have been performed by ChatGPT.
