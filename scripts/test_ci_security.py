import copy
import datetime as dt
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import Mock, patch

import yaml
import ci_proof
import repository_policy as policy
import security_operator as operator
from repository_gate import AwaitingPrerequisite, Gate
import repository_gate
from ci_test_fixtures import FixedDatetime
from test_ci_policy import Repository

ROOT = Path(__file__).resolve().parents[1]
EPOCH = "test-epoch-20261213"
NOW = dt.datetime(2026, 12, 13, 12, tzinfo=dt.timezone.utc)


def proof_fixture():
    return {"version": 2, "epoch": EPOCH, "head_sha": "a" * 40, "checkout_sha": "b" * 40,
            "tree": "c" * 40, "policy": "d" * 64, "run_id": 100,
            "run_created_at": "2026-12-13T11:00:00Z",
            "run_event": "pull_request", "head_branch": "feature", "workflow_id": 55, "run_attempt": 1, "head_repository": "test/repo",
            "suites": {suite: {"executed": True, "fingerprint": "e" * 64} for suite in policy.SUITES}}


def check_fixture():
    return {"id": 10, "name": ci_proof.CHECKS["testing"], "head_sha": "a" * 40,
            "app": {"id": 90001}, "status": "completed", "conclusion": "success",
            "output": {"text": ci_proof.MARKER + json.dumps(proof_fixture())}}


class ProofTest(unittest.TestCase):
    def setUp(self):
        self.environment = patch.dict(os.environ, CI_GATE_APP_ID="90001")
        self.environment.start()
        self.addCleanup(self.environment.stop)

    def test_only_dedicated_app_current_epoch_and_actual_execution_are_trusted(self):
        proof = ci_proof.parse(check_fixture(), EPOCH, NOW)
        self.assertTrue(ci_proof.executed(proof, "java", "e" * 64))
        for field, value in [("app", {"id": 15368}), ("status", "queued"),
                             ("conclusion", "failure"), ("name", "Unrelated check"), ("head_sha", "z" * 40)]:
            check = dict(check_fixture(), **{field: value})
            with self.assertRaises((ValueError, KeyError)):
                ci_proof.parse(check, EPOCH, NOW)
        with self.assertRaises(ValueError):
            ci_proof.parse(check_fixture(), "old-history-epoch", NOW)
        with self.assertRaises(ValueError):
            ci_proof.parse(check_fixture(), EPOCH, NOW + dt.timedelta(days=1))
        proof["suites"]["java"]["executed"] = False
        self.assertFalse(ci_proof.executed(proof, "java"), "Reused evidence must not certify itself")

    def test_run_identity_and_attempt_cannot_be_substituted(self):
        proof = proof_fixture()
        run = {"id": 100, "head_sha": "a" * 40, "created_at": proof["run_created_at"],
               "status": "completed", "conclusion": "success", "path": ".github/workflows/ci.yml",
               "event": "pull_request", "run_attempt": 1, "head_branch": "feature", "workflow_id": 55, "head_repository": {"full_name": "test/repo"}}
        self.assertTrue(ci_proof.matches_run(proof, run))
        for key, value in [("id", 101), ("head_sha", "f" * 40), ("path", "spoof.yml"),
                           ("run_attempt", 2), ("event", "pull_request_target"), ("conclusion", "cancelled")]:
            self.assertFalse(ci_proof.matches_run(proof, dict(run, **{key: value})))

    def test_a_later_failed_certificate_cannot_resurrect_old_success(self):
        value = proof_fixture()
        run = {"id": 100, "head_sha": "a" * 40, "created_at": value["run_created_at"],
               "status": "completed", "conclusion": "success", "path": ".github/workflows/ci.yml",
               "event": "pull_request", "run_attempt": 1, "head_branch": "feature", "workflow_id": 55,
               "head_repository": {"full_name": "test/repo"}}
        success = check_fixture()
        self.assertEqual(value, ci_proof.certified(lambda _: {"total_count": 1, "check_runs": [success]}, run, EPOCH, NOW))
        revoked = dict(success, id=11, conclusion="failure")
        with self.assertRaises(ValueError):
            ci_proof.certified(lambda _: {"total_count": 2, "check_runs": [success, revoked]}, run, EPOCH, NOW)


