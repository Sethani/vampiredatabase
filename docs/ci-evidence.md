# Reusing App-certified CI suite executions (#84 / #103)

Development is validated on pull requests rather than duplicate development push/PR matrices. Testing retains post-merge CI. The five existing heavy CI jobs remain visible on every applicable CI run. Each job installs its normal tools (and Chromium/system dependencies where needed), then checks for equivalent executed evidence. Lightweight classification and policy tests always run. The hardened deployment boundary and backend manifest changes are documented in [repository-security.md](repository-security.md).

## Identity and trust

The identity is the complete checked-out Git tree, including the prospective merge result on a PR. Matching head commit IDs or PR diffs are insufficient. Different commit IDs can reuse evidence only when their complete trees and execution fingerprints match.

Evidence sources require a successful check from the independently identified repository GitHub App, not just ordinary Actions job names. Completed successful first-attempt CI executions from reviewed PRs and approved-policy branch/manual baselines can supply evidence. The App binds the actual tested checkout/tree, run/event/repository identity, epoch, approved policy and suite fingerprints. It verifies immutable provider-owned input artifacts published before candidate test execution and matching post-execution evidence. Comments, labels, artifact assertions and same-named ordinary Actions checks cannot certify execution. A receiving external-fork PR still executes fresh; its approved actual execution can be certified by the App. Failed/cancelled/in-progress/rerun or uncertified runs cannot supply evidence. Reused/skipped suites never become new execution sources or extend freshness. Metadata or a lighter result cannot supply missing full coverage.

Only six hours from the source run's creation are allowed (not artifact download time). Artifacts are retained one day; expiry never extends evidence freshness. Verification has a two-minute operation budget and examines at most 20 successful CI runs and 100 jobs/artifacts per run. Missed evidence runs fresh. Concurrent runs never wait for each other and cannot borrow unfinished results.

## Execution inputs

Workflow actions are pinned to immutable commits. The fingerprint includes the GitHub-hosted runner image identity, exact installed Java/Node/Python/Maven/Docker/Compose versions, installed package versions, APT indexes and Chromium executable hashes where applicable. Normal dependency installation remains before lookup; this optimization avoids repeated suites/builds rather than claiming that all job setup can be removed.

Mutable Docker references used by the audited suites (including Testcontainers auxiliary images) are resolved from the registry before execution and again afterwards. A loaded local tag that differs from its registry digest disqualifies evidence. Pinned images, npm lock integrity, Maven release versions/BOM and all workflow/test/build inputs are part of the complete tree. The current Maven SNAPSHOT is the local application version, not a mutable remote dependency. Registry/tool resolution failure or inputs changing during execution prevents evidence publication or reuse. Do not introduce external SNAPSHOT/range dependencies, new mutable image references, remote test inputs or branch/event-dependent suite behavior without reviewing/extending this fingerprint policy. Unknown equivalence must execute fresh; a short TTL alone is not evidence of equivalence.

Lookup policy is extracted from the trusted target/before commit, not the proposed helper. Missing trusted policy always executes fresh. Workflow/action/script changes require explicit owner policy approval and App certification. Once an identical complete tree and input fingerprint have genuinely executed and been certified, that execution can be reused during promotion; the candidate cannot certify its own policy or fabricate the independent App identity. Token permissions are contents/read, actions/read and checks/read, with no production credentials/data. Missing App configuration executes fresh during private bootstrap.

## Reporting and operator override

The job summary identifies the suite, actual candidate tree, source run on reuse, or the reason for executing again. On reuse, execution/preparation/publication of new executed evidence are skipped; setup, verification and the visible suite job remain. A bounded reuse receipt points back to the original App-certified execution, and the final gate verifies it independently. API or malformed/missing evidence failures run fresh. Failure to publish evidence preserves the fresh suite result and sacrifices the optimization.

Use the existing manual CI workflow_dispatch to force every suite to execute; it never consults reusable evidence. Application merges/releases still require their existing owner approvals. This change does not authorize production activation or establish frontend backend-image provenance (#81).

Version 2 evidence carries the explicit epoch in `.github/ci-security.json`. Changing that epoch during the approved history cutover invalidates old evidence without reconstructing attestations.

## Validation and rollout

Run `python -m unittest discover -s scripts -p "test_ci_*.py" -v` and lint the workflow with actionlint. Tests use synthetic repositories and mocked GitHub responses/archives, including merge-tree differences, provenance, coverage, staleness and concurrency. The feature itself must pass fresh full CI and the reviewed Testing-to-Production workflow. Keep #84 In review until live acceptance demonstrates reuse and full fallback; synthetic tests alone do not prove hosted artifact/tool resolution.

The independent runner images, registry updates or installed package differences may reduce the hit rate. Prefer a fresh execution over weakening the key. Evidence is not a deployable artifact or a replacement for #81's immutable backend image compatibility verification.

GitHub API contracts: [workflow jobs](https://docs.github.com/en/rest/actions/workflow-jobs), [workflow artifacts and digests](https://docs.github.com/en/rest/actions/artifacts).
