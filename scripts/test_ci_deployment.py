import json
from pathlib import Path
import unittest
from unittest.mock import patch
import yaml
from deployment_state import ROLES, MARKER, attested, images, read, write
from release_policy import decide
from test_ci_policy import Repository

ROOT = Path(__file__).resolve().parents[1]
IMAGES = {role: "sha256:" + str(i) * 64 for i, role in enumerate(ROLES)}


class RuntimeEvidenceTest(Repository):
    def setUp(self):
        super().setUp()
        self.base = self.change(".gitignore", MARKER + "\n.deployment-*\n")

    def test_marker_after_health_write_and_metadata_checkout(self):
        with patch("deployment_state.images", return_value=IMAGES):
            (self.root / MARKER).write_text(json.dumps({'version': 1, 'sha': self.base, 'images': IMAGES}))
            self.assertEqual(self.base, read(self.root))
            self.change("docs/new.md", "metadata-only checkout")
            self.assertEqual(self.base, read(self.root))
            self.change("frontend/index.html", "unrecorded app")
            with self.assertRaises(ValueError):
                read(self.root)

    def test_changed_images_missing_marker_dirty_checkout(self):
        with self.assertRaises(OSError):
            read(self.root)
        state = {"version": 1, "sha": self.base, "images": IMAGES}
        changed = dict(IMAGES, api="sha256:" + "f" * 64)
        with self.assertRaises(ValueError):
            attested(self.root, state, changed)
        (self.root / "README.md").write_text("uncommitted", encoding="utf-8")
        with self.assertRaises(ValueError):
            attested(self.root, state, IMAGES)

    def test_closed_metadata_and_testing_pending_app_routes(self):
        app = self.change("src/main/App.java", "pending")
        docs = self.change("docs/new.md", "metadata")
        def event(base, target, branch):
            return {"pull_request": {"merged": True, "base": {"ref": "production", "sha": base}, "head": {"ref": branch, "repo": {"full_name": "test/repo"}}, "merge_commit_sha": target}}
        self.assertFalse(decide(self.root, "pull_request", event(app, docs, "docs/proposal"), "test/repo")["runtime_required"])
        self.assertTrue(decide(self.root, "pull_request", event(app, docs, "testing"), "test/repo", self.base)["runtime_required"])
        self.assertFalse(decide(self.root, "pull_request", event(app, docs, "testing"), "test/repo", app)["runtime_required"])
        self.assertFalse(decide(self.root, "pull_request", event(app, docs, "other"), "foreign/repo")["allowed"])
        self.assertTrue(decide(self.root, "workflow_dispatch", {}, "test/repo")["runtime_required"])

    def test_invalid_issue_form_blocks_metadata_release_validation(self):
        base = self.base
        bad = self.change(".github/ISSUE_TEMPLATE/bad.yml", "body: []")
        event = {"pull_request": {"merged": True, "base": {"ref": "production", "sha": base}, "head": {"ref": "docs/proposal", "repo": {"full_name": "test/repo"}}, "merge_commit_sha": bad}}
        with self.assertRaises(ValueError):
            decide(self.root, "pull_request", event, "test/repo")


class ImageEvidenceTest(unittest.TestCase):
    def test_collects_only_running_unambiguous_service_images(self):
        ids = {role: str(i + 1) * 64 for i, role in enumerate(ROLES)}
        def output(args, **kwargs):
            if args[0] == "sh":
                return ids[args[-1]].encode() + b"\n"
            role = next(role for role, value in ids.items() if value == args[-1])
            return json.dumps([{"State": {"Running": True}, "Image": IMAGES[role]}]).encode()
        with patch("deployment_state.subprocess.check_output", side_effect=output) as call:
            self.assertEqual(IMAGES, images(ROOT))
            self.assertEqual(8, call.call_count)
        with patch("deployment_state.subprocess.check_output", return_value=b"one\ntwo\n"):
            with self.assertRaises(ValueError):
                images(ROOT)


