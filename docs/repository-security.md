# Repository acceptance and deployment boundary (#103)

This is the reviewed implementation/activation runbook. Shipping these files does not
activate repository rules, remove a runner, move secrets or change visibility. Complete
the staged owner-approved rollout below before marking #103 done or publishing #102.

## Trust and review

The dedicated private GitHub App has Checks/write and Actions, Contents and Pull requests/read.
It has no repository administration, source-write, secret, deployment or issue-write permission.
It is installed on this repository only. No external server or second repository is required.
The `Repository acceptance publisher` workflow runs reviewed default-branch code on hosted Linux;
its private key is in the `ci-gate` environment, restricted to the **production branch**, not tags
or PR merge refs. No candidate code, build, dependency install or extracted artifact runs there.
Git fetch/diff reads Git objects only. All Actions references are immutable SHAs.

Separate required checks prevent a Testing result from authorizing Production:

| Target | Required checks, both bound to the dedicated App integration ID |
|---|---|
| testing | `Testing acceptance`, `VD testing owner approval` |
| production | `Production acceptance`, `VD production owner approval` |

The CI aggregate verifies the complete current merge tree, target/head, tier and actual
execution evidence. Unknown/missing/failed/cancelled/stale/forged evidence blocks acceptance.
Full fallback remains valid when a frontend image is unavailable. Successful metadata-only
validation has standing owner authorization. Application Production releases still require
this repository's `testing` source branch. Duplicate open integration PRs sharing a head/target
block acceptance rather than sharing an ambiguous authorization.

The authorization check retains its existing `VD <target> owner approval` name so native
App-bound protections do not need changing. Revocation blocks merging immediately, without waiting
for a second CI assessment. The operator bridge uses an authenticated fresh **scoped workflow
dispatch**, not editable comments, labels, author assertions, self-reviews or an admin bypass.
The App records the exact head, base, full tree, policy digest, scope and PR number, plus
the authenticated actor, actor role, decision and approval run. Unauthorized dispatches and reruns
cannot replay approval. Latest recorded revocation wins, including over standing
metadata authorization for that candidate. Native review count is zero deliberately: the App
enforces explicit scoped authorization and permits owner approval without requiring Jennifer
for every change. Ordinary write access does not confer approval authority.

Workflow/build/test/control changes require `policy` scope; ordinary application changes use
`application`. Issue templates and ordinary documentation retain metadata standing authorization.
This is a defense against unreviewed CI replacing real jobs with successful names, not a proof
that arbitrary application code or human-approved tests are correct. Maintainers must still review
the actual code/policy changes. The owner/admin remains trusted and can change administrative rules.

From a reviewed released checkout, prepare the exact approval without publishing it:

```text
python scripts/security_operator.py approve --pr NUMBER --scope policy
```

After explicit owner approval, repeat with the displayed immutable identities:

```text
python scripts/security_operator.py approve --pr NUMBER --scope policy --reviewed-head HEAD --reviewed-base BASE --reviewed-tree TREE --reviewed-policy DIGEST --apply
```

Wait for the dispatched owner workflow and target checks. A concurrency-cancelled dispatch recorded no decision; if the same reviewed candidate is unchanged, send a fresh authorized dispatch rather than rerunning an old approval workflow.

`--decision revoke` records a revocation. A changed candidate needs a new review, even when
different head/base commits happen to produce the same tree. The bridge must run from a clean
checkout whose HEAD is the fetched Production revision; script paths are resolved relative to
that checkout, not the caller's working directory. Do not run an approval operator supplied by
an untrusted PR. The #125 GUI must independently verify its trusted released checkout before
executing this tool, show `approval_preview.actor` and `actor_role`, and return all four reviewed
identities on confirmation. Each developer uses their own GitHub CLI authentication; neither
the GUI nor the bridge receives an App private key or production secret. In Codex, a chat approval authorizes
recording only that concrete approved PR/candidate; never mass-approve backlog work.

### Named Testing delegation (#126)

This source change proposes delegation; it is not live until a separately owner-approved
Production policy release installs it in the default-branch publisher.

| Actor configuration | Testing application scope | Testing policy scope | Production explicit approval | Gate refresh/manual baseline |
| --- | --- | --- | --- | --- |
| `approval_actors`: Sethani | Approve/revoke | Approve/revoke | Approve/revoke | Allowed |
| `testing_approval_actors`: Veerybird, JenniferBoshuizen | Approve/revoke | Denied | Denied | Denied |
| Other collaborators, including repository writers | Denied | Denied | Denied | Denied |

