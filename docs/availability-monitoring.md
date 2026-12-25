# Public availability monitoring (#150, P0)

This is a proposed standalone operational observer. It is not activated by a
source merge, application deployment or these instructions. Production remains
unchanged until the owner approves the exact reviewed artifact and activation.
It does not recover/restart services or replace the separate DNS collector.

## Signal and limits

Every 60 seconds, the observer requests both public endpoints on
`https://tantalum.sethani.nl`:

- `/api/references/site-elements/translations/global?language=EN`
- `/api/references/site-elements/translations/login?language=EN`

Both query the database without authentication and return public UI translations.
The probe adds a fresh cache-busting query value, requests no-cache and requires
HTTP 200, verified TLS, no redirect, application/json, no-store, no positive Age
or cached Cloudflare hit, and a bounded nonempty array matching the translation
contract. It never uses static `/api/health` as proof of database readiness.
Bodies are validated in memory and never printed, stored or sent to Healthchecks.

Three consecutive failed cycles set DOWN. A failure never emits a success ping.
Two complete consecutive healthy cycles are required before initial UP or
recovery; qualified healthy cycles then send regular heartbeats. Repeated DOWN
observations send no additional failure signal after delivery. Undelivered
signals retry after 60, 120 and then at most 240 seconds; a changed desired signal
replaces stale pending delivery. Provider reminders must stay disabled. Lost HTTP
acknowledgements can cause a repeat POST; provider state supplies email deduplication.

Each public request has a 5-second socket timeout, with the entire public probe
in a child process killed/reaped at 15 seconds (including blocked DNS). Provider
delivery is a separate child bounded at 7 seconds. The systemd unit stops the
whole process group at 40 seconds. No overlapping cycles acquire the state lock.
Gaps over 150 seconds or wall-clock rollback reset consecutive sample counts.
A previously UP state also requires two fresh good samples after such a gap.
During shorter tolerated transients, a genuinely good cycle resumes heartbeats
while the local state is still UP; alternating isolated failures cannot starve
qualified successes into a misleading missing-heartbeat alert. After confirmed
DOWN, the two-good recovery threshold always applies.

A bad application response is a completed observation and does not itself fail
the observer service. An agent error fails safely without success; a delivery
failure returns a distinct nonzero status while future timer cycles continue.
Corrupt/unsafe state is retained and refused, not silently reset.

This checks the public path from the VPS host, independently of Docker, backups
and deployments. It is not a second geographical vantage. Missed heartbeats cover
host/observer loss or inability to reach the provider, without proving which one
failed. The laptop does not need to be on. Email latency is provider-dependent.

## Healthchecks setup — owner action after review

Reuse the existing hosted Healthchecks project and verified email integrations.
Create a **new** check; do not edit or reuse either backup check.

| Field | Value |
| --- | --- |
| Name | Vampire Database — Production availability |
| Slug | vampire-production-availability |
| Tags | vampire production availability |
| Schedule | Simple |
| Period | 1 minute |
| Grace | 4 minutes |
| Allowed methods | POST only |
| Notifications | Both maintainers; DOWN and recovery enabled |
| Repeated reminders | Disabled |

Healthchecks is a passive heartbeat receiver; this script performs the HTTP
checks. Explicit `/fail` follows the third bad observation, normally within about
three minutes. A missing qualified heartbeat alerts about five minutes after the
last success, plus provider scheduling/delivery latency. This is separate from
daily backup and seven-day laptop absence monitoring.

Save only the new check's private UUID ping URL as a single line in a protected
local file outside Git and OneDrive, proposed:
`%LOCALAPPDATA%/VampireDatabaseMonitoring/availability.url`.
Do not paste it in chat, arguments, logs, screenshots or an environment file.
No Healthchecks management API key or application password is needed.
Verify the check name/recipients in the UI and that the URL differs from both
existing backup checks. No live notification test has been performed yet.

## Exact proposed service footprint

| Artifact | Proposed installed path / permissions |
| --- | --- |
| `scripts/availability_monitor.py` | `/opt/vampire-availability/availability_monitor.py`, root:root 0644 |
| `scripts/availability_acceptance.py` | `/opt/vampire-availability/availability_acceptance.py`, root:root 0644 |
| Code directory | `/opt/vampire-availability`, root:root 0755, not writable by developers/service |
| Private URL | `/etc/vampire-availability/healthchecks.url`, root:root 0600; directory 0700 |
| Service | `/etc/systemd/system/vampire-availability.service`, root:root 0644 |
| Timer | `/etc/systemd/system/vampire-availability.timer`, root:root 0644 |
| Managed state | `/var/lib/vampire-availability`, systemd DynamicUser-managed 0700; files 0600 |

The unit uses LoadCredential; only the private file path appears in its definition
and process arguments. DynamicUser has no Docker group, capabilities, application
credentials or SSH identity. The Docker socket, `/opt/stacks`, `/opt/backups` and
home directories are inaccessible in the unit. No incoming service or port is
created. Backups, application Compose, DNS capture and deployment remain untouched.
The timer starts 45 seconds after boot and then every 60 seconds. It does not
remain dependent on Docker or an application process.