class CandidateTest(Repository):
    def test_real_merge_tree_policy_scope_standing_metadata_and_release_route(self):
        default = self.change("scripts/ci.py", "trusted policy")
        head = self.change("src/main/App.java", "application")
        tree = self.git("rev-parse", head + "^{tree}")
        merge = self.git("commit-tree", tree, "-p", default, "-p", head, "-m", "Synthetic merge")
        pr = {"number": 1, "state": "open", "draft": False,
              "base": {"sha": default, "ref": "testing", "repo": {"full_name": "test/repo"}},
              "head": {"sha": head, "ref": "feature", "repo": {"full_name": "test/repo"}}}
        current = policy.candidate(self.root, pr, merge, default, "test/repo")
        self.assertEqual("application", current["scope"])
        self.assertFalse(policy.standing_metadata(current))
        changed = copy.deepcopy(pr)
        changed["base"]["sha"] = head
        with self.assertRaises(ValueError):
            policy.candidate(self.root, changed, merge, default, "test/repo")
        changed = copy.deepcopy(pr)
        changed["base"]["ref"] = "production"
        with self.assertRaises(ValueError):
            policy.candidate(self.root, changed, merge, default, "test/repo")
        changed["head"]["ref"] = "testing"
        self.assertEqual("production", policy.candidate(self.root, changed, merge, default, "test/repo")["base_ref"])
        self.change("scripts/ci.py", "modified policy")
        self.assertNotEqual(policy.policy_digest(self.root, default), policy.policy_digest(self.root, "HEAD"))
        policy_hash = policy.policy_digest(self.root, "HEAD")
        self.change(".github/ISSUE_TEMPLATE/bug.yml", "safe metadata")
        self.assertEqual(policy_hash, policy.policy_digest(self.root, "HEAD"), "Issue templates retain standing metadata authorization")


class CoverageTest(unittest.TestCase):
    def fixture(self):
        current = {"checkout_sha": "a" * 40, "tree": "b" * 40}
        jobs = [{"name": name, "conclusion": "success", "steps": []} for name in policy.LIGHT]
        records = {}
        for suite, name in policy.SUITES.items():
            jobs.append({"name": name, "conclusion": "success", "steps": [
                {"name": step, "conclusion": "success"} for step in ("Execute suite", "Record executed evidence", "Publish executed evidence")]})
            records[suite] = {"version": 2, "epoch": EPOCH, "suite": suite, "sha": current["checkout_sha"],
                              "tree": current["tree"], "executed": True, "fingerprint": "c" * 64}
        return current, jobs, records

    def test_full_metadata_frontend_and_verified_reuse_routes(self):
        current, jobs, records = self.fixture()
        result = policy.coverage(jobs, "full", records, current, EPOCH, {})
        self.assertEqual(set(policy.SUITES), set(result))
        self.assertEqual({}, policy.coverage(jobs[:2], "metadata", {}, current, EPOCH, {}))
        jobs[2]["steps"][0]["conclusion"] = "skipped"
        with self.assertRaises(ValueError):
            policy.coverage(jobs, "full", records, current, EPOCH, {})
        result = policy.coverage(jobs, "full", records, current, EPOCH, {"snapshot": "c" * 64})
        self.assertFalse(result["snapshot"]["executed"])
        front = {"name": "Frontend checks with verified backend", "conclusion": "success", "steps": [
            {"name": name, "conclusion": "success"} for name in ("Select and load a trusted compatible backend",
            "Run complete functional Chromium suite against selected backend", "Record verified frontend completion")]}
        self.assertIn("frontend", policy.coverage(jobs[:2] + [front], "frontend", {}, current, EPOCH, {}))
        front["steps"].pop()
        with self.assertRaises(ValueError):
            policy.coverage(jobs[:2] + [front], "frontend", {}, current, EPOCH, {})
        # An unavailable frontend image must fall back to genuinely executed full CI.
        full_current, full_jobs, full_records = self.fixture()
        self.assertEqual(set(policy.SUITES), set(policy.coverage(full_jobs + [front], "frontend", full_records, full_current, EPOCH, {})))

    def test_missing_cancelled_duplicate_forged_and_stale_fail_closed(self):
        current, jobs, records = self.fixture()
        for change in ("missing", "cancelled", "duplicate", "stale", "epoch", "no-execution"):
            candidate_jobs, candidate_records = copy.deepcopy(jobs), copy.deepcopy(records)
            if change == "missing": candidate_jobs.pop()
            if change == "cancelled": candidate_jobs[-1]["conclusion"] = "cancelled"
            if change == "duplicate": candidate_jobs.append(candidate_jobs[-1])
            if change == "stale": candidate_records["java"]["tree"] = "f" * 40
            if change == "epoch": candidate_records["java"]["epoch"] = "pre-rewrite"
            if change == "no-execution": candidate_records["java"]["executed"] = False
            with self.subTest(change=change), self.assertRaises(ValueError):
                policy.coverage(candidate_jobs, "full", candidate_records, current, EPOCH, {})


