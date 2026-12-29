"""Default-branch-only GitHub App publisher. Never checks out or executes candidate code.

CI outputs are bounded JSON data. No candidate artifacts are extracted into this job.
App credentials stay in this process and are never passed to candidate jobs.
"""
import base64
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time
import urllib.error
import urllib.request

import ci_evidence as evidence
import ci_proof
import repository_policy as policy
from ci_policy import git


class AwaitingPrerequisite(Exception):
    """Only expected, positively identified prerequisites may produce a pending check."""
    REASONS = {
        "approval": "Waiting for authorized approval of this exact candidate.",
        "ci": "Waiting for this candidate's CI execution to complete.",
        "merge": "Waiting for GitHub to calculate the current merge candidate.",
        "candidate": "Candidate changed during evaluation; waiting for current-ref reevaluation.",
        "draft": "Waiting for the pull request to be ready for review.",
    }

    def __init__(self, reason):
        super().__init__(self.REASONS[reason])


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        raise ValueError("GitHub API redirects are not accepted")


def request(path, token, method="GET", body=None):
    if not path.startswith("/") or ".." in path or "?" in path.split("/", 2)[1]:
        raise ValueError("Invalid API path")
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request("https://api.github.com" + path, data=data, method=method,
                                 headers={"Authorization": "Bearer " + token,
                                          "Accept": "application/vnd.github+json",
                                          "User-Agent": "vampiredatabase-repository-gate",
                                          "Content-Type": "application/json", "X-GitHub-Api-Version": "2022-11-28"})
    try:
        with urllib.request.build_opener(NoRedirect()).open(req, timeout=30) as response:
            raw = response.read(2_000_001)
    except urllib.error.HTTPError as error:
        raise ValueError("GitHub API request failed: HTTP " + str(error.code)) from None
    if len(raw) > 2_000_000:
        raise ValueError("GitHub API response exceeds limit")
    return json.loads(raw) if raw else {}


def installation_token(app_id, installation_id, key, repository_id):
    def encode(data):
        return base64.urlsafe_b64encode(data).rstrip(b"=")
    now = int(time.time())
    message = encode(b'{"alg":"RS256","typ":"JWT"}') + b"." + encode(json.dumps({
        "iat": now - 60, "exp": now + 540, "iss": str(app_id)}).encode())
    with tempfile.TemporaryDirectory(prefix="vd-app-sign-") as temporary:
        file = Path(temporary) / "key.pem"
        file.write_text(key, encoding="ascii")
        file.chmod(0o600)
        result = subprocess.run(["openssl", "dgst", "-sha256", "-sign", str(file)],
                                input=message, capture_output=True, timeout=15)
        if result.returncode:
            raise ValueError("Cannot sign GitHub App authentication")
    jwt = (message + b"." + encode(result.stdout)).decode("ascii")
    response = request(f"/app/installations/{int(installation_id)}/access_tokens", jwt, "POST", {
        "repository_ids": [int(repository_id)],
        "permissions": {"checks": "write", "actions": "read", "contents": "read", "pull_requests": "read"}})
    return response["token"]