The source handoff files and persistent state remain owner-only (0600/0400).
Systemd may expose its in-unit credential copy as root-owned 0440. This format is
accepted only for `healthchecks.url` in this service's (or its explicit context
diagnostic's) non-writable `/run/credentials/...` directory, matching the supplied
`CREDENTIALS_DIRECTORY`, on a read-only mount. A group-readable ordinary file or
state file is still rejected. Do not chmod systemd's credential mount or weaken
the unit to work around validation errors.

## Activation checkpoint — do not execute without owner approval

1. Review the exact candidate/diff, synthetic results and artifact SHA-256 manifest.
   Keep the Quarkus candidate separate. Complete the applicable owner-approved
   source PR/release route under existing branch/App rules, then obtain explicit
   approval for this operational installation. Local preparation grants neither
   approval and must not trigger hosted CI without a current budget checkpoint.
   Installing this standalone observer does not itself rebuild/recreate the API.
2. Transfer only the reviewed scripts, two units and nonsecret digest manifest
   to an owner-selected staging directory. Transfer the private URL separately
   through the protected SSH handoff; do not include it in a source bundle.
3. Check that the named units/target files do not already belong to another
   installation. Stop on any collision. Check Python 3, CA trust and systemd
   LoadCredential/DynamicUser support. No package install is authorised implicitly.
4. With owner sudo, copy the exact reviewed files into the root-owned paths in
   the table. Verify installed script/unit hashes against the separately reviewed
   manifest **after copying and before running anything**. Check ownership/modes
   and absence of writable/symlink substitutes. No service may execute staging code.
5. Install the private credential as root:root 0600 under its 0700 directory;
   confirm it is a different check from the VPS backup URL without printing either.
6. Validate installed units, then reload unit definitions and enable only this
   new timer. The approved commands are:

   ```sh
   sudo systemd-analyze verify /etc/systemd/system/vampire-availability.service /etc/systemd/system/vampire-availability.timer
   sudo systemctl daemon-reload
   sudo systemctl enable --now vampire-availability.timer
   ```

7. Wait for at least two genuine good public observations. Inspect only safe
   summaries with `systemctl status vampire-availability.timer` and
   `sudo journalctl -u vampire-availability.service -n 10 --no-pager -o cat`.
   Verify the new provider check becomes Up; do not send a manual success to the
   real check to make it look healthy. No raw URL, token or body should appear.
8. Confirm the timer next run, reboot enablement, process UID/capabilities and
   inability to reach Docker/application secrets. Local unit validation is not
   a substitute for this live service-context acceptance. Do not reboot Production
   just to test boot behavior. Record other containers/backup schedules unchanged.

## Temporary DOWN / recovery / missing-heartbeat acceptance

After separately authorised live notification testing, create another NEW check:
`Vampire Database — availability notification test`, Simple period 1 minute,
grace 1 minute, POST-only, both maintainers, reminders off. Save its private URL
in a separate protected `acceptance.url`; verify it is not any real check.
If staged on the VPS, use root:root 0600 `/etc/vampire-availability/acceptance.url`.

The helper refuses the configured Production UUID and any extra protected UUIDs
before it can deliver a test signal. These commands exercise only the temporary
notification check, not application detection, backup checks or Production:

```sh
sudo python3 -I -B /opt/vampire-availability/availability_acceptance.py --temporary-credential-file /etc/vampire-availability/acceptance.url --production-credential-file /etc/vampire-availability/healthchecks.url --protected-credential-file /opt/stacks/vampire-database/secrets/monitoring/vps.url --signal up
```

Wait for its missing-heartbeat DOWN email to both maintainers, repeat `--signal up`
and confirm recovery. Then run the same command with `--signal down`, confirm
explicit DOWN, and `--signal up` for recovery. Use the same protected-file arguments
every time. Do not stop or fail the real service/target to test emails. The local
transport/state-machine tests separately establish application-failure thresholds.
After confirmation, pause/delete only the temporary check and remove only its
temporary private handoff file. Preserve the real availability and backup checks.

## Disable and operational limits

After approval, pause the **new availability** provider check first to avoid an
intentional missing-heartbeat alert; then disable/stop only its named timer and
service. Retain private state and credentials. Do not stop Docker or remove any
application containers, volumes, backup tasks, data or DNS reports.

Agent failure should cause a missing-heartbeat alert. Investigate generic service
status, permission/disk/credential errors and outbound DNS/TLS without verbose HTTP
logging. Do not delete corrupt state or change a credential to another check as a
casual workaround; preserve evidence and review a specific recovery/reset plan.

P0 does not implement continuous DNS capture, watcher-health reporting or automatic
API recovery. Those are the separately planned P1/P2/P4 packages in #150. Keep the
issue open until their applicable acceptance and recurrence-prevention decisions
are complete. No application rebuild or hosted CI is needed for these local tests:

```text
python -B -m unittest discover -s scripts -p 'test_ci_availability.py' -v
```
