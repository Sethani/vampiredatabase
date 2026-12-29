# Central cloudflared maintenance contract (#161)

This integration supplies pin precedence and read-only safety inspection. It does
not upgrade a connector, install a timer or authorize a maintenance canary.
Deploy it through the ordinary reviewed dev-ben -> testing -> production route.
The central maintenance project owns image selection, its journal, update and
rollback execution, schedule and activation approval. Do not expand the
application deployment SSH key beyond its existing check/deploy commands.

## Persistent pin

Production uses `/opt/stacks/vampire-database/.env`, an ignored, private file.
`scripts/compose-vps.sh` discards inherited `CLOUDFLARED_IMAGE`, validates this
file without sourcing it, then exports only its validated pin for Compose.
If the key is absent, the reviewed Compose default applies; an inherited value
cannot override that fallback. Maintenance requires an explicit pin.

Accepted syntax (one unquoted assignment, no spaces or inline comment):

```text
CLOUDFLARED_IMAGE=cloudflare/cloudflared@sha256:<64 lowercase hex characters>
CLOUDFLARED_IMAGE=cloudflare/cloudflared:<version starting with a digit>@sha256:<64 lowercase hex characters>
```

These are alternatives, not two lines to install together. CRLF is supported.
Empty/duplicate/exported/quoted/colon-style/indented assignments, mutable images,
nonofficial repositories, interpolation and malformed digests fail before Docker.
Do not disclose invalid values or print the environment/resolved Compose model.
The existing production digest-only selector is supported without rewriting it.

The updater must preserve file ownership/mode and every unrelated byte, reject
ambiguous input, and atomically update only this key under the deployment lock.
Never restore a stale whole `.env` on rollback. Retain the previous pin privately,
including whether it was absent. Pin updates must not rotate the tunnel token.

The wrapper sets project `vampiredatabase-prod` and explicit `.env` and orders:
`docker-compose.tunnel.yml`, `docker-compose.tunnel-container.yml`,
`docker-compose.vps.yml`, optional monitoring overlay when
`.backup-monitoring-active` exists, and generated active selectors last.
`VAMPIRE_COMPOSE_BASE=1` is an internal deployment inspection mode, not a
maintenance activation option. Do not pass caller-selected Compose overrides.

`data/deployment-active.json` currently selects only API/backup/web. It and
`.deployed-application.json` belong exclusively to the protected release/recovery
operators: maintenance must never edit either. CI's pinned image inventory is a
separate record of CI inputs, not an assertion that the operational tunnel pin
equals the image CI used. Do not alter certified evidence to match maintenance.

## Locking and unsafe-state detection

Acquire the updater's global lock first, then exclusive **nonblocking flock** on
the existing `/opt/stacks/vampire-database/.deploy.lock`. Keep that same open lock
descriptor through baseline, pin persistence, recreation, checks and rollback.
Do not delete or replace its inode. Deployment, frontend rollback, API recovery
and existing database/monitoring operators use this same deployment lock.

The following is a read-only eligibility check under the caller's lock, not a
complete update script:

```sh
cd /opt/stacks/vampire-database
# The central updater's global lock must already be held.
exec 9>>.deploy.lock
flock -n 9 || exit 1
python3 scripts/cloudflared_maintenance.py --root "$PWD" --lock-fd 9 || exit 1
# Keep descriptor 9 open until the entire update/rollback finishes.
```

Without `--lock-fd`, the helper obtains/releases the same lock only for its
read-only inspection. Its success is not a reservation for later mutation.
Nonzero exit with `eligible:false` means skip and investigate, never auto-repair.
The helper checks:

- Clean activated Production source, validated explicit persistent pin, attested
  application images/storage/assets/receipt and unchanged selector digest.
- Active selector pointer agrees with the successful operation and does not
  override cloudflared. Current successful plan agrees with the marker.
- Every deployment-operation directory has a valid matching completed plan.
  Missing, corrupt, redirected, unknown or incomplete evidence fails closed,
  including failures before publishing the new active selectors. Even a
  `frontend-restored-after-failure` plan needs operator resolution; don't erase it.
- A historical bootstrap with no plan is accepted only when its saved previous
  marker hash verifies, its operation contains only that marker, and a separate
  successful attested release descends from the bootstrap target. Unconsumed or
  malformed bootstrap records block maintenance.