class Gate:
    def __init__(self, repository, token, settings, app_id):
        if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repository):
            raise ValueError("Invalid repository")
        self.repository, self.token, self.settings, self.app_id = repository, token, settings, app_id
        self.default = git(".", "rev-parse", "HEAD").decode().strip()
        os.environ["GH_TOKEN"] = token
        evidence.DEADLINE = time.monotonic() + 480

    def api(self, path, method="GET", body=None):
        return request("/repos/" + self.repository + "/" + path, self.token, method, body)

    def pages(self, path):
        result = []
        for page in range(1, 21):
            values = self.api(path + ("&" if "?" in path else "?") + f"per_page=100&page={page}")
            if not isinstance(values, list):
                raise ValueError("Unexpected paginated response")
            result.extend(values)
            if len(values) < 100:
                return result
        raise ValueError("Pagination limit exceeded")

    def fetch(self, number):
        # Fetch objects into private audit refs, never into the worktree and never from a supplied URL.
        env = dict(os.environ, GIT_CONFIG_COUNT="2", GIT_CONFIG_KEY_0="http.https://github.com/.extraheader",
                   GIT_CONFIG_VALUE_0="AUTHORIZATION: basic " + base64.b64encode(("x-access-token:" + self.token).encode()).decode(),
                   GIT_CONFIG_KEY_1="core.hooksPath", GIT_CONFIG_VALUE_1="/dev/null", GIT_TERMINAL_PROMPT="0")
        result = subprocess.run(["git", "fetch", "--no-tags", "--no-recurse-submodules", "origin",
                                 f"+refs/pull/{int(number)}/head:refs/gate/{int(number)}/head",
                                 f"+refs/pull/{int(number)}/merge:refs/gate/{int(number)}/merge"],
                                env=env, capture_output=True, timeout=60)
        if result.returncode:
            raise ValueError("Current merge candidate is unavailable")
        return git(".", "rev-parse", f"refs/gate/{int(number)}/merge").decode().strip()

    def records(self, run_id):
        response = self.api(f"actions/runs/{int(run_id)}/artifacts?per_page=100")
        if response.get("total_count", 101) > 100:
            raise ValueError("Artifact pagination is unresolved")
        records, reuses, prepared = {}, {}, {}
        for artifact in response["artifacts"]:
            name = artifact["name"]
            for suite in (*policy.SUITES, "metadata"):
                if name == f"ci-prepared-{suite}-1":
                    if suite in prepared or artifact.get("expired") or artifact.get("workflow_run", {}).get("id") != run_id:
                        raise ValueError("Ambiguous immutable input record")
                    prepared[suite] = (evidence.read_record(artifact, member="pending.json"), artifact)
                if name == f"ci-evidence-{suite}-1":
                    if suite in records or artifact.get("expired") or artifact.get("workflow_run", {}).get("id") != run_id:
                        raise ValueError("Ambiguous or expired execution evidence")
                    records[suite] = evidence.read_record(artifact)
                if name == f"ci-reuse-{suite}-1":
                    if suite in reuses or artifact.get("expired") or artifact.get("workflow_run", {}).get("id") != run_id:
                        raise ValueError("Ambiguous reuse receipt")
                    # The receipt is the same bounded evidence.json envelope; it is not executable.
                    reuses[suite] = evidence.read_record(artifact, member="reuse.json")
        return records, reuses, prepared

    def reuse(self, receipts, current, run_id):
        result = {}
        now = dt.datetime.now(dt.timezone.utc)
        for suite, receipt in receipts.items():
            if (receipt.get("version") != 2 or receipt.get("epoch") != self.settings["evidence_epoch"]
                    or receipt.get("tree") != current["tree"] or receipt.get("suite") != suite
                    or receipt.get("sha") != current["checkout_sha"] or receipt.get("run_id") != run_id):
                raise ValueError("Reuse receipt belongs to a different candidate")
            source = self.api(f"actions/runs/{int(receipt['source_run_id'])}")
            proof = ci_proof.certified(self.api, source, self.settings["evidence_epoch"], now)
            if proof["tree"] != current["tree"] or proof["policy"] != current["policy"]:
                raise ValueError("Original execution inputs differ")
            if not ci_proof.executed(proof, suite, receipt.get("fingerprint")):
                raise ValueError("Reuse cannot be transitive or renew execution freshness")
            result[suite] = receipt["fingerprint"]
        return result

    def execution(self, current, pr=None, supplied_run=None):
        workflow = self.api("actions/workflows/ci.yml")["id"]
        if supplied_run:
            runs = [supplied_run]
        else:
            response = self.api(f"actions/workflows/ci.yml/runs?head_sha={current['head_sha']}&per_page=100")
            if response.get("total_count", 101) > 100:
                raise ValueError("CI pagination is unresolved")
            runs = response["workflow_runs"]
        # GitHub can omit fork PR associations; the exact head, registered workflow,
        # event and provider-bound complete checkout tree remain mandatory.
        def related(run):
            if pr is None:
                return True
            if run.get("event") == "pull_request":
                return not run.get("pull_requests") or any(p.get("number") == pr["number"] for p in run["pull_requests"])
            return (run.get("event") == "workflow_dispatch"
                    and run.get("actor", {}).get("login") in self.settings["approval_actors"]
                    and pr["head"]["repo"]["full_name"] == self.repository
                    and run.get("head_repository", {}).get("full_name") == self.repository
                    and run.get("head_branch") == pr["head"]["ref"])
        matches = [r for r in runs if r.get("head_sha") == current["head_sha"] and r.get("workflow_id") == workflow
                   and r.get("path") == ".github/workflows/ci.yml" and r.get("run_attempt") == 1 and related(r)]
        if not matches:
            if runs:
                raise ValueError("Available CI executions have invalid candidate/workflow identities")
            raise AwaitingPrerequisite("ci")
        run = max(matches, key=lambda value: value["id"])
        if run.get("status") in ("queued", "in_progress", "waiting", "pending", "requested") and not run.get("conclusion"):
            raise AwaitingPrerequisite("ci")
        if run.get("status") != "completed" or run.get("conclusion") != "success":
            raise ValueError("Current candidate CI failed or has an invalid execution state")
        age = dt.datetime.now(dt.timezone.utc) - dt.datetime.fromisoformat(run["created_at"].replace("Z", "+00:00"))
        if not dt.timedelta(0) <= age <= dt.timedelta(hours=6):
            raise ValueError("Current candidate CI is expired or future-dated")
        if pr is not None and run.get("event") not in ("pull_request", "workflow_dispatch"):
            raise ValueError("Expected pull request or fresh owner-dispatched full validation")
        response = self.api(f"actions/runs/{run['id']}/attempts/1/jobs?per_page=100")
        if response.get("total_count", 101) > 100:
            raise ValueError("Job pagination is unresolved")
        records, receipts, prepared = self.records(run["id"])
        if any(record.get("run_id") != run["id"] for record in records.values()):
            raise ValueError("Artifact execution identity mismatch")
        identity = records.get("metadata", {})
        if any(identity.get(key) != value for key, value in {
                "version": 2, "epoch": self.settings["evidence_epoch"], "run_id": run["id"],
                "tree": current["tree"]}.items()) or not ci_proof.SHA.fullmatch(identity.get("sha", "")):
            raise ValueError("CI did not validate the current merge tree")
        tested = self.api("git/commits/" + identity["sha"])
        if tested["tree"]["sha"] != current["tree"]:
            raise ValueError("Tested Git object differs from the current complete tree")
        execution_current = {**current, "checkout_sha": identity["sha"]}
        by_name = policy.job_map(response["jobs"])
        for suite, name in policy.SUITES.items():
            job = by_name.get(name, {})
            if policy.steps(job).get("Execute suite") != "success":
                continue
            before, artifact = prepared.get(suite, ({}, {}))
            after = records.get(suite, {})
            if any(before.get(key) != after.get(key) for key in ("version", "epoch", "suite", "sha", "tree", "fingerprint", "run_id")) or not before:
                raise ValueError("Candidate execution changed its immutable input record")
            job_steps = {entry["name"]: entry for entry in job["steps"]}
            uploaded = job_steps.get("Publish inputs before executing candidate tests", {})
            execute = job_steps["Execute suite"]
            created = dt.datetime.fromisoformat(artifact["created_at"].replace("Z", "+00:00"))
            started = dt.datetime.fromisoformat(execute["started_at"].replace("Z", "+00:00"))
            finished = dt.datetime.fromisoformat(uploaded["completed_at"].replace("Z", "+00:00"))
            if uploaded.get("conclusion") != "success" or not created <= finished < started:
                raise ValueError("Execution inputs were not published immutably before untrusted tests")
        reused = self.reuse(receipts, execution_current, run["id"])
        suites = policy.coverage(response["jobs"], current["tier"], records, execution_current,
                                 self.settings["evidence_epoch"], reused)
        return {"version": 2, "epoch": self.settings["evidence_epoch"], **execution_current,
                "run_id": run["id"], "run_created_at": run["created_at"], "suites": suites,
                "run_event": run["event"], "head_branch": run["head_branch"], "workflow_id": run["workflow_id"],
                "run_attempt": run["run_attempt"], "head_repository": run["head_repository"]["full_name"]}

    def publish(self, sha, name, external_id, proof=None, error=None, pending=None):
        if sum(value is not None for value in (proof, error, pending)) != 1:
            raise ValueError("Acceptance publication requires exactly one outcome")
        body = {
            "name": name, "head_sha": sha, "external_id": external_id,
            "status": "queued" if pending is not None else "completed",
            "output": {"title": "Acceptance pending" if pending is not None else "Acceptance blocked" if error else "Verified repository acceptance",
                       "summary": pending or error or "Current candidate, owner authorization and tier coverage verified by the dedicated App.",
                       "text": "" if proof is None else ci_proof.MARKER + json.dumps(proof, separators=(",", ":"))}}
        if pending is None:
            body["conclusion"] = "failure" if error else "success"
        checks = self.api(f"commits/{sha}/check-runs?app_id={self.app_id}&per_page=100&filter=all")
        if checks.get("total_count", 101) > 100:
            raise ValueError("Acceptance publication pagination is unresolved")
        matching = [c for c in checks["check_runs"] if c["name"] == name and c.get("app", {}).get("id") == self.app_id]
        latest = max(matching, key=lambda c: c["id"]) if matching else None
        if latest and latest.get("status") in ("queued", "in_progress"):
            # Complete/update the same outstanding check; do not leave orphan pending checks.
            body.pop("head_sha")
            self.api(f"check-runs/{int(latest['id'])}", "PATCH", body)
        else:
            self.api("check-runs", "POST", body)

    def owner_check(self, current):
        checks = self.api(f"commits/{current['head_sha']}/check-runs?app_id={self.app_id}&per_page=100&filter=all")
        if checks.get("total_count", 101) > 100:
            raise ValueError("Owner approval pagination unresolved")
        name = "VD " + current["base_ref"] + " owner approval"
        matching = [c for c in checks["check_runs"] if c["name"] == name and c.get("app", {}).get("id") == self.app_id]
        if not matching:
            return None
        latest = max(matching, key=lambda value: value["id"])
        text = latest.get("output", {}).get("text", "")
        if not isinstance(text, str) or len(text) > 4000 or not text.startswith(policy.APPROVAL_MARKER):
            raise ValueError("Malformed App authorization record")
        value = json.loads(text[len(policy.APPROVAL_MARKER):])
        if not isinstance(value, dict):
            raise ValueError("Malformed App authorization identity")
        matches = (value.get("repository") == self.repository and value.get("epoch") == self.settings["evidence_epoch"]
                   and all(value.get(key) == current[key] for key in
                           ("head_sha", "base_sha", "tree", "policy", "scope", "number", "base_ref")))
        return latest if matches else None

    def owner_approved(self, current):
        try:
            self.require_approval(current)
            return True
        except (AwaitingPrerequisite, ValueError, KeyError, TypeError):
            return False

    def require_approval(self, current):
        latest = self.owner_check(current)
        if latest is not None:
            value = json.loads(latest["output"]["text"][len(policy.APPROVAL_MARKER):])
            # Validate authority/decision before treating an unfinished check as waiting.
            policy.approval_record_role(self.settings, current, value)
            if latest.get("status") in ("queued", "in_progress") and not latest.get("conclusion"):
                raise AwaitingPrerequisite("approval")
            if latest.get("status") != "completed" or latest.get("conclusion") != "success":
                raise ValueError("Current authorization is invalid or revoked")
            return
        if not policy.standing_metadata(current):
            raise AwaitingPrerequisite("approval")

    def standing_approval(self, current):
        if not policy.standing_metadata(current) or self.owner_check(current) is not None:
            return
        value = {**current, "repository": self.repository, "epoch": self.settings["evidence_epoch"],
                 "owner": "standing-metadata-policy"}
        self.api("check-runs", "POST", {
            "name": "VD " + current["base_ref"] + " owner approval", "head_sha": current["head_sha"],
            "external_id": f"{self.settings['evidence_epoch']}:metadata:{current['number']}",
            "status": "completed", "conclusion": "success",
            "output": {"title": "Standing metadata authorization", "summary": "The complete diff is positively classified metadata-only.",
                       "text": policy.APPROVAL_MARKER + json.dumps(value, separators=(",", ":"))}})

    def approve(self, values):
        actor = os.environ["GITHUB_ACTOR"]
        policy.approval_dispatch_role(self.settings, values, actor,
                                     os.environ.get("GITHUB_TRIGGERING_ACTOR", actor),
                                     int(os.environ.get("GITHUB_RUN_ATTEMPT", "0")))
        number = int(values["approval_pr"])
        pr = self.api(f"pulls/{number}")
        current = policy.candidate(".", pr, self.fetch(number), self.default, self.repository)
        role = policy.approval_role(self.settings, actor, current)
        for key in ("head_sha", "base_sha", "tree", "policy", "scope"):
            if values.get("approval_" + key) != current[key]:
                raise ValueError("Dispatch differs from the reviewed candidate")
        fresh = self.api(f"pulls/{number}")
        if (fresh.get("state") != "open" or fresh.get("draft")
                or fresh["head"]["sha"] != current["head_sha"] or fresh["base"]["sha"] != current["base_sha"]):
            raise ValueError("Candidate changed during authorization")
        value = {**current, "repository": self.repository, "epoch": self.settings["evidence_epoch"],
                 "owner": actor, "actor": actor, "actor_role": role,
                 "decision": values["approval_decision"], "approval_run": int(os.environ["GITHUB_RUN_ID"])}
        revoke = values.get("approval_decision") == "revoke"
        if values.get("approval_decision") not in ("approve", "revoke"):
            raise ValueError("Unknown authorization decision")
        self.api("check-runs", "POST", {
            "name": "VD " + current["base_ref"] + " owner approval", "head_sha": current["head_sha"],
            "external_id": f"{self.settings['evidence_epoch']}:owner:{number}",
            "status": "completed", "conclusion": "failure" if revoke else "success",
            "output": {"title": "Authorized actor revoked acceptance" if revoke else "Exact candidate approved by authorized actor",
                       "summary": "Authenticated scoped dispatch; actor and role are audited. No comment authorizes a merge.",
                       "text": policy.APPROVAL_MARKER + json.dumps(value, separators=(",", ":"))}})

    def pull(self, number):
        pr = self.api(f"pulls/{int(number)}")
        if pr.get("state") != "open" or pr["base"]["ref"] not in self.settings["integration_branches"]:
            return
        sha = pr["head"]["sha"]
        try:
            if pr.get("draft"):
                raise AwaitingPrerequisite("draft")
            if "mergeable" in pr and pr["mergeable"] is None:
                raise AwaitingPrerequisite("merge")
            merge = self.fetch(number)
            current = policy.candidate(".", pr, merge, self.default, self.repository)
            pending = []
            try:
                self.require_approval(current)
                self.standing_approval(current)
            except AwaitingPrerequisite as waiting:
                pending.append(str(waiting))
            # Still examine CI when approval is absent: actual CI/evidence failures win.
            try:
                proof = self.execution(current, pr)
            except AwaitingPrerequisite as waiting:
                pending.append(str(waiting))
            fresh = self.api(f"pulls/{int(number)}")
            if fresh["head"]["sha"] != sha or fresh["base"]["sha"] != current["base_sha"] or fresh.get("state") != "open":
                raise AwaitingPrerequisite("candidate")
            if pending:
                self.publish(sha, ci_proof.CHECKS[pr["base"]["ref"]], f"{self.settings['evidence_epoch']}:{number}:{current['base_sha']}",
                             pending=" ".join(pending))
                return "pending"
            self.publish(sha, ci_proof.CHECKS[pr["base"]["ref"]], f"{self.settings['evidence_epoch']}:{number}:{current['base_sha']}", proof)
            return "success"
        except AwaitingPrerequisite as waiting:
            self.publish(sha, ci_proof.CHECKS[pr["base"]["ref"]], f"{self.settings['evidence_epoch']}:{number}", pending=str(waiting))
            return "pending"
        except Exception:
            # Never include candidate-controlled strings, comments, diagnostics or artifacts in output.
            self.publish(sha, ci_proof.CHECKS[pr["base"]["ref"]], f"{self.settings['evidence_epoch']}:{number}",
                         error="Acceptance validation failed: CI, exact-candidate authorization or trusted evidence is invalid/revoked. Review the prerequisite checks; a fresh authorized evaluation is required.")
            return "failure"

    def baseline(self, run_id):
        run = self.api(f"actions/runs/{int(run_id)}")
        if run.get("event") not in ("push", "workflow_dispatch") or run.get("head_branch") not in ("testing", "dev-ben", "dev-jen", "production"):
            return
        if run.get("head_repository", {}).get("full_name") != self.repository:
            return
        if run.get("event") == "workflow_dispatch" and run.get("actor", {}).get("login") not in self.settings["approval_actors"]:
            return
        sha = run["head_sha"]
        if not ci_proof.SHA.fullmatch(sha):
            return
        # Read approved commit objects only; a nondefault branch's scripts are never executed here.
        env = dict(os.environ, GIT_CONFIG_COUNT="1", GIT_CONFIG_KEY_0="http.https://github.com/.extraheader",
                   GIT_CONFIG_VALUE_0="AUTHORIZATION: basic " + base64.b64encode(("x-access-token:" + self.token).encode()).decode())
        fetched = subprocess.run(["git", "fetch", "--no-tags", "--no-recurse-submodules", "origin", sha], env=env, capture_output=True, timeout=60)
        if fetched.returncode or policy.policy_digest(".", sha) != policy.policy_digest(".", self.default):
            return
        current = {"head_sha": sha, "checkout_sha": sha, "tree": git(".", "rev-parse", sha + "^{tree}").decode().strip(),
                   "policy": policy.policy_digest(".", sha), "tier": "full"}
        try:
            proof = self.execution(current, supplied_run=run)
            self.publish(sha, ci_proof.BASELINE, f"{self.settings['evidence_epoch']}:run:{run_id}", proof)
        except (ValueError, KeyError, TypeError, OSError, subprocess.SubprocessError):
            return  # An optional baseline cannot manufacture trust from an incomplete/full-fallback run.


