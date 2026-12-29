"""Scoped approval bridge and reviewable security plans.

Default operations only write local plans. This tool never rewrites Git history,
rotates credentials, changes visibility or applies repository settings implicitly.
Run the approval bridge only from the reviewed/released checkout, after authorized human approval.
"""
import argparse
import datetime as dt
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

import ci_proof
import repository_policy as policy
import release_context
from ci_policy import git

REPOSITORY = "Sethani/vampiredatabase"
ROOT = Path(__file__).resolve().parents[1]
VPS_SECRETS = ("VPS_SSH_HOST", "VPS_SSH_PORT", "VPS_SSH_USER", "VPS_SSH_PRIVATE_KEY", "VPS_SSH_KNOWN_HOSTS")
LEGACY_SECRETS = ("PROD_DEPLOY_MODE", "PROD_REPO_PATH", "PROD_SSH_HOST", "PROD_SSH_PORT", "PROD_SSH_PRIVATE_KEY", "PROD_SSH_USER")


def api(path, method="GET", body=None):
    args = ["gh", "api", path, "-X", method]
    incoming = None
    if body is not None:
        args += ["--input", "-"]
        incoming = json.dumps(body)
    result = subprocess.run(args, input=incoming, text=True, encoding="utf-8", capture_output=True, timeout=60)
    if result.returncode:
        raise ValueError("GitHub request failed; inspect permissions without printing secret inputs")
    return json.loads(result.stdout) if result.stdout.strip() else {}


def settings_plan(app_id, installation_id):
    if app_id == 15368 or app_id < 0 or installation_id < 0:
        raise ValueError("Use a dedicated repository App, not GitHub Actions")
    release_rules = []
    for branch in ("testing", "production"):
        release_rules.append({
            "name": "VD reviewed " + branch, "target": "branch", "enforcement": "active",
            "bypass_actors": [], "conditions": {"ref_name": {"include": ["refs/heads/" + branch], "exclude": []}},
            "rules": [
                {"type": "deletion"}, {"type": "non_fast_forward"},
                {"type": "pull_request", "parameters": {
                    "required_approving_review_count": 0, "dismiss_stale_reviews_on_push": True,
                    "require_code_owner_review": False, "require_last_push_approval": False,
                    "required_review_thread_resolution": True,
                    "allowed_merge_methods": ["merge"]}},
                {"type": "required_status_checks", "parameters": {
                    "strict_required_status_checks_policy": True,
                    "do_not_enforce_on_create": False,
                    "required_status_checks": [{"context": ci_proof.CHECKS[branch], "integration_id": app_id},
                                               {"context": "VD " + branch + " owner approval", "integration_id": app_id}]}}
            ]})
    development = {
        "name": "VD permanent development branches", "target": "branch", "enforcement": "active",
        "bypass_actors": [], "conditions": {"ref_name": {
            "include": ["refs/heads/dev-ben", "refs/heads/dev-jen"], "exclude": []}},
        "rules": [{"type": "deletion"}, {"type": "non_fast_forward"}]}
    return {
        "version": 1, "repository": REPOSITORY, "identifiers_configured": app_id > 0 and installation_id > 0, "ready_for_activation": False,
        "app_id": app_id, "installation_id": installation_id,
        "rulesets": [*release_rules, development],
        "environments": {name: {"deployment_branch_policy": {"protected_branches": False,
                            "custom_branch_policies": True}, "branch_policies": [{"name": "production", "type": "branch"}]}
                         for name in ("production", "ci-gate")},
        "repository_variable_after_verified_environment_staging": {"PROD_ENVIRONMENT_READY": "true"},
        "repository_variables_after_bootstrap": {"CI_GATE_APP_ID": str(app_id),
            "CI_GATE_INSTALLATION_ID": str(installation_id), "CI_GATE_ENABLED": "true"},
        "actions_permissions_after_source_rollout": {"enabled": True, "allowed_actions": "selected",
                                                     "sha_pinning_required": True},
        "selected_actions": {"github_owned_allowed": True, "verified_allowed": False, "patterns_allowed": []},
        "workflow_permissions": {"default_workflow_permissions": "read", "can_approve_pull_request_reviews": False},
        "public_fork_policy_after_visibility_approval": {"approval_policy": "all_external_contributors"},
        "production_environment_secret_names": list(VPS_SECRETS),
        "ci_gate_environment_secret_names": ["CI_GATE_PRIVATE_KEY"],
        "repository_secret_copies_to_retire_after_validation_and_approval": list(VPS_SECRETS + LEGACY_SECRETS),
        "legacy_runner_removal": {"expected_name": "vampiredatabase-production", "require_idle": True},
        "notes": ["Owner approval is represented by exact-candidate App checks; zero native review count avoids self-approval deadlock.",
                  "No permanent bypass. A history-rewrite exception needs a separate frozen-ref maintenance plan and approval.",
                  "Do not enable App-required rules before a real successful App check and negative acceptance are verified.",
                  "Stage environment secrets before the source Production rollout; retire repository copies only afterward.",
                  "Never retrieve secret values through GitHub APIs; use protected owner-controlled local inputs."]}


