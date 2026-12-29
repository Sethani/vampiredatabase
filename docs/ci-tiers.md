# CI classification and metadata releases (#80)

Activate this workflow only through the normal owner-approved dev-ben → testing → production release. The implementation changes CI, deployment scripts and AGENTS.md, so its own PR receives full CI. Frontend-only CI (#81) and deployment (#82) remain separate features.

## Tiers currently in effect

| Classification | Checks | Release route |
| --- | --- | --- |
| Verified metadata | Classification plus policy/issue-form validation; five heavy jobs skipped | Verified production-based metadata PR (standing owner authorization); no runtime deployment |
| Frontend | Recognized by the classifier, but still full CI | Testing → production |
| Full/unknown/mixed | Existing five heavy jobs plus policy validation | Testing → production |

Metadata allowlist: README.md, docs/**/*.md (including docs/*.md), .github/ISSUE_TEMPLATE/*.yml and .github/PULL_REQUEST_TEMPLATE.md. Only regular, non-executable files qualify. Both rename paths must qualify. Symlinks, gitlinks, executable modes, unexpected change types and unavailable/incomplete diffs fall back to full CI. Empty CI diffs also use full CI.

The allowlist was audited against the selective COPY inputs in docker/api/Dockerfile and docker/backup/Dockerfile, Compose frontend mounts, Nginx roots, pom.xml and snapshot buildPaths: these metadata files are not runtime/build inputs. Reassess the allowlist when changing consumers; consumer/build/workflow/script/API/dependency changes always use full CI.

## Classification and validation

Classification inspects the complete local Git diff with NUL-delimited raw paths and file modes, not a truncated GitHub file list or labels. Pull requests use the full merge-base-to-head diff; pushes use the complete before/after range. Missing base objects, new-branch zero SHAs and uncertain input use full CI. Manual CI dispatch always selects full CI. Frontend plus metadata is recognized as frontend, which still executes full CI in #80.

For PRs the classifier is extracted from the base revision; for pushes it is extracted from the before revision. Proposed classifier edits are not executed to decide whether those edits receive heavy tests. If the trusted base policy is absent (including the first rollout), full CI runs. Failed/missing classification output also selects the heavy jobs; cancellation is respected.

The policy/metadata job validates the committed issue-form blobs and runs synthetic policy/runtime tests. It uses pinned PyYAML 6.0.4 with safe loading, duplicate-key detection and no aliases/anchors. Validation checks practical [GitHub issue-form syntax](https://docs.github.com/en/communities/using-templates-to-encourage-useful-issues-and-pull-requests/syntax-for-issue-forms): required names/descriptions/body, recognized controls, unique IDs, labels, options and boolean validations. config.yml is validated separately. Unsupported structure fails visibly; this is not a replacement for checking GitHub's rendered form. Markdown content remains a human-review responsibility.

Checks are advisory with the current repository configuration. A trusted-base classifier protects its policy selection, but an author can also edit workflow definitions or a maintainer can merge despite failed checks. Workflow changes must receive full review; this implementation does not claim branch-protection enforcement. Maintainers must wait for classification, validation and all applicable checks before approving a merge.

## Publish an eligible metadata change

After #80 is activated:

1. Fetch origin and create a dedicated branch from origin/production, for example docs/improve-help.
2. Edit only allowlisted metadata; inspect the entire diff, including renames and modes.
3. Push that branch and open a PR targeting production. Do not mix pending dev/testing application work into it.
4. Review the classification and validation results. Only verified metadata should skip heavy jobs. Under the standing authorization in AGENTS.md, no additional owner confirmation is needed for verified metadata-only PRs. Recheck the complete diff, current target, successful checks and no-deploy eligibility before merging. Stop and request approval if any of these are uncertain.
5. The Production workflow validates the metadata route, then skips runtime jobs. It performs no VPS deployment, backup, image build or service recreation for a direct metadata merge.
6. Propagate shared changes through separate verified synchronization PRs into testing, dev-ben and dev-jen. Use ordinary merges preserving branch history and Jennifer's unique work. Inspect each actual synchronization diff: metadata-only diffs may use lightweight CI; application/mixed diffs require full CI. Do not force-push/reset or release unrelated pending work.

Metadata merges update the GitHub production branch, not necessarily the VPS checkout. Use current GitHub documentation when the live checkout intentionally remains at the last application release.

## Deployed revision versus branch tip

A successful VPS application deployment writes an atomic private .deployed-application.json after API/Nginx/Cloudflare readiness and Compose checks pass. It contains the deployed commit and image IDs for API, web, backup and database; no credentials. It is ignored by Git and Docker build contexts.

The existing restricted SSH check operation reports DEPLOYED_APPLICATION_SHA only when the marker is valid, all recorded services/images are running unchanged, the tracked checkout is clean, and any source changes since the recorded deployment are metadata-only. No SSH infrastructure or forced-command allowlist change is required. Missing/stale/malformed evidence returns unknown.

For a testing → production release, the workflow uses that read-only attestation and compares the *deployed revision to the proposed merged revision*, not merely the release PR diff. Only a verified metadata-only or identical runtime tree skips deployment. Pending application changes still cause a normal deployment even if the latest PR itself looks documentation-only. Direct non-metadata releases outside testing are refused.

Runtime evidence is established only by the verified deployment operator after full acceptance. Legacy v1/v2 markers remain readable; new v3 markers additionally distinguish the actual frontend and backend sources. Protected release receipts, immutable image/platform/configuration identities, asset hashes and unchanged PostgreSQL storage remain required. After a compatible frontend rollback, the reported deployed source reflects the actual website rather than the branch tip, preventing an incorrect metadata skip. Never initialize or repair evidence by writing a marker to match the observed runtime. For operator upgrades, approved legacy equivalence, acceptance retries and exact-image recovery, follow [deployment-acceptance.md](deployment-acceptance.md); web-only deployment/rollback follows [frontend-deployment.md](frontend-deployment.md). Unavailable compatibility retains the normal authorized full-deployment path; unexplained runtime drift requires investigation first.

## Verification

Run:

```text
python -m unittest discover -s scripts -p "test_ci_*.py" -v
python scripts/validate_metadata.py
python scripts/test-vps-compose.py
```

Tests create synthetic Git repositories and runtime evidence only. They cover complete multi-commit ranges, metadata/frontend/mixed paths, renames/deletions/modes, invalid YAML, trusted-base execution, unavailable diffs, manual full CI, divergent synchronization, pending application changes, runtime marker/image/checkout validation and release routing. They never connect to the VPS or use production data.

Release review should confirm the first full deployment records a valid marker, then verify an eligible metadata PR receives lightweight CI and its approved merge skips runtime jobs. Keep #80 in review until its acceptance evidence is complete. #81/#82 remain queued.

CI evidence reuse (#84) is documented separately in [ci-evidence.md](ci-evidence.md); its implementation requires its own approved full rollout.

The verified frontend CI tier (#81), once separately released, is described in [frontend-ci.md](frontend-ci.md). It retains full fallback and the ordinary release/deployment route; #82 is separate.
