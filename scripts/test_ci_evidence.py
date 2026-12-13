import copy
import datetime as dt
import hashlib
import io
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile
import urllib.request

import yaml
import ci_evidence as evidence
from ci_test_fixtures import EPOCH, install
from test_ci_policy import Repository


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        self.environment = patch.dict(os.environ, GITHUB_REPOSITORY="test/repo", GITHUB_RUN_ID="200")
        self.environment.start()
        self.addCleanup(self.environment.stop)
        self.now = dt.datetime(2026, 12, 13, tzinfo=dt.timezone.utc)
        self.expected = dict(version=2, epoch=EPOCH, suite="java", tree="a" * 40, fingerprint="b" * 64)
        self.record = dict(self.expected, run_id=100, sha="c" * 40, executed=True)
        self.run = dict(id=100, status="completed", conclusion="success", event="push", head_branch="dev-ben",
                        head_repository=dict(full_name="test/repo"), path=".github/workflows/ci.yml", run_attempt=1,
                        created_at="2026-12-12T23:00:00Z", head_sha="c" * 40, html_url="https://example.invalid/run/100")
        self.artifact = dict(name="ci-evidence-java-1", expired=False, workflow_run=dict(id=100), id=50)
        self.jobs = [dict(name=evidence.SUITES["java"], conclusion="success", steps=[
            dict(name=n, conclusion="success") for n in ("Prepare execution inputs", "Execute suite", "Record executed evidence", "Publish executed evidence")])]
        self.check = install(self, self.run, self.expected["tree"], self.record["sha"])

    def valid(self):
        return evidence.verified(self.record, self.run, self.artifact, self.jobs, self.expected, self.now)

    def test_exact_inputs_and_fresh_executed_suite(self):
        self.assertTrue(self.valid())
        for field in ("version", "epoch", "suite", "tree", "fingerprint"):
            with self.subTest(field=field):
                original = self.record[field]
                self.record[field] = "different"
                self.assertFalse(self.valid())
                self.record[field] = original

    def test_failed_cancelled_skipped_running_or_reused_cannot_supply_evidence(self):
        for status, conclusion in [("completed", "failure"), ("completed", "cancelled"),
                                   ("completed", "skipped"), ("in_progress", None)]:
            with self.subTest(status=status, conclusion=conclusion):
                self.run.update(status=status, conclusion=conclusion)
                self.assertFalse(self.valid())
        self.run.update(status="completed", conclusion="success")
        self.record["executed"] = False
        self.assertFalse(self.valid())
        self.record["executed"] = True
        self.jobs[0]["steps"][0]["conclusion"] = "skipped"
        self.assertFalse(self.valid())

    def test_provenance_attempts_and_coverage(self):
        for field, value in [("event", "pull_request"), ("head_branch", "untrusted"),
                             ("path", ".github/workflows/other.yml"), ("run_attempt", 2),
                             ("head_repository", {"full_name": "other/repo"})]:
            old = self.run[field]
            self.run[field] = value
            self.assertFalse(self.valid())
            self.run[field] = old
        self.artifact["workflow_run"]["id"] = 101
        self.assertFalse(self.valid())
        self.artifact["workflow_run"]["id"] = 100
        self.jobs = []
        self.assertFalse(self.valid())

    def test_expired_future_and_stale(self):
        for created in ("2026-12-12T17:59:59Z", "2026-12-13T00:01:00Z"):
            self.run["created_at"] = created
            self.assertFalse(self.valid())
        self.run["created_at"] = "2026-12-12T23:00:00Z"
        self.artifact["expired"] = True
        self.assertFalse(self.valid())

    def test_digest_bounded_archive_without_extraction(self):
        def archive(name, content):
            stream = io.BytesIO()
            with zipfile.ZipFile(stream, "w") as z:
                z.writestr(name, content)
            return stream.getvalue()
        raw = archive("evidence.json", json.dumps(self.record))
        self.artifact.update(size_in_bytes=len(raw), digest="sha256:" + hashlib.sha256(raw).hexdigest())
        with patch("ci_evidence.download", return_value=raw):
            self.assertEqual(self.record, evidence.read_record(self.artifact))
            self.artifact["digest"] = "sha256:" + "0" * 64
            with self.assertRaises(ValueError):
                evidence.read_record(self.artifact)
        raw = archive("../evidence.json", "{}")
        self.artifact["digest"] = "sha256:" + hashlib.sha256(raw).hexdigest()
        with patch("ci_evidence.download", return_value=raw), self.assertRaises(ValueError):
            evidence.read_record(self.artifact)

    def test_artifact_redirect_drops_token_and_requires_https(self):
        request = urllib.request.Request("https://api.github.com/archive", headers={"Authorization": "Bearer synthetic"})
        redirected = evidence.SafeRedirect().redirect_request(request, None, 302, "Found", {}, "https://storage.example.invalid/archive")
        self.assertIsNone(redirected.get_header("Authorization"))
        with self.assertRaises(ValueError):
            evidence.SafeRedirect().redirect_request(request, None, 302, "Found", {}, "http://storage.example.invalid/archive")

    def test_expired_lookup_budget_does_not_start_more_requests(self):
        with patch("ci_evidence.DEADLINE", 1), patch("ci_evidence.time.monotonic", return_value=2), \
             patch("ci_evidence.subprocess.check_output") as request:
            with self.assertRaises(TimeoutError):
                evidence.command("gh", "api", "synthetic")
            request.assert_not_called()

    def test_lookup_compares_candidate_tree_not_commit_sha_and_ignores_concurrent_run(self):
        def api(path):
            if "check-runs?" in path:
                return {"total_count": 1, "check_runs": [self.check]}
            if path.startswith("actions/workflows"):
                return {"workflow_runs": [dict(self.run, id=200), self.run]}
            if path.startswith("git/commits"):
                return {"tree": {"sha": self.expected["tree"]}}
            if path.endswith("artifacts?per_page=100"):
                return {"artifacts": [self.artifact]}
            return {"jobs": self.jobs}
        parse_time = dt.datetime.fromisoformat
        with patch("ci_evidence.api", side_effect=api), patch("ci_evidence.read_record", return_value=self.record), \
             patch("ci_evidence.dt.datetime") as clock:
            clock.now.return_value = self.now
            clock.fromisoformat.side_effect = parse_time
            self.assertEqual(self.run["html_url"], evidence.lookup(self.expected))
            self.expected["tree"] = "d" * 40
            self.record["tree"] = "a" * 40
            self.assertIsNone(evidence.lookup(self.expected))

    def test_workflow_all_suites_remain_visible_manual_full_and_no_transitive_publication(self):
        root = Path(__file__).resolve().parents[1]
        workflow = yaml.load((root / ".github/workflows/ci.yml").read_text(), Loader=yaml.BaseLoader)
        self.assertIn("workflow_dispatch", workflow["on"])
        self.assertEqual("read", workflow["permissions"]["actions"])
        for suite, name in evidence.SUITES.items():
            job = workflow["jobs"][suite]
            self.assertEqual(name, job["name"])
            steps = {s.get("name"): s for s in job["steps"]}
            for step in ("Prepare execution inputs", "Execute suite", "Record executed evidence", "Publish executed evidence"):
                self.assertIn("steps.evidence.outputs.reuse != 'true'", steps[step]["if"])
            self.assertIn("git', 'show', base", steps["Verify reusable suite evidence"]["run"])