class OwnerDecisionTest(unittest.TestCase):
    def test_comments_never_authorize_and_latest_app_revocation_wins(self):
        gate = Gate.__new__(Gate)
        gate.app_id, gate.repository = 90001, "test/repo"
        gate.settings = {"evidence_epoch": EPOCH, "approval_actors": ["Sethani"]}
        current = dict(head_sha="a" * 40, base_sha="b" * 40, tree="c" * 40, policy="d" * 64,
                       scope="policy", number=12, base_ref="production", tier="full")
        value = {**current, "repository": gate.repository, "epoch": EPOCH, "owner": "Sethani"}
        approved = {"id": 1, "name": "VD production owner approval", "app": {"id": 90001},
                    "status": "completed", "conclusion": "success",
                    "output": {"text": policy.APPROVAL_MARKER + json.dumps(value)}}
        gate.api = lambda _: {"total_count": 1, "check_runs": [approved]}
        self.assertTrue(gate.owner_approved(current))
        for key, replacement in [("base_sha", "f" * 40), ("scope", "application"), ("number", 13)]:
            self.assertFalse(gate.owner_approved(dict(current, **{key: replacement})))
        revoked = dict(approved, id=2, conclusion="failure")
        gate.api = lambda _: {"total_count": 2, "check_runs": [approved, revoked]}
        self.assertFalse(gate.owner_approved(current))
        forged = dict(approved, app={"id": 15368})
        gate.api = lambda _: {"total_count": 1, "check_runs": [forged]}
        self.assertFalse(gate.owner_approved(current))


class SettingsAndWorkflowTest(unittest.TestCase):
    def test_native_checks_are_app_bound_target_specific_and_no_broad_bypass(self):
        plan = operator.settings_plan(90001, 123)
        self.assertTrue(plan["identifiers_configured"])
        self.assertFalse(plan["ready_for_activation"], "A settings proposal is not live activation acceptance")
        for ruleset in plan["rulesets"]:
            self.assertEqual([], ruleset["bypass_actors"])
            self.assertIn({"type": "deletion"}, ruleset["rules"])
            self.assertIn({"type": "non_fast_forward"}, ruleset["rules"])
        contexts = []
        for ruleset in plan["rulesets"][:2]:
            required = next(r for r in ruleset["rules"] if r["type"] == "required_status_checks")["parameters"]
            self.assertTrue(required["strict_required_status_checks_policy"])
            self.assertEqual(90001, required["required_status_checks"][0]["integration_id"])
            self.assertEqual(2, len(required["required_status_checks"]))
            self.assertIn("owner approval", required["required_status_checks"][1]["context"])
            contexts.append(required["required_status_checks"][0]["context"])
        self.assertEqual(2, len(set(contexts)), "Testing success must not authorize Production")
        for environment in plan["environments"].values():
            self.assertEqual([{"name": "production", "type": "branch"}], environment["branch_policies"])
        self.assertFalse(operator.settings_plan(0, 0)["ready_for_activation"])
        with self.assertRaises(ValueError): operator.settings_plan(15368, 123)

    def test_privileged_workflows_never_execute_or_extract_candidate_code(self):
        workflow = yaml.load((ROOT / ".github/workflows/repository-gate.yml").read_text(), Loader=yaml.BaseLoader)
        job = workflow["jobs"]["publish"]
        self.assertEqual("ubuntu-latest", job["runs-on"])
        self.assertEqual("ci-gate", job["environment"])
        checkout = job["steps"][0]
        self.assertEqual("${{ github.workflow_sha }}", checkout["with"]["ref"])
        self.assertEqual("false", checkout["with"]["persist-credentials"])
        raw = json.dumps(job)
        for forbidden in ("pull_request.head", "download-artifact", "npm ci", "mvn ", "docker run", "self-hosted"):
            self.assertNotIn(forbidden, raw)
        self.assertIn("CI_GATE_ENABLED", job["if"])
        ci = yaml.load((ROOT / ".github/workflows/ci.yml").read_text(), Loader=yaml.BaseLoader)
        self.assertEqual(["testing"], ci["on"]["push"]["branches"])
        self.assertIn("workflow_dispatch", ci["on"])
        self.assertEqual("read", ci["permissions"]["checks"])
        deployment = yaml.load((ROOT / ".github/workflows/deploy-production.yml").read_text(), Loader=yaml.BaseLoader)
        self.assertEqual({"release-policy", "deploy-vps"}, set(deployment["jobs"]))
        self.assertNotIn("secrets.", json.dumps(deployment["jobs"]["release-policy"]))
        self.assertIn("PROD_ENVIRONMENT_READY", json.dumps(deployment["jobs"]["release-policy"]))
        self.assertEqual("production", deployment["jobs"]["deploy-vps"]["environment"])
        for file in (ROOT / ".github/workflows").glob("*.yml"):
            content = yaml.load(file.read_text(), Loader=yaml.BaseLoader)
            for value in content["jobs"].values():
                self.assertEqual("ubuntu-latest", value["runs-on"])
                for step in value.get("steps", []):
                    if "uses" in step:
                        self.assertRegex(step["uses"], r"^[^@]+@[0-9a-f]{40}$")


