# Frontend-only deployment and rollback (#82)

This feature uses the existing owner-approved Testing-to-Production release route,
protected production environment, restricted SSH command, deployment lock and
dedicated App evidence. It does not permit direct frontend releases. Shipping its
implementation requires full CI; live rollout requires explicit Production approval.

## Runtime routing

After the protected workflow verifies the exact release and sends its receipt,
the VPS verifies the actual running images, local asset hashes, storage and last
successful runtime evidence. Only then can it choose the web-only path.

The v3 attestation records two independent components:

- Backend: actual deployed source/build SHA, protected release/CI association,
  compatibility key and the retained API/backup/database image identities.
- Frontend: actual asset source SHA and its protected release association, with
  the committed asset manifest/tree. The encompassing release SHA remains distinct
  from the website version after an owner-controlled frontend rollback.

The existing #81 `backend_key` is recomputed from actual Git objects, not accepted
from an assertion. It includes every tracked non-frontend/non-allowlisted-metadata
input: backend, contracts/schema, dependencies, Docker/build settings, shared
scripts, tests, workflows and security policy. The complete delta from the actual
website revision to the proposed release must classify as frontend-only, possibly
with allowlisted metadata; the target's backend key must exactly match the actual
deployed backend source. A documentation-only branch tip cannot conceal pending
backend work. Unsupported/missing compatibility evidence, legacy v1 evidence,
mixed changes and explicit manual deployments retain the full path.

Unexplained running-image/storage drift still stops deployment for investigation;
"full fallback" never means silently adopting unknown production state. v2 evidence
is readable and can identify a full deployment's frontend/backend as the same SHA.
New successful full and web-only operations write v3 evidence. The first release
of this control code necessarily changes backend compatibility and uses the full
deployment path. The already-installed v2 operator can perform that initial full
release; a legacy v2 marker it writes remains readable by the new source.

## Web-only activation

The operator retains the exact Nginx recovery image and previous selectors/marker,
compiles only approved committed frontend assets into the existing immutable asset
store, and switches the web bind mount. Compose recreates **only web**, with
`--no-deps --no-build --pull never`. There is no API/backup build, backup command,
Flyway operation, database recreation, or tunnel restart on this path.

The operation checks before/after API, database, backup and Cloudflare container
identities and database mounts; private operation records retain that evidence.
All intended image identities, Nginx configuration, DNS/database-backed API
queries, existing tunnel readiness and every public frontend hash must pass before
the atomic successful attestation changes. Existing badge storage, credentials,
JWT keys, loopback binding and SSH/Tailscale/Cloudflare configuration are untouched.
The implementation reuses #127's versioned assets and original favicon handling;
no original badge image is added to source, images or CI artifacts.

On an activation/acceptance failure, the operator restores the previous selector
bytes, prior clean source revision and compatible website, recreating only web.
It repeats readiness/identity/public checks and leaves the previous successful
marker unchanged. A failed restoration remains a failure requiring owner review,
not a successful release. It never rolls backend versions or database contents
back to repair a website. In-flight web-only retries cannot enter the full
API/backup recreation path; owner-rollback recovery cannot be resumed implicitly
by an automatic deployment. Unexpected evidence changes stop automatic restoration.

Operation evidence and retained assets/images remain under
`data/deployment-operations/` and `data/frontend-releases/`; do not prune these
while they are needed for rollback. Existing retention/backup policy is unchanged.

## Owner-controlled frontend rollback

Use the existing owner SSH access. This operation is **not** added to the automated
deployment key's allowlist and is preview-only by default:

```sh
python3 scripts/deploy_runtime.py rollback-frontend <current-successful-release-sha> \
  --root /opt/stacks/vampire-database \
  --target-operation <retained-successful-operation>
```

Select a previously complete private operation, not an arbitrary source SHA or an
unsuccessful build. The operator verifies its source/release association, immutable
asset hashes and compatibility with the current backend. An older website from a
different backend/control/schema key is refused. Current successful evidence and
all runtime identities must still match. No build, network artifact download or
credential change is needed.

After separate explicit approval, repeat the exact preview command with `--apply`.
Only web is recreated and the same acceptance/preservation checks run. The new
marker keeps the current backend and successful release association, but records
the actual previous frontend source. Remote branch refs are never moved. If the
local checkout contains metadata-only advances, it returns to the recorded release
source for this operation; those metadata files are not treated as deployed app
versions. Private recovery records retain the previous local source.

After rollback, the read-only `DEPLOYED_APPLICATION_SHA` reports the actual website
source whose backend key matches the deployed backend, rather than claiming the
newer branch tip is fully deployed. Consequently a subsequent authorized release
cannot metadata-skip website changes that were rolled back. Metadata-only commits
interspersed with releases still skip normally when the actual deployed website
and backend already match all application inputs.

## Review and validation

Synthetic unit coverage is in `scripts/test_ci_frontend_deployment.py`: frontend
and metadata interleaving, mixed backend/contracts/dependencies/policy, unknown or
forged evidence, split markers, stale images, web-only preservation, failed public
acceptance restoration, successful-operation selection and owner/automatic retry
separation. The existing disposable Docker fixture also switches two synthetic
websites and rolls back while asserting unchanged API/database/backup container
IDs/images/mounts and persistent synthetic storage. Existing browser/public-hash
and DNS/database checks remain part of that fixture.

Validation commands, when the owner elects to run them:

```text
python -m unittest discover -s scripts -p "test_ci_*.py" -v
python scripts/test_deployment_runtime_docker.py
```

The implementation handoff for this PR deliberately leaves local tests unrun and
App authorization/merging to the owner, per their request to exercise the separate
release manager. Normal PR-triggered repository CI is unchanged. No new manual CI
dispatch, live probe, Production activation or rollback is authorized by opening
the PR. Keep #82 and parent #77 open until required CI, review, separately approved
rollout and live frontend/rollback preservation acceptance are complete.
