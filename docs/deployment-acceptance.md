# Deployment acceptance and exact-image recovery

The protected Production workflow remains the only automated release entry point.
It verifies owner authorization, trusted CI and the exact merged Production PR
before accessing environment-scoped credentials. The existing restricted SSH key
still permits only `check` and `deploy <40-hex-sha>`; no recovery privilege is added.

The workflow sends a bounded, nonsecret release receipt over the authenticated SSH
channel. The VPS checks its source tree, policy, configured App, merge parents and
owner against immutable Git objects. This receipt records the verified caller's
decision; it is not an independently transferable cryptographic certificate.

## Acceptance

`scripts/deploy_runtime.py` holds the deployment lock and rejects superseded
releases, dirty source, unexpected infrastructure and unexplained runtime drift.
Before building, it retains the exact current API, backup, web and database images
under operation-specific recovery tags. Missing images stop deployment rather
than silently substituting a mutable tag.

Each new API/backup build records its source revision, root OCI index, selected
platform manifest and image configuration digest separately. Inspection and the
streaming image-save/configuration check run entirely on the VPS. Image contents
are neither transferred to Actions nor printed in diagnostics. Different indexes
with the same platform/configuration are equivalent only when explicitly reviewed;
normal deployment and recovery use the exact retained image identity.

Independent connector maintenance uses the separate
[cloudflared maintenance contract](cloudflared-maintenance.md): it shares the
deployment lock, preserves application evidence, and must skip incomplete
deployment/recovery operations. It never writes application attestations.

An operation writes immutable image selectors to `data/deployment-active.json`.
Compose recreates only API, backup and web, with building and pulling disabled.
PostgreSQL and Cloudflare containers, database mounts, credentials, backups and
external badge storage remain intact. Database image changes require the separate
reviewed upgrade procedure.

Acceptance requires all of:

- Actual images equal the intended build outputs, and infrastructure identities
  and PostgreSQL mounts are unchanged.
- Bounded API-container DNS resolution of `db`, and successful nonempty translation
  queries through Nginx backed by the database. Static `/api/health` is insufficient.
- Existing Cloudflare tunnel readiness.
- Hash equality for every deployed frontend file fetched through the public origin.

Frontend files come from committed Git blobs, excluding external badges. HTML
uses `/assets/<source-tree>/...` URLs for scripts, styles, favicon and transitive
imports, including dynamic theme paths. Nginx serves these immutable versions from
`data/frontend-releases`; canonical HTML is served with `no-store`. Old versions
remain available to already loaded pages. No Cloudflare management credential or
automatic broad cache purge is introduced. Existing cached HTML or an upstream
failure can still fail acceptance and must be investigated.

Only successful acceptance writes the atomic `.deployed-application.json`.
It binds source, release/CI execution receipt, images, platform/configuration
digests, asset hashes, active selectors and database mounts. The #82 extension
writes v3 with independent frontend/backend components; v1/v2 remain readable.
Bare/manual marker writing cannot establish a verified baseline.
Never edit a marker merely to agree with the running image.

Frontend-only routing and owner-controlled compatible website rollback are
documented in [frontend-deployment.md](frontend-deployment.md). Full operations
retain the API/backup/web behavior described here; web-only operations preserve
API/database/backup/tunnel instances and recreate only web.

Restricted local evidence is retained under `data/deployment-operations/`.
If activation succeeds but a subsequent check fails, the previous successful marker
is retained. A fresh authorized retry of the same release can resume the known
operation without rebuilding, after revalidating its receipt, selectors, intended
images and original infrastructure identities. Unknown drift stops the retry.
Do not prune retained images, assets or operation records as part of deployment.

## One-time operator migration

This procedure changes live state and requires explicit owner approval alongside
the Production release. It is not run by CI and has not been activated by merging
the implementation into Testing.

1. Revalidate the live source, successful marker, all container identities, mounts,
   external badges and health. Retain the protected recovery set. Stop on drift.
2. Release the reviewed Testing tree through the normal protected Production PR.
   The workflow checks `DEPLOY_OPERATOR_VERSION=2` before invoking deployment; an
   old VPS operator is refused without calling its legacy deployment path.
3. Stage the reviewed operator source outside the live checkout using Git archive
   from the approved release. Do not copy credentials, environment files or assets.
   As the VPS owner, preview:

   ```sh
   python3 <reviewed-stage>/scripts/deploy_runtime.py bootstrap <production-sha> --root /opt/stacks/vampire-database
   ```

4. Bootstrap requires no frontend changes between the old and target commits;
   this avoids exposing frontend changes through the legacy checkout bind mount.
   Any difference requires a separately reviewed migration. Missing exact image
   references require a narrow, owner-reviewed legacy equivalence file containing
   the original source and observed index, alternative retained reference/index,
   matching platform manifest and configuration for each affected role.
5. After approval, repeat the preview command with `--apply` and, only if needed,
   `--legacy-equivalence-file <restricted-reviewed-file>`. It retains recovery
   images, archives the original marker and advances source only. All container
   IDs, database mounts and original marker bytes must remain unchanged.
6. Rerun the same protected deployment execution. It revalidates release authority
   and CI evidence, builds once and performs full runtime/public acceptance. Do not
   rerun full CI solely because the legacy operator version guard stopped deployment.
7. Verify the resulting v2 marker, protected workflow outcome, DB-backed API,
   external badges, backups and public asset hashes. Keep recovery copies.

The initial read-only investigation found unavailable API/backup root indexes on
the existing legacy runtime. Alternatives from its successful protected build had
matching platform identities. The exact proposed mapping is restricted local
evidence; it is not blanket permission to adopt other images. Recheck and obtain
explicit approval before applying it.

## Emergency API recovery

Use the existing owner SSH access, not an expanded automated key. Preview first:

```sh
python3 scripts/deploy_runtime.py recover-api <successful-v2-sha> --root /opt/stacks/vampire-database
```

After explicit approval, add `--apply`. Both v2 and v3 successful markers are
supported. Recovery requires the exact retained API
index/platform/configuration, unchanged selectors, source and storage. It recreates
only API with no build or pull, reloads Nginx and repeats DNS/database-backed
readiness. Other containers and successful marker bytes must remain unchanged.
Missing images or unexplained provenance fail closed: propose a normal authorized
deployment of a verified release instead. This procedure never rolls back database
contents, migrations or application versions automatically.

## Synthetic validation

Run the policy unit suite, distribution and Compose checks plus
`python scripts/test_deployment_runtime_docker.py` with local Docker and installed
Playwright Chromium. The disposable fixture uses synthetic API responses and no
production assets or credentials. It verifies platform/index distinctions,
immutable recovery after tag drift, versioned browser imports/themes, and DNS and
database failures hidden by static health. Only its own containers, networks and
tags are removed. Live release/bootstrap/recovery acceptance remains separate.