The owner confirmed both Jennifer accounts for the proposed list. Actor lists are explicit,
case-insensitive GitHub logins, with no wildcard, role/team inference or overlap between owner
and delegate lists. The existing `approval_actors` list remains owner-only everywhere, including
Production deployment, bootstrap and manual CI baseline certification. Missing delegate
configuration means no delegation, preserving existing owner-only releases.

Both the bridge and trusted App publisher compute the candidate's actual target and scope;
supplying `application` in workflow inputs cannot authorize a policy change. Delegates may
approve or revoke an eligible ordinary Testing decision, including one previously issued by
the owner. They cannot act on policy scope or Production, nor combine an approval dispatch
with baseline certification. The publisher validates authority again when reading a decision,
so removed delegates cannot supply current grants. Invalid or revoked current decisions cannot
fall back to standing metadata authorization. Standing metadata rules remain owner policy;
delegates do not gain explicit Production approval through that exception.

New decision records retain the legacy `owner` field for compatibility and add `actor`,
`actor_role` and `decision`; `owner` alone must not be interpreted as evidence that a delegate
has the owner role. Existing owner records remain valid only for a currently configured owner.
Both required check names and their binding to the dedicated App remain unchanged.

Read-only native permission review found Veerybird, JenniferBoshuizen and goblinbot have
repository `write`, while Sethani has `admin`. The Testing rules require the two App-bound
checks, an up-to-date base, PR merge and resolved review threads; they do not reserve the merge
action to the approval actor. A writer may merge an already authorized eligible PR; that is
distinct from granting authorization. The Production approval remains owner-only even if a
writer performs the native merge after owner authorization. No collaborator roles, rulesets,
environments or secrets are changed by this implementation. This is a settings inspection,
not a claim that live delegated merges have been tested.

Rollout checkpoints:

1. Owner reviews the actor list, role matrix and local synthetic tests. This PR itself changes
   policy and therefore requires the owner for Testing approval; delegates cannot approve its
   own activation. Merge through the normal Testing route and required full CI.
2. Obtain separate explicit owner approval for the Production policy release and activation.
   Only the released default-branch publisher is authoritative; installing the #125 GUI or
   merging into Testing activates nothing. No new App permission or native bypass is needed.
3. Give each developer a clean trusted released checkout and their own `gh` login. Update
   #125's preview/confirmation contract to include reviewed head/base/tree/policy and actor role.
4. With separate owner authorization for live probes, create disposable ordinary Testing PRs.
   Each Jennifer account must approve and revoke using its own authentication. Confirm the
   recorded actor/role and App ID, and that revocation blocks merging. Probe direct attempts at
   Testing policy scope, Production approval, baseline operations, stale refs and an unrelated
   collaborator; all must fail. Do not merge probe application changes or release them.
5. After live acceptance, record actual activation status in #126. Until then keep it In review.
   Rollback is a separately approved policy release clearing `testing_approval_actors`, followed
   by reevaluation of open PRs; do not bypass protections or rewrite history.

## Pending prerequisites and actual failures (#137)

This behavior is proposed until the normal owner-approved Production policy release.
Check names, App binding, protected environments and authorization identities are unchanged.

| Condition | Required App acceptance check | Publisher workflow |
| --- | --- | --- |
| Missing approval for the exact current candidate, no CI execution yet, or known unfinished CI state | Incomplete `queued`, no conclusion and no proof | Success after publishing |
| Draft PR, GitHub still calculating its merge candidate, or refs changed during evaluation | Incomplete `queued`, no proof | Success after publishing |
| Completed CI failure/cancellation, invalid/stale/mismatched evidence, malformed authorization, invalid authority or current explicit revocation | Completed failure, no proof | Failure, retaining normal workflow-failure notifications |
| Exact authorization and all trusted evidence verified | Completed success with bounded proof | Success |
| API, publication, credential or protected-environment error | No success is inferred; update to failure where publication is possible | Failure |

The App uses `queued`, not the literal `pending` API status, because GitHub reserves
`pending`, `waiting` and `requested` check-run statuses for GitHub Actions. It never uses
`neutral`, `skipped` or `success` to represent an unmet prerequisite. Both required checks
must still be satisfied, and incomplete checks cannot supply certified reusable evidence.
An outstanding acceptance check is updated/completed in place; a new evaluation after a
completed result supersedes it with a new check, so previous success cannot hide pending
or failure. Pending output has no conclusion or acceptance proof.

