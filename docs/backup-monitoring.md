# Independent backup heartbeats (#61)

Hosted Healthchecks.io monitors two independent signals and emails both maintainers on failure/recovery. The VPS and laptop need only outbound HTTPS; no new database/SSH permissions, exposed ports, tunnels or inbound monitoring services are needed. Monitoring is disabled until explicitly configured. Normal backups keep working when monitoring is unavailable.

## Provider configuration

Create a Healthchecks project for Vampire Database, invite the second maintainer using a separate account, and enable verified email destinations for both recipients on both checks. Do not distribute a management API key to the machines. Use standard UUID ping URLs and restrict accepted ping methods to POST. Leave repeated reminders disabled.

| Check | Schedule | Grace | Result |
| --- | --- | --- | --- |
| VPS daily backup | Cron `15 3 * * *`, UTC | 2 hours | A missed daily completion alerts at 05:15 UTC. |
| Laptop verified copy | Simple, period 8 hours | 160 hours | Alert after seven days without a qualified heartbeat. |

The seven-day absence threshold accommodates a long weekend with the laptop off. **Source freshness remains 36 hours:** a running laptop with stale data does not send success. A verified unchanged current archive does send success. VPS monitoring independently detects a missing daily backup sooner.

These heartbeats do not prove OneDrive cloud synchronization or full restore validity. Quarterly restore-drill monitoring is outside V1. Preserve the existing one-current-dump policy, local Windows notifications, restricted `vd-backup` SSH identity and recovery material.

## Secret handoff

Store one ping URL per file in protected `%LOCALAPPDATA%/VampireDatabaseBackup/monitoring/vps.url` and `laptop.url`. Keep both files outside Git/OneDrive. Never paste the URLs into chat, issues, logs, command arguments or screenshots. The URL itself is a bearer credential. A UUID URL on `https://hc-ping.com/` is required; credentials, alternate hosts, query strings, event suffixes and redirects are rejected.

On the VPS the operator writes only `secrets/monitoring/vps.url` (0600, parent 0700), then enables the ignored `.backup-monitoring-active` marker. `compose-vps.sh` adds the monitoring overlay only when this marker exists. The URL is mounted read-only into the backup container as a Compose secret, never placed in its environment. The sender passes the URL through curl stdin, suppresses diagnostics/response bodies and requires HTTP 200. Its total timeout is ten seconds with no retries. TLS verification stays enabled. Only cron supplies `--scheduled`; normal operator/deployment backups never ping the daily check.

## Installation and activation

Implement/review on dev-ben, integrate through Testing, and obtain explicit owner approval for the Production release. Do not run these live steps from CI.

1. Deploy the reviewed backup image, cron flag, helper and optional Compose overlay through the normal approved release. Default monitoring remains off.
2. Update the installed laptop runtime without adding a heartbeat pointer yet:

   ```powershell
   ./scripts/install-offsite-backup-task.ps1 -TailscaleAddress 100.70.15.54 -HostKeyAlias 77.216.225.185
   ```

3. Run `node scripts/backup-monitoring.mjs activate-laptop`. It validates the private URL, exercises a candidate backup configuration and confirms delivery from a fresh, size/header/SHA-256-verified copy before promoting that configuration. Failure retains the previous configuration. Subsequent task-installer updates preserve the heartbeat pointer and restricted SSH identity.
4. Run `node scripts/backup-monitoring.mjs activate-vps --apply-production`. It validates the daily UTC schedule and released code, writes the secret/marker, verifies the rendered model leaves every other service, volume and network unchanged, and recreates only backup. Errors restore prior secret/marker state and backup configuration. This does **not** make a fake scheduled heartbeat; wait for the next real cron completion.
5. Inspect `node scripts/backup-monitoring.mjs status` and `status-vps`. Laptop private `state/heartbeat.json` records delivery status/timestamps only. VPS private `secrets/monitoring/receipt.json` records activation and the pending first scheduled heartbeat. Confirm both production checks are Up in the provider after genuine runs.

No database roles/passwords, API configuration or existing infrastructure are changed by these steps.

## Acceptance and failure tests

Synthetic CI covers cron-versus-manual gating, partial/failed archives, unchanged valid copies, size/header/SHA mismatch, stale/future timestamps, secret validation/redaction, redirects, DNS/HTTP/timeout failures, retention preservation and activation rollback. It uses fake transports and synthetic archives, never real URLs or production connectivity.

For live email acceptance, create a **separate temporary** check with Simple period 1 minute and grace 1 minute, with both recipients enabled. Save its URL in protected `monitoring/acceptance.url`, then run `node scripts/backup-monitoring.mjs acceptance-ping`. This refuses either production URL. Wait for missing-heartbeat emails to both recipients, run the command again, and confirm recovery emails. Delete the temporary check and handoff file afterward. Do not stop real backups or send synthetic success/failure to the production checks.

Keep #61 open until the first genuine scheduled VPS heartbeat, successful laptop delivery and both-recipient down/recovery emails are confirmed. Distinguish implementation/release from acceptance evidence in the issue.

## Disable, rotate and troubleshoot

Pause the relevant provider check first to avoid deliberate missing-heartbeat alerts. For sticky maintenance pauses, configure the provider to ignore pings while paused.

- Laptop: `node scripts/backup-monitoring.mjs disable-laptop` or reinstall with `-DisableHeartbeat`. The normal backup schedule continues; private ping files remain available for reviewed reactivation.
- VPS: `node scripts/backup-monitoring.mjs disable-vps --apply-production`. Removes only the activation marker and recreates backup without the secret mount. Retains the private secret for recovery; no database or volume cleanup occurs.
- Rotation: replace the appropriate protected handoff file with the new UUID URL and repeat activation. Recheck genuine delivery before removing the old provider check. Do not reset backup credentials or broaden SSH access.
- A successful backup with failed monitoring remains a successful backup. Inspect generic monitoring status and provider configuration, TLS/DNS/outbound access, schedule/timezone and local file permissions. Never enable verbose curl/request logs or print secret files. The external alert means a qualified heartbeat was missed; investigate backup and monitoring paths separately.