- `data/maintenance-activity.json`, when present, must be complete. API recovery
  now records pending intent before recreation and completes it only after all
  existing recovery acceptance passes. Failure/process death leaves it pending;
  only an exact recovery retry can replace pending intent. This operational
  journal is not an attestation or permission to recover. Never delete or mark
  it complete to get maintenance past a failed recovery.
- All five services are running. Existing web/database/tunnel health checks
  must be healthy; API/backup do not currently define Docker health checks.
  API DNS and DB-backed responses through Nginx are checked separately. Effective
  connector selection agrees with the `.env` pin and running local image identity.
- Existing connector readiness succeeds. Inspection stays on the VPS; the
  helper outputs only eligibility, application SHA and nonsecret image pin.

The helper does not establish safety for an unknown future recovery operator.
Any such operator must use the lock and durable pending state before becoming
eligible. Retain the central updater's own interrupted-maintenance journal and
reject unresolved operations from either system. Lock availability alone is
insufficient. Never mutate or discard old evidence to make these checks pass.

## Connector-only activation and rollback

After baseline acceptance, verified approved immutable-image pull, exact previous
image retention and atomic pin update, use only:

```sh
cd /opt/stacks/vampire-database
sh scripts/compose-vps.sh up -d --no-deps --no-build --pull never --force-recreate cloudflared
```

This command does not acquire locks. It must remain inside the central updater's
locked, journalled transaction. Skip stopped/missing/unhealthy/drifting stacks
and unchanged digests. Never use project-wide up/down, recreate dependencies,
prune, restart Docker, edit generated selectors/attestations, change network
policies, or start a second connector for an independent database.

Before and after, compare all non-target container/image identities, mounts,
database storage, external badge metadata and protected state hashes. The pin
must be the only environment change. Monitoring services/timers remain active.

Use the existing readiness command:

```sh
sh scripts/compose-vps.sh exec -T cloudflared cloudflared tunnel --metrics 127.0.0.1:2000 ready
```

Also check both public translation endpoints at `https://tantalum.sethani.nl`:
`/api/references/site-elements/translations/global?language=EN` and the equivalent
`/login?language=EN`. Match `availability_monitor.py`'s public probe contract:
fresh cache-buster, verified TLS, no redirects, HTTP 200, application/json,
no-store, no positive Age/cache hit, bounded nonempty schema-valid translations.
Validate bodies in memory without logging them. Static `/api/health` is not
database readiness. Check the public frontend and versioned assets as well.
Bound individual requests and total success/rollback windows; a 120-second
success deadline is recommended. The local DB/API helper itself is bounded at
90 seconds, so plan the complete preflight/update deadlines explicitly.

On failure, restore only prior pin presence/value and recreate only cloudflared
with the retained prior image. Recheck identity, readiness, public DB-backed
responses and unchanged non-target state. Stop the batch and report failure
even if rollback succeeds; failed rollback requires manual recovery.

## Deployments, monitoring and acceptance

Ordinary application deployment and frontend deployment/rollback never rewrite
`.env` or recreate cloudflared. Their before/after tunnel checks remain intact.
A pin applied between completed operations survives later deployments. Maintenance
between interrupted activation and retry is forbidden because retry correctly
requires its original infrastructure identities. API recovery still preserves
the successful marker byte-for-byte; the new activity journal is separate.

`vampire-availability.timer` observes every 60 seconds, reports DOWN after three
bad cycles and recovery after two healthy cycles. It cannot restart containers
or deploy/rollback. Leave it enabled; a prolonged update/rollback may alert.
There is no approved maintenance-suppression interface. Do not fabricate success
heartbeats or repurpose backup checks. Backup/storage/credentials stay untouched.

Local validation includes synthetic pin parsing/error redaction, real POSIX
wrapper precedence/fallback and flock tests, completed/pending/bootstrap journal
classification, attestation/health/runtime mismatch refusal, byte-preserving
deployment/frontend/rollback fixtures, and Compose model equality except for
connector.image. No production image pull/upgrade is part of these tests.
Before central activation, verify the reviewed integration is actually deployed,
the installed pin precedence and guard pass, and preserve the pre-update identity
receipt. The central project must separately rehearse its canary and rollback.