class CandidateTest(Repository):
    def test_different_commit_same_tree_and_target_merge_changes(self):
        base = self.base
        head = self.change("frontend/app.js", "changed")
        tree = self.git("rev-parse", "HEAD^{tree}")
        self.git("commit", "--allow-empty", "-qm", "same content, new commit")
        self.assertNotEqual(head, self.git("rev-parse", "HEAD"))
        self.assertEqual(tree, self.git("rev-parse", "HEAD^{tree}"))
        self.git("checkout", "-qb", "target", base)
        self.change("src/main/target.java", "target only")
        self.git("merge", "--no-edit", head)
        self.assertNotEqual(tree, self.git("rev-parse", "HEAD^{tree}"))

    def test_policy_changes_may_lookup_certification_but_manual_missing_base_and_forks_execute(self):
        with patch.dict(os.environ, GITHUB_REPOSITORY="test/repo"):
            head = self.change("frontend/app.js", "frontend")
            self.assertTrue(evidence.eligible("push", {}, self.base, head, self.root))
            self.assertFalse(evidence.eligible("workflow_dispatch", {}, self.base, head, self.root))
            self.assertFalse(evidence.eligible("push", {}, "0" * 40, head, self.root))
            pr = {"pull_request": {"head": {"repo": {"full_name": "other/repo"}}}}
            self.assertFalse(evidence.eligible("pull_request", pr, self.base, head, self.root))
            changed = self.change(".github/workflows/ci.yml", "new policy")
            self.assertTrue(evidence.eligible("push", {}, head, changed, self.root))
            # Eligibility is not a skip: independent App certification is mandatory in lookup().


if __name__ == "__main__":
    unittest.main()