class ExecutionBoundaryTest(unittest.TestCase):
    def fixture(self):
        gate = Gate.__new__(Gate)
        gate.settings = {"evidence_epoch": EPOCH, "approval_actors": ["Sethani"]}
        gate.repository = "test/repo"
        current = {"head_sha": "a" * 40, "checkout_sha": "b" * 40, "tree": "c" * 40,
                   "policy": "d" * 64, "tier": "full"}
        # A regenerated merge commit can have a different SHA without changing the tested tree.
        actual = "f" * 40
        run = {"id": 100, "head_sha": current["head_sha"], "workflow_id": 55,
               "path": ".github/workflows/ci.yml", "run_attempt": 1,
               "pull_requests": [{"number": 1}], "event": "pull_request", "head_branch": "feature",
               "head_repository": {"full_name": "test/repo"}, "status": "completed",
               "conclusion": "success", "created_at": "2026-12-13T00:00:00Z"}
        jobs = [{"name": name, "conclusion": "success", "steps": []} for name in policy.LIGHT]
        records, prepared = {}, {}
        records["metadata"] = {"version": 2, "epoch": EPOCH, "sha": actual, "tree": current["tree"], "run_id": 100}
        for suite, name in policy.SUITES.items():
            record = {**records["metadata"], "suite": suite, "fingerprint": "e" * 64, "executed": True}
            records[suite] = record
            prepared[suite] = (dict(record), {"created_at": "2026-12-13T00:00:00Z"})
            jobs.append({"name": name, "conclusion": "success", "steps": [
                {"name": "Publish inputs before executing candidate tests", "conclusion": "success", "completed_at": "2026-12-13T00:00:01Z"},
                {"name": "Execute suite", "conclusion": "success", "started_at": "2026-12-13T00:00:03Z"},
                {"name": "Record executed evidence", "conclusion": "success"},
                {"name": "Publish executed evidence", "conclusion": "success"}]})
        def api(path):
            if path == "actions/workflows/ci.yml": return {"id": 55}
            if path.startswith("actions/workflows/ci.yml/runs?"): return {"total_count": 1, "workflow_runs": [run]}
            if path.endswith("/attempts/1/jobs?per_page=100"): return {"total_count": len(jobs), "jobs": jobs}
            if path.startswith("git/commits/"): return {"tree": {"sha": current["tree"]}}
            raise AssertionError("Unexpected API path")
        gate.api = api
        gate.records = lambda _: (records, {}, prepared)
        gate.fixture_run = run
        return gate, current, records, prepared

    def test_api_bound_inputs_precede_execution_and_allow_equal_tree_commit_ids(self):
        gate, current, records, prepared = self.fixture()
        with patch("repository_gate.dt.datetime", FixedDatetime):
            proof = gate.execution(current, {"number": 1})
            self.assertEqual(records["metadata"]["sha"], proof["checkout_sha"])
            self.assertEqual(current["tree"], proof["tree"])
            records["java"]["fingerprint"] = "0" * 64
            with self.assertRaises(ValueError):
                gate.execution(current, {"number": 1})
        gate, current, records, prepared = self.fixture()
        prepared["java"][1]["created_at"] = "2026-12-13T00:00:04Z"
        with patch("repository_gate.dt.datetime", FixedDatetime), self.assertRaises(ValueError):
            gate.execution(current, {"number": 1})

    def test_fork_association_gaps_and_fresh_manual_owner_execution(self):
        gate, current, records, prepared = self.fixture()
        gate.fixture_run["pull_requests"] = []
        pr = {"number": 1, "head": {"repo": {"full_name": "test/repo"}, "ref": "feature"}}
        with patch("repository_gate.dt.datetime", FixedDatetime):
            self.assertEqual(current["tree"], gate.execution(current, pr)["tree"])
            gate.fixture_run.update(event="workflow_dispatch", actor={"login": "Sethani"})
            self.assertEqual(current["tree"], gate.execution(current, pr)["tree"])
            gate.fixture_run["actor"]["login"] = "Other"
            with self.assertRaises(ValueError):
                gate.execution(current, pr)

    def test_only_absent_or_known_unfinished_ci_is_pending(self):
        gate, current, _, _ = self.fixture()
        for status in ("queued", "in_progress", "waiting", "pending", "requested"):
            gate.fixture_run.update(status=status, conclusion=None)
            with self.subTest(status=status), self.assertRaises(AwaitingPrerequisite):
                gate.execution(current, {"number": 1})
        for status, conclusion in (("completed", "failure"), ("completed", "cancelled"),
                                   ("completed", "timed_out"), ("unknown", None),
                                   ("in_progress", "failure")):
            gate.fixture_run.update(status=status, conclusion=conclusion)
            with self.subTest(status=status, conclusion=conclusion), self.assertRaises(ValueError):
                gate.execution(current, {"number": 1})
        gate.fixture_run.update(status="completed", conclusion="success", run_attempt=2)
        with self.assertRaises(ValueError):
            gate.execution(current, {"number": 1})
        original = gate.api
        gate.api = lambda path: {"total_count": 0, "workflow_runs": []} if "/runs?" in path else original(path)
        with self.assertRaises(AwaitingPrerequisite):
            gate.execution(current, {"number": 1})

    def test_reruns_and_nonowners_cannot_replay_approval_or_mint_tokens(self):
        with tempfile.TemporaryDirectory() as temporary:
            event = Path(temporary) / "event.json"
            event.write_text(json.dumps({"inputs": {"approval_pr": "1"}}))
            for actor, triggering, attempt in [("Other", "Other", "1"), ("Sethani", "Other", "1"), ("Sethani", "Sethani", "2")]:
                with patch.dict(os.environ, GITHUB_REPOSITORY="test/repo", GITHUB_REF="refs/heads/production",
                                GITHUB_EVENT_NAME="workflow_dispatch", GITHUB_EVENT_PATH=str(event),
                                CI_GATE_APP_ID="90001", GITHUB_ACTOR=actor, GITHUB_TRIGGERING_ACTOR=triggering,
                                GITHUB_RUN_ATTEMPT=attempt), \
                     patch("repository_gate.ci_proof.config", return_value={"approval_actors": ["Sethani"]}), \
                     patch("repository_gate.installation_token") as mint:
                    with self.assertRaises(ValueError):
                        repository_gate.main()
                    mint.assert_not_called()


