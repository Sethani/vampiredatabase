# Reusing verified CI suite executions (#84)

The five existing heavy CI jobs remain visible on every applicable push and pull request. Each job installs its normal tools (and Chromium/system dependencies where needed), then checks for equivalent executed evidence. Lightweight classification and policy tests always run. No deployment logic or backend image publication is changed.

## Identity and trust

The identity is the complete checked-out Git tree, including the prospective merge result on a PR. Matching head commit IDs or PR diffs are insufficient. Different commit IDs can reuse evidence only when their complete trees and execution fingerprints match.

Evidence sources must be completed successful CI push runs from this repository's dev-ben, dev-jen or testing branch. Forks, arbitrary branches, PR runs, manual runs, rerun attempts, failed/cancelled/in-progress runs and other workflows cannot supply evidence. The immutable artifact must belong to that run, match its API-provided SHA-256 archive digest and contain exactly one bounded JSON record. Its commit must resolve through GitHub to the candidate tree. The API job and steps must independently prove that this specific suite executed, recorded and published successfully. A reused/skipped suite cannot publish evidence, so reuse cannot renew its lifetime or create evidence chains. A metadata or other lighter result cannot supply missing full-suite coverage.

Only six hours from the source run's creation are allowed (not artifact download time). Artifacts are retained one day; expiry never extends evidence freshness. Verification has a two-minute operation budget and examines at most 20 successful push runs and 100 jobs/artifacts per run. Missed evidence runs fresh. Concurrent runs never wait for each other and cannot borrow unfinished results.

## Execution inputs

Workflow actions are pinned to immutable commits. The fingerprint includes the GitHub-hosted runner image identity, exact installed Java/Node/Python/Maven/Docker/Compose versions, installed package versions, APT indexes and Chromium executable hashes where applicable. Normal dependency installation remains before lookup; this optimization avoids repeated suites/builds rather than claiming that all job setup can be removed.

Mutable Docker references used by the audited suites (including Testcontainers auxiliary images) are resolved from the registry before execution and again afterwards. A loaded local tag that differs from its registry digest disqualifies evidence. Pinned images, npm lock integrity, Maven release versions/BOM and all workflow/test/build inputs are part of the complete tree. The current Maven SNAPSHOT is the local application version, not a mutable remote dependency. Registry/tool resolution failure or inputs changing during execution prevents evidence publication or reuse. Do not introduce external SNAPSHOT/range dependencies, new mutable image references, remote test inputs or branch/event-dependent suite behavior without reviewing/extending this fingerprint policy. Unknown equivalence must execute fresh; a short TTL alone is not evidence of equivalence.

Lookup policy is extracted from the trusted target/before commit, not the proposed helper. Missing trusted policy always executes fresh. Workflow, action or scripts changes also execute fresh even if another run has the same tree. A fresh execution can publish baseline evidence for subsequent eligible promotions; it cannot exempt its own policy change. Token permissions are contents/read and actions/read, scoped to evidence steps, and no production credentials/data are involved.

## Reporting and operator override

The job summary identifies the suite, actual candidate tree, source run on reuse, or the reason for executing again. Only the `Execute suite` step is skipped on reuse; setup, verification and the visible suite job remain. API or malformed/missing evidence failures run fresh. Failure to publish evidence preserves the fresh suite result and sacrifices the optimization.

Use the existing manual CI workflow_dispatch to force every suite to execute; it never consults reusable evidence. Application merges/releases still require their existing owner approvals. This change does not authorize production activation or establish frontend backend-image provenance (#81).

## Validation and rollout

Run `python -m unittest discover -s scripts -p "test_ci_*.py" -v` and lint the workflow with actionlint. Tests use synthetic repositories and mocked GitHub responses/archives, including merge-tree differences, provenance, coverage, staleness and concurrency. The feature itself must pass fresh full CI and the reviewed Testing-to-Production workflow. Keep #84 In review until live acceptance demonstrates reuse and full fallback; synthetic tests alone do not prove hosted artifact/tool resolution.

The independent runner images, registry updates or installed package differences may reduce the hit rate. Prefer a fresh execution over weakening the key. Evidence is not a deployable artifact or a replacement for #81's immutable backend image compatibility verification.

GitHub API contracts: [workflow jobs](https://docs.github.com/en/rest/actions/workflow-jobs), [workflow artifacts and digests](https://docs.github.com/en/rest/actions/artifacts).