Ordinary absent/stale candidate authorization waits for a new exact decision. A malformed
App authorization record, unauthorized actor or current revocation fails; none falls back
to metadata standing authorization. CI is examined even while approval is missing, so a
real test/evidence failure is not disguised as awaiting approval.

The existing PR, CI-completion and fresh scoped-dispatch triggers reevaluate current refs.
Approval dispatch does not run CI, alter its evidence epoch or renew its freshness. Eligible
existing execution records are verified again with the same exact tree/policy, immutable
input, App provenance and freshness requirements. No application tests are dispatched by
the publisher. If GitHub has not calculated a merge ref yet, the subsequent CI completion
or a fresh owner refresh reevaluates it without starting tests.

Notification investigation: #136's missing-approval App checks were failures while the
publisher workflow itself succeeded. The 15 December 2026 15:43 UTC `ci_activity`
notification corresponds to genuine CSV-test failure in CI run `49578370475`. Publisher
run `49531605244` at 11:40 UTC has no retained job log, but its check annotation confirms
`Unable to fetch the information for the environment 'ci-gate' targeted by this job.`
That was a startup environment failure, before script execution. These observations do
not establish delivery of any particular email. Notification preferences are unchanged.

Local synthetic tests verify pending payloads cannot parse as success/reuse certificates,
pending-to-success reevaluation uses existing evidence without CI dispatch, actual CI and
evidence failures override missing approval, revocations and role limits remain blocking,
and only genuine failures propagate a failing publisher exit. Native settings remain
strict, with both required checks bound to App ID `6197592`.

After the separately approved Production policy release, finish live acceptance using a
disposable metadata PR: verify a queued App check blocks merge while a prerequisite is
absent, then becomes successful when valid prerequisites arrive, and verify an exact
revocation blocks merge and produces an actual failed publisher run. Do not send test
email or change notification settings automatically; confirm a configured recipient's
failure notification separately. Preserve standing metadata authorization and do not
release or merge probe application changes. Local tests and retained real notifications
do not substitute for this live check or prove email delivery.