class AcceptanceOutcomeTest(unittest.TestCase):
    def setUp(self):
        self.gate = Gate.__new__(Gate)
        self.gate.repository, self.gate.app_id, self.gate.default = "test/repo", 90001, "f" * 40
        self.gate.settings = {"evidence_epoch": EPOCH, "approval_actors": ["Sethani"],
                              "testing_approval_actors": ["Veerybird"], "integration_branches": ["testing", "production"]}
        self.current = dict(head_sha="a" * 40, base_sha="b" * 40, tree="c" * 40, policy="d" * 64,
                            checkout_sha="e" * 40, scope="application", number=12, base_ref="testing", tier="full")
        self.pr = {"number": 12, "state": "open", "draft": False, "mergeable": True,
                   "head": {"sha": self.current["head_sha"]},
                   "base": {"sha": self.current["base_sha"], "ref": "testing"}}
        self.checks, self.writes = [], []
        self.gate.fetch = Mock(return_value="e" * 40)
        self.gate.execution = Mock(return_value=proof_fixture())
        self.gate.standing_approval = Mock()
        self.gate.api = self.api
        self.candidate = patch("repository_gate.policy.candidate", return_value=self.current)
        self.candidate.start()
        self.addCleanup(self.candidate.stop)
        self.environment = patch.dict(os.environ, CI_GATE_APP_ID="90001")
        self.environment.start()
        self.addCleanup(self.environment.stop)

    def api(self, path, method="GET", body=None):
        if path == "pulls/12" and method == "GET":
            return copy.deepcopy(self.pr)
        if "/check-runs?" in path and method == "GET":
            return {"total_count": len(self.checks), "check_runs": copy.deepcopy(self.checks)}
        if path == "check-runs" and method == "POST":
            result = {"id": len(self.checks) + 1, "app": {"id": 90001}, **copy.deepcopy(body)}
            self.checks.append(result)
        elif path.startswith("check-runs/") and method == "PATCH":
            result = next(c for c in self.checks if c["id"] == int(path.split("/")[-1]))
            result.update(copy.deepcopy(body))
        else:
            raise AssertionError("Unexpected API operation: " + method + " " + path)
        self.writes.append((path, method, copy.deepcopy(body)))
        return result

    def approval(self, **overrides):
        value = {**self.current, "repository": self.gate.repository, "epoch": EPOCH,
                 "owner": "Sethani", "decision": "approve", **overrides}
        check = {"id": len(self.checks) + 1, "name": "VD testing owner approval",
                 "head_sha": self.current["head_sha"], "app": {"id": 90001},
                 "status": "completed", "conclusion": "failure" if value["decision"] == "revoke" else "success",
                 "output": {"text": policy.APPROVAL_MARKER + json.dumps(value)}}
        self.checks.append(check)
        return check

    def latest(self):
        return max((c for c in self.checks if c["name"] == ci_proof.CHECKS["testing"]), key=lambda c: c["id"])

    def assert_pending(self):
        check = self.latest()
        self.assertEqual("queued", check["status"])
        self.assertNotIn("conclusion", check)
        self.assertEqual("", check["output"]["text"])
        with self.assertRaises(ValueError):
            ci_proof.parse(check, EPOCH, NOW)
        return check["id"]

    def test_approval_and_ci_arrival_complete_one_pending_check_without_running_tests(self):
        self.assertEqual("pending", self.gate.pull(12))
        pending_id = self.assert_pending()
        self.assertEqual("pending", self.gate.pull(12))
        self.assertEqual(pending_id, self.assert_pending())
        self.approval()
        self.assertEqual("success", self.gate.pull(12))
        self.assertEqual(pending_id, self.latest()["id"])
        self.assertEqual("success", self.latest()["conclusion"])
        self.assertEqual(proof_fixture(), ci_proof.parse(self.latest(), EPOCH, NOW))
        self.assertTrue(any(method == "PATCH" for _, method, _ in self.writes))
        # All mutations are App check publications; none dispatch CI/application tests.
        self.assertTrue(all(path.startswith("check-runs") for path, _, _ in self.writes))

    def test_unfinished_ci_with_or_without_approval_is_pending(self):
        self.gate.execution.side_effect = AwaitingPrerequisite("ci")
        self.assertEqual("pending", self.gate.pull(12))
        self.assert_pending()
        self.approval()
        self.assertEqual("pending", self.gate.pull(12))
        self.assert_pending()
        self.gate.execution.side_effect = None
        self.assertEqual("success", self.gate.pull(12))

    def test_real_failures_override_missing_approval_and_never_publish_proof(self):
        for error in (ValueError("failed CI"), ValueError("stale evidence"), ValueError("tree mismatch"),
                      ValueError("invalid immutable inputs"), OSError("API unavailable")):
            self.gate.execution.side_effect = error
            with self.subTest(error=str(error)):
                self.assertEqual("failure", self.gate.pull(12))
                self.assertEqual("failure", self.latest()["conclusion"])
                self.assertEqual("", self.latest()["output"]["text"])

    def test_revocation_invalid_authority_and_malformed_records_are_failures(self):
        for fields in ({"decision": "revoke"}, {"owner": "Other"},
                       {"owner": "Veerybird", "actor_role": "owner"}):
            with self.subTest(fields=fields):
                self.approval(**fields)
                self.assertEqual("failure", self.gate.pull(12))
                self.assertEqual("failure", self.latest()["conclusion"])
        self.approval()["output"]["text"] = "malformed"
        self.assertEqual("failure", self.gate.pull(12))
        self.current.update(tier="metadata")
        self.approval(decision="revoke")
        self.assertEqual("failure", self.gate.pull(12), "Revocation cannot fall back to standing policy")

    def test_stale_candidate_authorization_waits_for_a_new_exact_decision(self):
        self.approval(base_sha="0" * 40)
        self.assertEqual("pending", self.gate.pull(12))
        self.assert_pending()
        self.approval(owner="Veerybird", actor="Veerybird", actor_role="testing-delegate")
        self.assertEqual("success", self.gate.pull(12))
        self.current.update(scope="policy")
        self.approval(owner="Veerybird", actor="Veerybird", actor_role="testing-delegate")
        self.assertEqual("failure", self.gate.pull(12))

    def test_changed_candidate_or_unknown_merge_is_pending_not_authorized(self):
        self.approval()
        self.gate.execution.side_effect = lambda *args: self.pr["base"].update(sha="0" * 40) or proof_fixture()
        self.assertEqual("pending", self.gate.pull(12))
        self.assert_pending()
        self.pr["mergeable"] = None
        self.gate.fetch.reset_mock()
        self.assertEqual("pending", self.gate.pull(12))
        self.gate.fetch.assert_not_called()

    def test_pending_supersedes_old_success_and_cannot_supply_reuse_evidence(self):
        self.approval()
        self.assertEqual("success", self.gate.pull(12))
        self.gate.execution.side_effect = AwaitingPrerequisite("ci")
        self.assertEqual("pending", self.gate.pull(12))
        self.assert_pending()
        run = {"id": 100, "head_sha": "a" * 40, "created_at": proof_fixture()["run_created_at"],
               "status": "completed", "conclusion": "success", "path": ".github/workflows/ci.yml",
               "event": "pull_request", "run_attempt": 1, "head_branch": "feature", "workflow_id": 55,
               "head_repository": {"full_name": "test/repo"}}
        with self.assertRaises(ValueError):
            ci_proof.certified(self.api, run, EPOCH, NOW)

    def test_pending_publisher_succeeds_but_actual_failure_preserves_workflow_notifications(self):
        with tempfile.TemporaryDirectory() as temporary:
            event = Path(temporary) / "event.json"
            event.write_text("{}")
            for outcome in ("pending", "success", "failure"):
                with self.subTest(outcome=outcome), \
                     patch.dict(os.environ, GITHUB_REPOSITORY="test/repo", GITHUB_REF="refs/heads/production",
                                GITHUB_EVENT_NAME="push", GITHUB_EVENT_PATH=str(event), CI_GATE_APP_ID="90001",
                                GITHUB_RUN_ATTEMPT="1", CI_GATE_INSTALLATION_ID="123", GITHUB_REPOSITORY_ID="456",
                                CI_GATE_PRIVATE_KEY="synthetic-test-key"), \
                     patch("repository_gate.ci_proof.config", return_value={"integration_branches": ["testing", "production"]}), \
                     patch("repository_gate.installation_token", return_value="synthetic-token"), \
                     patch("repository_gate.request") as request, patch("repository_gate.Gate") as constructor:
                    gate = constructor.return_value
                    gate.pages.return_value = [self.pr]
                    gate.pull.return_value = outcome
                    if outcome == "failure":
                        with self.assertRaises(ValueError):
                            repository_gate.main()
                    else:
                        repository_gate.main()
                    gate.approve.assert_not_called()
                    request.assert_called_once_with("/installation/token", "synthetic-token", "DELETE")


if __name__ == "__main__":
    unittest.main()