def approval(pr_number, scope, reviewed_tree, reviewed_policy, apply, decision="approve",
             reviewed_head=None, reviewed_base=None):
    actor = api("user")["login"]
    settings = ci_proof.config(ROOT)
    pr = api(f"repos/{REPOSITORY}/pulls/{int(pr_number)}")
    origin = git(ROOT, "remote", "get-url", "origin").decode().strip().removesuffix(".git")
    if origin != "https://github.com/" + REPOSITORY:
        raise ValueError("Approval checkout origin differs")
    fetched = subprocess.run(["git", "fetch", "--no-tags", "origin",
                              f"+refs/pull/{int(pr_number)}/merge:refs/gate/{int(pr_number)}/merge",
                              "+refs/heads/production:refs/gate/default"], cwd=ROOT, capture_output=True, timeout=60,
                             env=dict(os.environ, GIT_TERMINAL_PROMPT="0", GCM_INTERACTIVE="Never"))
    if fetched.returncode:
        raise ValueError("Current candidate cannot be fetched")
    merge = git(ROOT, "rev-parse", f"refs/gate/{int(pr_number)}/merge").decode().strip()
    default = git(ROOT, "rev-parse", "refs/gate/default").decode().strip()
    if git(ROOT, "rev-parse", "HEAD").decode().strip() != default or git(ROOT, "status", "--porcelain", "--untracked-files=no").strip():
        raise ValueError("Approval bridge requires a clean checkout of the released Production revision")
    current = policy.candidate(ROOT, pr, merge, default, REPOSITORY)
    role = policy.approval_role(settings, actor, current)
    value = {**current, "repository": REPOSITORY, "actor": actor, "actor_role": role}
    if scope != current["scope"]:
        raise ValueError("Approval scope differs: CI/build changes require explicit policy scope")
    if decision not in ("approve", "revoke"):
        raise ValueError("Unknown authorization decision")
    if apply and any(reviewed != current[key] for key, reviewed in (
            ("head_sha", reviewed_head), ("base_sha", reviewed_base),
            ("tree", reviewed_tree), ("policy", reviewed_policy))):
        raise ValueError("Review the current head, base, tree and policy before publishing approval")
    # Do not silently convert a preceding review into approval after a concurrent target/head update.
    fresh = api(f"repos/{REPOSITORY}/pulls/{int(pr_number)}")
    if (fresh.get("state") != "open" or fresh.get("draft")
            or fresh["head"]["sha"] != current["head_sha"] or fresh["base"]["sha"] != current["base_sha"]):
        raise ValueError("Candidate changed while preparing approval")
    if apply:
        inputs = {"approval_pr": str(pr_number), "approval_decision": decision,
                  **{"approval_" + key: current[key] for key in ("head_sha", "base_sha", "tree", "policy", "scope")}}
        api(f"repos/{REPOSITORY}/actions/workflows/repository-gate.yml/dispatches", "POST",
            {"ref": "production", "inputs": inputs})
        print("Exact scoped decision dispatched to the default-branch App publisher; wait for its target-specific check")
    else:
        print(json.dumps({"approval_preview": value, "published": False}, indent=2))