def main():
    repository = os.environ["GITHUB_REPOSITORY"]
    if os.environ.get("GITHUB_REF") != "refs/heads/production":
        raise SystemExit("The gate must execute from the protected default production branch")
    settings = ci_proof.config()
    app_id = ci_proof.app_id()
    event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))
    if int(os.environ.get("GITHUB_RUN_ATTEMPT", "0")) != 1:
        raise ValueError("Gate reruns cannot replay owner decisions; dispatch a fresh evaluation")
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
        actor = os.environ.get("GITHUB_ACTOR")
        policy.approval_dispatch_role(settings, event.get("inputs", {}), actor,
                                     os.environ.get("GITHUB_TRIGGERING_ACTOR", actor),
                                     int(os.environ.get("GITHUB_RUN_ATTEMPT", "0")))
    token = installation_token(app_id, int(os.environ["CI_GATE_INSTALLATION_ID"]),
                               os.environ["CI_GATE_PRIVATE_KEY"], int(os.environ["GITHUB_REPOSITORY_ID"]))
    try:
        gate = Gate(repository, token, settings, app_id)
        if os.environ["GITHUB_EVENT_NAME"] == "workflow_run":
            gate.baseline(event["workflow_run"]["id"])
        if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
            if event.get("inputs", {}).get("approval_pr"):
                gate.approve(event["inputs"])
            baseline = event.get("inputs", {}).get("baseline_run_id", "")
            if baseline:
                gate.baseline(int(baseline))
        # Base updates, approvals and completions all refresh current PRs, never stale event payloads.
        pulls = gate.pages("pulls?state=open&")
        groups = {}
        failed = False
        for pr in pulls:
            if pr["base"]["ref"] in settings["integration_branches"]:
                groups.setdefault((pr["base"]["ref"], pr["head"]["sha"]), []).append(pr)
        for (base, sha), group in groups.items():
            if len(group) != 1:
                gate.publish(sha, ci_proof.CHECKS[base], "ambiguous-candidate",
                             error="Multiple open integration PRs share this head/target; close the duplicate before acceptance.")
                failed = True
            else:
                failed = gate.pull(group[0]["number"]) == "failure" or failed
        if failed:
            raise ValueError("Acceptance validation failed; App checks contain safe diagnostic summaries")
    finally:
        request("/installation/token", token, "DELETE")


if __name__ == "__main__":
    try:
        main()
    except Exception:
        raise SystemExit("Trusted gate could not complete; no successful acceptance was inferred") from None
