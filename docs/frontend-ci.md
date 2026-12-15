# Frontend-only CI with a verified backend (#81)

Website-only HTML, JavaScript, CSS and supported static assets can use the frontend CI job, optionally with allowlisted metadata. Full diff classification still comes from the trusted target/before revision. Unknown paths, mixed backend/API/schema/dependency/configuration changes, unsafe file modes and manual runs retain full CI. This feature does not change the normal owner-approved Testing-to-Production release route or deployment mechanism (#82).

## Image supply and trust

A genuinely executed full CI PR/push/manual run may publish the one-day artifact `ci-backend-2`. Its source must subsequently be certified by the dedicated repository App before reuse. The browser runner captures the exact local image ID that passed the complete functional Chromium suite before removing synthetic containers. The exporter saves that immutable image, inspects every saved layer and writes a version-2 manifest with the evidence epoch, actual checkout/tree, run ID, backend compatibility key and archive digest. No generated credentials/keys or database volumes are exported.

Consumers require a successful first-attempt CI execution, independently App-certified source identity and all original heavy suites genuinely executed. Reused/skipped/failed/in-progress/partial results cannot mint a backend baseline. Export/publication must have successful API steps. PR artifacts are permitted only with that App-certified exact tested source and approved policy, not because a PR workflow claims success. Source age is at most 24 hours; version/epoch mismatch always rejects historical artifacts. Missing App configuration or unavailable evidence falls back to full CI.

The artifact's API ownership and archive digest, strict member names/sizes, manifest source identity, actual source Git tree and image archive digest are verified before loading. Expanded image data is bounded; signed-storage redirects never receive the GitHub token. The loaded Docker image must match the immutable image ID and linux/amd64 platform. Artifact or Docker failures select full CI. A five-minute operation budget and bounded history prevent indefinite searches; it is safe to miss an older valid baseline and execute again.

## Compatibility

The compatibility key hashes the Git path, file mode and blob identity of every tracked input except positively recognized frontend files and allowlisted metadata. Consequently API contracts, Flyway/schema, backend source, all dependencies, browser fixtures/roles, Docker/build files, shared scripts, workflow and policy inputs must match the proposed checked-out merge result exactly. The source key is recomputed from its actual Git commit; the manifest's assertion alone is insufficient. Unsupported modes/submodules or missing source objects fail closed. There is no assumption that a branch tip is the deployed/tested revision.

The image is immutable and was functionally tested under successful full CI. New frontend behavior is then tested against that specific image and its matching API/schema/build inputs. New dependencies or shared test changes require full CI and a new baseline. Frontend behavior that requires backend/API changes must ship them through the full path; this optimization cannot make an older image compatible with changed contracts.

## Frontend execution and full fallback

The frontend gate uses a helper and its dependencies extracted from the trusted base, not the proposed helper. A successful image selection alone does not skip full CI: frontend completion must follow successful static validation, image build and the complete functional Chromium suite. Failed preflight leaves full CI enabled. A real frontend test failure fails CI and also retains full checks; it is never turned into a successful skipped result.

The job checks syntax for every frontend JS/MJS file, builds the static frontend image, and tests the existing browser suite (including role permissions, attendance and category regressions). The synthetic runner creates fresh credentials and signing keys, a project-owned database/badge volume and loopback web port. The selected API image has its Compose build definition explicitly removed; startup uses --no-build and --pull never. The frontend image and pinned PostgreSQL 18 image are prepared separately. Model checks enforce the selected IDs, existing isolated mounts/networks and absence of backend builds. Production environment selectors and real .env remain excluded.

The existing snapshot CI suite primarily tests restore/scrub/rollback infrastructure and source immutability. Those scripts, schema and fixtures are included in the compatibility key and their full-CI baseline is mandatory. The frontend tier runs the functional UI suite with synthetic data; it does not restore production data or revalidate unchanged snapshot/database administration/backup infrastructure. Source-only reproduction of user-specific snapshot bugs remains the separate approved private workflow.

Full jobs depend on the frontend result and skip only after its complete=true output. A skipped gate, missing output, lookup/load error, unsupported diff or manual run leaves every existing full suite enabled. Setup/frontend tests invoke no Maven/backend compilation. Backend image export/publication is optional: failure preserves the full test result and causes future consumers to fall back. The job summary names the selected image, source run/commit and compatibility key or states that full CI is required.

## Validation and operator workflow

Run:

```text
python -m unittest discover -s scripts -p "test_ci_*.py" -v
node --test scripts/test-browser-image.mjs scripts/test-browser-output.mjs
python scripts/validate_metadata.py
```

Lint .github/workflows/ci.yml with actionlint. Keep the implementation on the full-CI reviewed release route. After an App-certified full baseline, a temporary frontend-only draft PR can demonstrate real image selection and functional checks with no backend compilation; close it without merging and remove only its owned temporary branch. Manual workflow_dispatch still forces fresh full CI. Do not mark #81 Done until full checks, live frontend/fallback acceptance and the separately approved Production rollout are verified.

Only one local application preview should run at a time. This work does not replace an existing local preview or alter shared Test, production, tunnels or stored credentials. The prebuilt runner switch is accepted only in CI and only for an already loaded immutable local image ID.

The separate #82 deployment implementation is described in [frontend-deployment.md](frontend-deployment.md). It verifies the actual deployed backend key and website delta on the VPS; selecting a reusable CI image alone never authorizes frontend-only production activation.

References: [Compose build reset](https://docs.docker.com/reference/compose-file/merge/), [GitHub artifact digests](https://docs.github.com/en/rest/actions/artifacts).