def verify_release():
    event = release_context.load()
    settings = ci_proof.config()
    if os.environ.get("GITHUB_REF") != "refs/heads/production":
        raise ValueError("Release authorization requires the production ref")
    actor = os.environ.get("GITHUB_ACTOR")
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
        if actor not in settings["approval_actors"] or os.environ.get("GITHUB_TRIGGERING_ACTOR", actor) != actor:
            raise ValueError("Manual production operations require the current owner actor")
        if event.get("inputs", {}).get("operation") == "check-vps":
            return  # Read-only owner check does not authorize an application deployment.
    if os.environ.get("CI_GATE_ENABLED") != "true":
        if actor not in settings["approval_actors"]:
            raise ValueError("Private bootstrap release requires the owner")
        if (os.environ["GITHUB_EVENT_NAME"] != "workflow_dispatch"
                and event["pull_request"].get("merged_by", {}).get("login") not in settings["approval_actors"]):
            raise ValueError("Private bootstrap release requires an owner-merged PR")
        print("Owner-authorized private bootstrap; App activation remains outstanding")
        return
    repository = os.environ["GITHUB_REPOSITORY"]
    sha = git(".", "rev-parse", "HEAD").decode().strip()
    now = dt.datetime.now(dt.timezone.utc)
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
        checks = api(f"repos/{repository}/commits/{sha}/check-runs?app_id={ci_proof.app_id()}&per_page=100&filter=all")
        if checks.get("total_count", 101) > 100:
            raise ValueError("Baseline check pagination unresolved")
        matches = [c for c in checks["check_runs"] if c["name"] == ci_proof.BASELINE]
        if not matches:
            raise ValueError("Manual deployment requires a fresh App-certified full Production baseline")
        proof = ci_proof.parse(max(matches, key=lambda c: c["id"]), settings["evidence_epoch"], now)
        if proof["checkout_sha"] != sha or not all(ci_proof.executed(proof, suite) for suite in policy.SUITES):
            raise ValueError("Incomplete manual production baseline")
        return {"mode": "manual-owner", "proof": proof, "owner_actor": actor}
    pr = event.get("pull_request", {})
    if pr.get("merged") is not True or pr.get("base", {}).get("ref") != "production":
        raise ValueError("Unexpected release event")
    if pr.get("head", {}).get("repo", {}).get("full_name") != repository:
        raise ValueError("External release source")
    head = pr["head"]["sha"]
    checks = api(f"repos/{repository}/commits/{head}/check-runs?app_id={ci_proof.app_id()}&per_page=100&filter=all")
    if checks.get("total_count", 101) > 100:
        raise ValueError("Acceptance check pagination unresolved")
    matches = [c for c in checks["check_runs"] if c["name"] == ci_proof.CHECKS["production"]]
    if not matches:
        raise ValueError("No Production acceptance from the dedicated App")
    proof = ci_proof.parse(max(matches, key=lambda c: c["id"]), settings["evidence_epoch"], now)
    owner_checks = [c for c in checks["check_runs"] if c["name"] == "VD production owner approval" and c.get("app", {}).get("id") == ci_proof.app_id()]
    if not owner_checks:
        raise ValueError("Owner decision is missing")
    owner_check = max(owner_checks, key=lambda c: c["id"])
    text = owner_check.get("output", {}).get("text", "")
    if owner_check.get("conclusion") != "success" or owner_check.get("status") != "completed" or not text.startswith(policy.APPROVAL_MARKER):
        raise ValueError("Owner decision is revoked or incomplete")
    decision = json.loads(text[len(policy.APPROVAL_MARKER):])
    policy.approval_record_role(settings, proof, decision)  # Delegates can never authorize Production.
    if decision.get("epoch") != settings["evidence_epoch"] or decision.get("repository") != repository or any(decision.get(k) != proof.get(k) for k in ("head_sha", "base_sha", "tree", "policy", "scope", "number", "base_ref")):
        raise ValueError("Owner decision differs from the accepted release")
    parents = git(".", "show", "-s", "--format=%P", sha).decode().split()
    if (len(parents) != 2 or parents[1] != head or proof.get("base_sha") != parents[0]
            or proof.get("number") != pr["number"] or proof.get("base_ref") != "production"
            or proof["tree"] != git(".", "rev-parse", sha + "^{tree}").decode().strip()
            or proof["policy"] != policy.policy_digest(".", sha)):
        raise ValueError("Release differs from the accepted Production candidate")
    return {"mode": "automatic", "proof": proof,
            "owner_actor": decision.get('actor', decision.get('owner')), 'release_pr': pr['number'],
            'base_sha': parents[0], 'head_sha': parents[1]}


def release_receipt(output):
    """Only the independently verified protected workflow may construct this receipt."""
    from deployment_receipt import validate
    result = verify_release()
    if not result:
        raise ValueError('A protected App-verified release is required')
    sha = git('.', 'rev-parse', 'HEAD').decode().strip()
    value = {'version': 1, 'repository': os.environ['GITHUB_REPOSITORY'], 'source_sha': sha,
             'tree': result['proof']['tree'], 'policy': result['proof']['policy'],
             'app_id': ci_proof.app_id(), 'deployment_run': int(os.environ['GITHUB_RUN_ID']),
             'ci_run': result['proof']['run_id'], **{k: v for k, v in result.items() if k != 'proof'}}
    validate('.', value, sha)
    output.write_text(json.dumps(value), encoding='utf-8')
    os.chmod(output, 0o600)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="operation", required=True)
    plan = commands.add_parser("plan")
    plan.add_argument("--app-id", type=int, default=0)
    plan.add_argument("--installation-id", type=int, default=0)
    plan.add_argument("--output", type=Path, default=Path("target/security-settings-plan.json"))
    approve = commands.add_parser("approve")
    approve.add_argument("--pr", type=int, required=True)
    approve.add_argument("--scope", choices=("application", "policy"), required=True)
    approve.add_argument("--decision", choices=("approve", "revoke"), default="approve")
    approve.add_argument("--reviewed-tree")
    approve.add_argument("--reviewed-policy")
    approve.add_argument("--reviewed-head")
    approve.add_argument("--reviewed-base")
    approve.add_argument("--apply", action="store_true", help="Dispatch only after an authorized human approves this exact candidate")
    commands.add_parser("verify-release")
    receipt = commands.add_parser('release-receipt')
    receipt.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.operation == "plan":
        value = settings_plan(args.app_id, args.installation_id)
        args.output.parent.mkdir(exist_ok=True, parents=True)
        args.output.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
        print("Local plan written; no repository settings were changed")
    elif args.operation == "approve":
        approval(args.pr, args.scope, args.reviewed_tree, args.reviewed_policy, args.apply, args.decision,
                 args.reviewed_head, args.reviewed_base)
    elif args.operation == 'release-receipt':
        release_receipt(args.output)
    else:
        verify_release()


if __name__ == "__main__":
    try:
        main()
    except Exception:
        raise SystemExit("Security operation refused; no implicit approval or settings bypass") from None