class WorkflowContractTest(unittest.TestCase):
    def test_heavy_jobs_fail_closed_and_trusted_base_used(self):
        text = (ROOT / ".github/workflows/ci.yml").read_text()
        workflow = yaml.load(text, Loader=yaml.BaseLoader)
        for job in ("java", "docker", "browser", "snapshot", "database-access"):
            self.assertEqual(["classification", "frontend"], workflow["jobs"][job]["needs"])
            self.assertIn("needs.frontend.outputs.complete != 'true'", workflow["jobs"][job]["if"])
            self.assertIn("!cancelled()", workflow["jobs"][job]["if"])
            self.assertIn("!= 'metadata'", workflow["jobs"][job]["if"])
        self.assertIn("base + ':scripts/ci_policy.py'", text)
        self.assertIn("tier=full", text)
        self.assertNotIn("paths-ignore:", text)

    def test_bootstrap_executes_base_policy_despite_tampered_head(self):
        import os
        import subprocess
        import sys
        import tempfile
        workflow = yaml.load((ROOT / ".github/workflows/ci.yml").read_text(), Loader=yaml.BaseLoader)
        script = workflow["jobs"]["classification"]["steps"][-1]["run"]
        code = script.split("python - <<'PY'\n", 1)[1].rsplit("\nPY", 1)[0]
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            def git(*args):
                return subprocess.check_output(["git", *args], cwd=root, stderr=subprocess.DEVNULL).decode().strip()
            git("init", "-q")
            git("config", "user.name", "Synthetic CI")
            git("config", "user.email", "ci@example.invalid")
            (root / "scripts").mkdir()
            policy = root / "scripts/ci_policy.py"
            policy.write_text((ROOT / "scripts/ci_policy.py").read_text(), encoding="utf-8")
            git("add", ".")
            git("commit", "-qm", "trusted base")
            base = git("rev-parse", "HEAD")
            policy.write_text("raise SystemExit('untrusted head must not execute')", encoding="utf-8")
            git("add", ".")
            git("commit", "-qm", "tampered classifier")
            event = root / "event.json"
            event.write_text(json.dumps({"pull_request": {"base": {"sha": base}, "head": {"sha": git("rev-parse", "HEAD")}}}))
            output = root / "output.txt"
            env = dict(os.environ, GITHUB_EVENT_NAME="pull_request", GITHUB_EVENT_PATH=str(event), GITHUB_OUTPUT=str(output), RUNNER_TEMP=temporary)
            subprocess.run([sys.executable, "-c", code], cwd=root, env=env, check=True, capture_output=True)
            self.assertEqual(["tier=full", "effective_tier=full"], output.read_text().splitlines())

    def test_metadata_gate_preserves_runtime_route_and_health_before_marker(self):
        workflow = yaml.load((ROOT / ".github/workflows/deploy-production.yml").read_text(), Loader=yaml.BaseLoader)
        config = workflow["jobs"]["deploy-vps"]
        self.assertEqual("release-policy", config["needs"])
        self.assertIn("runtime_required == 'true'", config["if"])
        self.assertEqual("production", config["environment"])
        self.assertNotIn("deploy-runner", workflow["jobs"])
        self.assertNotIn("secrets.", json.dumps(workflow["jobs"]["release-policy"]))
        source = json.dumps(config)
        self.assertIn("DEPLOYED_APPLICATION_SHA", source)
        self.assertIn("deployment skipped", source)
        operator = (ROOT / "scripts/deploy-vps.sh").read_text()
        self.assertIn('deployment_state.py" read', operator)
        self.assertIn('deploy_runtime.py" deploy', operator)
        runtime = (ROOT / 'scripts/deploy_runtime.py').read_text()
        self.assertLess(runtime.index("release_assets.verify_public(plan['assets'])"), runtime.index('state.write(root, plan)'))
        self.assertIn('DEPLOY_OPERATOR_VERSION=2', source)


if __name__ == "__main__":
    unittest.main()