References: [Check runs API](https://docs.github.com/en/rest/checks/runs),
[required check behavior](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/troubleshooting-required-status-checks),
[workflow notifications](https://docs.github.com/en/actions/concepts/workflows-and-actions/notifications-for-workflow-runs).

## Evidence and avoiding duplicate work

Development pushes no longer start a second matrix alongside their PR. Open a PR (including
to a development branch for dependency work) for automatic validation, or use manual CI for
a standalone development check. Testing pushes retain their post-merge CI route. Four permanent
branches and the development -> testing -> production integration route are preserved.

The five heavy suites may reuse an identical complete tree and execution fingerprint certified
by the App, including a reviewed PR execution. CI-policy changes no longer categorically discard
that already certified identical execution. Jobs/setup remain visible; only proved equivalent
suite execution is skipped. Different inputs, missing certification or manual CI execute fresh.
Concurrent runs do not borrow unfinished results. CI rerun attempts are not certificate sources; request a fresh manual full CI on the same-repository head (or a fresh PR event for a fork). Owner-dispatched full CI can satisfy acceptance when its actual complete tree matches the current merge candidate. Replaying a previous owner-approval workflow remains forbidden. Frontend-tier CI retains its compatible backend
selection and functional Chromium execution; this change does not claim reuse of frontend-tier
browser results or implement #82's independent deployment optimization.

Executed suites publish bounded input records **before** running candidate tests, with a small
timestamp boundary. The App checks artifact digests, provider timestamps, actual job/step results,
and matching before/after fingerprints. Deleting/recreating an input artifact during tests cannot
make it predate execution. Receipts for reuse point to the original App-certified executed suite;
reused/skipped results never become new execution sources or extend their lifetime.

Backend artifacts now use `ci-backend-2` and a version/epoch-aware manifest. Genuinely executed
PR/push/manual suites may export a clean tested image; the App independently verifies full source
coverage before that image can supply frontend CI. All image layers are inspected on export/load.
Source commit objects may be fetched read-only, never checked out/executed in a privileged job.

`.github/ci-security.json` defines an explicit evidence epoch. Old manifests/proofs cannot satisfy
the new version/epoch. At the separately approved history cutover, change the epoch in the frozen
sanitized graph before restarting Actions, invalidate caches/evidence, and certify fresh execution.
Do not migrate old attestations or relabel the old runtime. Preserve normal deployment attestation:
a freshly verified deployment records its actual new revision.

## App registration (owner action)

Create a **private** App in the repository owner's GitHub developer settings:

- Suggested name: `Sethani Vampire Database CI Gate` (choose a unique name if needed).
- Homepage: this repository's URL; webhooks **disabled**, no webhook events, no external service.
- Repository permissions: Actions/read, Checks/read and write, Contents/read, Pull requests/read;
  Metadata/read is automatic. No account/organization permissions or other repository permissions.
- Install only on `Sethani/vampiredatabase`.

Record the public App ID and installation ID. Download its private key into protected local storage
outside Git/OneDrive; never paste it into chat, issues, command arguments or source. The prepared
protected owner-review setup directory can hold the PEM until its approved secure installation.
App registration/installation is not approval to activate production settings or move existing keys.

Generate the concrete settings proposal locally once those IDs are available:

```text
python scripts/security_operator.py plan --app-id APP_ID --installation-id INSTALLATION_ID --output target/security-settings-plan.json
```

With no IDs the default plan is an incomplete template. Even with IDs, a proposal does not claim live activation acceptance. Review its exact rules, selectors,
secret names and runner scope; activation is a separate owner decision. The tool does not apply
settings. Use authenticated native GitHub APIs for the reviewed plan after approval, preserving
read-only snapshots of existing settings for recovery. Never replace unrelated rulesets.

## Staged rollout and separate approvals

Automatic deployment uses `push` on the `production` branch, not the closed-PR event.
GitHub evaluates a closed-PR deployment as `refs/pull/N/merge`, which the production-only
environment correctly rejects. The branch-context workflow checks out the exact triggered SHA
and resolves its release PR through GitHub metadata: one merged internal Production PR, exact
merge SHA and both merge parents, and the still-current Production ref. Missing, ambiguous,
external, forced or superseded releases fail closed before credential access. Direct pushes
without that association do not authorize deployment. Bootstrap additionally requires the owner
actor and owner merger; after activation the existing exact-candidate App checks remain mandatory.
Only verified metadata may take the no-deploy route outside Testing. The protected job repeats
authorization before its credential-bearing step; runtime-delta routing and post-health attestation
are unchanged. Keep the environment's sole `production` branch policy, with no PR-ref or tag exception.
A successful manual deployment does not satisfy automatic-route acceptance: verify an approved
automatic release through the protected environment before retiring legacy credentials or the runner.

1. **Source review and Testing.** Run local policy/adversarial tests and workflow lint. Merge the
   approved implementation through normal Testing review/CI. Do not select the real legacy runner
   for any negative test. All current test/preview and production data remain untouched.
2. **Stage environments before the Production source release.** After specific settings/credential
   transfer approval, create `production` and `ci-gate` environments with custom branch policies
   accepting only the branch `production`, with no broad tag/wildcard selector. Preserve existing
   environment rules if any; unexpected existing settings require review. Personal Pro supports
   private environment secrets/branch policies but not private required environment reviewers.
   This design relies on owner-App authorization and trusted release refs; it does not pretend a
   native private reviewer gate exists.
3. **Secure inputs, no rotations.** Stage the existing five `VPS_SSH_*` values in `production` and
   the App's new private key in `ci-gate`. GitHub secret APIs cannot read old values back. Use an
   existing protected owner-controlled recovery copy/local file or approved private transfer, not
   a new deploy credential, public issue or printed resolved configuration. `gh secret set NAME
   --env ENVIRONMENT` accepts the value through standard input; never use `--body SECRET` arguments.
   Keep repository copies temporarily until a normal deployment proves environment-scoped values. Set `PROD_ENVIRONMENT_READY=true` only after environment branch restrictions and every expected environment secret name are verified. Without this explicit staging flag, the new release workflow fails before the credential-bearing job rather than silently falling back to repository secrets in an auto-created environment.
4. **Approved Production source rollout.** Merge testing -> production with separate approval.
   Before App activation, private bootstrap accepts only the owner's release actor. The new
   workflow has no legacy runner/SSH transport jobs, uses the protected environment, checks owner
   acceptance before reading VPS credentials and preserves the existing forced `check`/`deploy SHA`
   SSH mechanism. Direct metadata skips the credential-bearing job. Testing releases read the
   runtime marker inside that job before deciding whether deployment is needed. Verify health,
   actual revision, backup and preserved database/storage/tunnel identity.
5. **Retire legacy exposure after explicit approval.** Verify the repository runner is the expected
   idle legacy production runner before deleting only its repository association. Do not remove
   Windows files, backup tasks, VPS accounts or SSH/Tailscale/Cloudflare configuration. Unknown or
   busy runners block the operation. After new-environment deployment and recovery-copy confirmation,
   retire the listed repository-level VPS/legacy production secret copies. Do not print their values
   or claim deletion is reversible without the protected recovery inputs. Activation requires no
   production-capable/unclassified repository runners and no exposed production repository secrets.
6. **Enable publisher and certify fresh evidence.** Set reviewed App/installation IDs and
   `CI_GATE_ENABLED=true` only after environment scope and source readiness. A fresh owner dispatch
   may supply `baseline_run_id` for the already completed full Testing/source rollout run if its
   exact tree/policy/epoch and immutable input records match. This avoids an unnecessary extra heavy
   bootstrap run. Otherwise execute one manual full CI and certify it. Do not use pre-epoch evidence.
7. **Live probes, then native rules.** Use a harmless metadata PR to prove the actual App identity and
   standing route. Validate negative owner/CI cases and that an ordinary Actions check with the same
   name cannot satisfy the App-bound rule. Test on a disposable branch/probe before locking permanent
   branches. Apply only the reviewed named rulesets with the actual integration ID, strict up-to-date
   checks, PR requirement, branch-specific App acceptance/owner checks, no permanent bypass, and no
   force pushes/deletions. Development rules protect destruction without requiring PRs for every push.
   Keep all four permanent branches and Jennifer's independent work. Verify settings by reading native
   rules back. Do not mark done solely from local mocks.
8. **Actions settings and public transition.** After all reviewed workflows use immutable action SHAs (including reviewed synchronization into Jennifer's preserved divergent branch),
   apply the reviewed GitHub-owned-action allowlist/SHA requirement and read-only workflow defaults.
   Public fork approval of all outside collaborators is an additional publication-time control;
   GitHub rejects configuring that public-fork endpoint while this repository is private. Record the
   current limitation and apply/verify it with the separately approved visibility transition, not
   as evidence that untrusted code is safe on a production runner. Removing the runner association
   and isolating all production credentials are required beforehand regardless of fork approval.

Keep #103 In review until rollout and representative positive full/frontend/metadata/reused routes
and negative authorization cases pass. Keep #102 open for licensing/rights, sensitive-history and
ancillary cleanup, approved rewrite/fresh baseline and final publication acceptance.

## Recovery and maintenance

There is no permanent administrator/App bypass. Before activation preserve native settings JSON,
the actual App IDs and protected credential recovery paths (not values in ordinary reports).
If the App is unavailable, merging stops; the current production application keeps running.
The owner retains repository administrative settings access and can restore the reviewed prior
rules or temporarily disable only the affected named rule after separate emergency approval.
Do not merge with `--admin` or silently accept ordinary Actions checks. Recreating a removed legacy
runner is not part of routine rollback and must not reopen production execution to public PRs.
Existing VPS SSH administration and backup/recovery remain independent.

A history rewrite requires its own frozen heads, exact update manifest and temporarily scoped
protection exception. Restore and verify rules immediately afterward, replace clones, change the
evidence epoch and produce a fresh trusted baseline. No historical attestation reconstruction,
permanent unsanitized archive or infrastructure replacement is required by this package.

## Local validation

```text
python -m unittest discover -s scripts -p "test_ci_*.py" -v
python scripts/validate_metadata.py
python scripts/security_operator.py plan
actionlint .github/workflows/ci.yml .github/workflows/deploy-production.yml .github/workflows/repository-gate.yml
```

Tests use synthetic Git repositories, mocked provider records and dummy App identities. They never
contact production, consume an App key, authenticate as application users or run hostile code on
the actual attached runner. Hosted validation is consolidated only after local tests pass.

References: [trusted default-branch PR target behavior](https://docs.github.com/en/actions/reference/security/securely-using-pull_request_target),
[App check identity](https://docs.github.com/en/rest/checks/runs),
[native rulesets](https://docs.github.com/en/rest/repos/rules),
[private/public environment feature limits](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments).
