import copy
import datetime as dt
import gzip
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import yaml
import ci_frontend as frontend
import ci_evidence as evidence
from ci_test_fixtures import EPOCH, install
from ci_policy import classify
from test_ci_policy import Repository

ROOT = Path(__file__).resolve().parents[1]
IMAGE = "sha256:" + "a" * 64


def run_fixture():
    return dict(id=100, head_sha="b" * 40, event="push", status="completed", conclusion="success",
                path=".github/workflows/ci.yml", run_attempt=1, head_branch="dev-ben",
                head_repository={"full_name": "test/repo"}, created_at="2026-12-13T00:00:00Z")


def jobs_fixture():
    jobs = [dict(name=name, conclusion="success", steps=[dict(name="Execute suite", conclusion="success")])
            for name in evidence.SUITES.values()]
    jobs += [dict(name=name, conclusion="success", steps=[])
             for name in ("Classify complete change set", "Policy and metadata validation")]
    browser = next(j for j in jobs if j["name"] == evidence.SUITES["browser"])
    browser["steps"] += [dict(name=name, conclusion="success") for name in ("Export backend image", "Publish backend image")]
    return jobs


class ImageProvenanceTest(unittest.TestCase):
    def setUp(self):
        self.environment = patch.dict(os.environ, GITHUB_REPOSITORY="test/repo")
        self.environment.start()
        self.addCleanup(self.environment.stop)
        self.now = dt.datetime(2026, 12, 13, 1, tzinfo=dt.timezone.utc)
        self.run = run_fixture()
        self.jobs = jobs_fixture()
        install(self, self.run, "e" * 40)

    def test_only_complete_fresh_trusted_full_runs_supply_images(self):
        self.assertTrue(frontend.trusted_full_run(self.run, self.jobs, self.now))
        for field, value in [("event", "pull_request"), ("status", "in_progress"), ("conclusion", "failure"),
                             ("conclusion", "cancelled"), ("head_branch", "untrusted"), ("run_attempt", 2),
                             ("path", ".github/workflows/other.yml"), ("head_repository", {"full_name": "fork/repo"}),
                             ("created_at", "2026-12-11T00:00:00Z"), ("created_at", "2026-12-14T00:00:00Z")]:
            run = dict(self.run, **{field: value})
            self.assertFalse(frontend.trusted_full_run(run, self.jobs, self.now), (field, value))

    def test_reused_skipped_failed_or_missing_suites_and_publication_are_insufficient(self):
        for index in range(len(self.jobs)):
            jobs = copy.deepcopy(self.jobs)
            jobs[index]["conclusion"] = "skipped"
            self.assertFalse(frontend.trusted_full_run(self.run, jobs, self.now))
        for name in evidence.SUITES.values():
            jobs = copy.deepcopy(self.jobs)
            job = next(j for j in jobs if j["name"] == name)
            job["steps"][0]["conclusion"] = "skipped"
            self.assertFalse(frontend.trusted_full_run(self.run, jobs, self.now))
        self.assertFalse(frontend.trusted_full_run(self.run, self.jobs[:-1], self.now))
        self.assertFalse(frontend.trusted_full_run(self.run, self.jobs + [self.jobs[0]], self.now))


class CompatibilityTest(Repository):
    def setUp(self):
        super().setUp()
        self.source = self.change("src/main/App.java", "backend")
        self.run = dict(run_fixture(), head_sha=self.source)
        self.artifact = dict(name=frontend.ARTIFACT, expired=False, workflow_run={"id": 100}, id=50)
        install(self, self.run, self.git("rev-parse", self.source + "^{tree}"))

    def manifest(self, sha, archive_digest="c" * 64):
        return dict(version=2, epoch=EPOCH, source=sha, tree=self.git("rev-parse", sha + "^{tree}"), run_id=100,
                    backend_key=frontend.backend_key(self.root, sha), image=IMAGE, archive_sha256=archive_digest)

    def test_html_js_css_assets_and_metadata_preserve_backend_compatibility(self):
        original = frontend.backend_key(self.root, self.source)
        for path in ("frontend/a.html", "frontend/a.js", "frontend/a.css", "frontend/a.png", "frontend/a.woff2", "docs/help.md"):
            candidate = self.change(path, "synthetic")
            self.assertEqual(original, frontend.backend_key(self.root, candidate))
            frontend.validate_manifest(self.root, self.manifest(self.source), self.run, self.artifact, candidate)
        self.assertEqual("frontend", classify(self.root, self.source, candidate)["tier"])

    def test_backend_contract_dependencies_configuration_and_unknown_inputs_differ(self):
        for path in ("src/main/App.java", "openapi/api.yaml", "pom.xml", "package-lock.json", "docker/api/Dockerfile",
                     "scripts/tool.mjs", ".github/workflows/ci.yml", "frontend/unknown.bin"):
            original = frontend.backend_key(self.root, self.git("rev-parse", "HEAD"))
            candidate = self.change(path, "new input")
            self.assertNotEqual(original, frontend.backend_key(self.root, candidate))
            with self.assertRaises(ValueError):
                frontend.validate_manifest(self.root, self.manifest(self.source), self.run, self.artifact, candidate)

    def test_forged_source_tree_key_image_or_artifact_rejected(self):
        candidate = self.change("frontend/a.html", "website")
        manifest = self.manifest(self.source)
        for field, value in [("source", candidate), ("tree", "0" * 40), ("backend_key", "0" * 64),
                             ("image", "app:latest"), ("archive_sha256", "bad"), ("run_id", 200), ("version", 3), ("epoch", "pre-rewrite")]:
            with self.assertRaises(ValueError):
                frontend.validate_manifest(self.root, dict(manifest, **{field: value}), self.run, self.artifact, candidate)
        for field, value in [("name", "untrusted"), ("expired", True), ("workflow_run", {"id": 200})]:
            with self.assertRaises(ValueError):
                frontend.validate_manifest(self.root, manifest, self.run, dict(self.artifact, **{field: value}), candidate)

    def archive(self, directory, image_data=None, member="backend.tar.gz", corrupt=False):
        if image_data is None:
            stream = io.BytesIO()
            with tarfile.open(fileobj=stream, mode="w") as archive:
                entry = tarfile.TarInfo("app/clean.txt")
                entry.size = 9
                archive.addfile(entry, io.BytesIO(b"synthetic"))
            image_data = stream.getvalue()
        packed = gzip.compress(image_data)
        import hashlib
        manifest = self.manifest(self.source, hashlib.sha256(packed).hexdigest())
        if corrupt:
            manifest["archive_sha256"] = "0" * 64
        def download(artifact, target):
            with zipfile.ZipFile(target, "w") as archive:
                archive.writestr("manifest.json", json.dumps(manifest))
                archive.writestr(member, packed)
        return download

    def test_archive_checks_then_exact_loaded_image_and_platform(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            with patch("ci_frontend.download_archive", side_effect=self.archive(directory)), \
                 patch("ci_frontend.evidence.command", side_effect=["loaded", IMAGE, "linux/amd64"]) as command:
                manifest = frontend.load_archive(self.root, self.artifact, self.run, self.source, directory)
                self.assertEqual(IMAGE, manifest["image"])
                self.assertEqual("load", command.call_args_list[0].args[1])
            with patch("ci_frontend.download_archive", side_effect=self.archive(directory)), \
                 patch("ci_frontend.evidence.command", side_effect=["loaded", "sha256:" + "b" * 64]), self.assertRaises(ValueError):
                frontend.load_archive(self.root, self.artifact, self.run, self.source, directory)

    def test_corruption_paths_and_expansion_bombs_never_reach_docker(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            for options in ({"corrupt": True}, {"member": "../backend.tar.gz"}, {"image_data": b"x" * 100}):
                with patch("ci_frontend.download_archive", side_effect=self.archive(directory, **options)), \
                     patch("ci_frontend.MAX_EXPANDED", 20), patch("ci_frontend.evidence.command") as command, self.assertRaises(ValueError):
                    frontend.load_archive(self.root, self.artifact, self.run, self.source, directory)
                command.assert_not_called()

    def test_sensitive_image_archive_is_rejected_before_docker_load(self):
        stream = io.BytesIO()
        with tarfile.open(fileobj=stream, mode="w") as archive:
            data = b"-----BEGIN PRIVATE KEY-----\n" + b"A" * 128 + b"\n-----END PRIVATE KEY-----"
            entry = tarfile.TarInfo("earlier-layer/renamed.txt")
            entry.size = len(data)
            archive.addfile(entry, io.BytesIO(data))
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            with patch("ci_frontend.download_archive", side_effect=self.archive(directory, image_data=stream.getvalue())), \
                 patch("ci_frontend.evidence.command") as command, self.assertRaises(subprocess.CalledProcessError):
                frontend.load_archive(self.root, self.artifact, self.run, self.source, directory)
            command.assert_not_called()

    def test_manual_mixed_and_missing_images_fall_back(self):
        candidate = self.change("frontend/a.css", "website")
        event = {"before": self.source, "after": candidate}
        with patch.dict(os.environ, GITHUB_RUN_ID="200", GITHUB_REPOSITORY="test/repo"), \
             patch("ci_frontend.evidence.api", return_value={"workflow_runs": []}):
            with self.assertRaises(ValueError):
                frontend.select(self.root, "push", event)
            with self.assertRaises(ValueError):
                frontend.select(self.root, "workflow_dispatch", event)
            mixed = self.change("src/main/App.java", "changed backend")
            with self.assertRaises(ValueError):
                frontend.select(self.root, "push", {"before": self.source, "after": mixed})


class FrontendWorkflowTest(unittest.TestCase):
    def test_no_full_suite_skips_without_successful_frontend_completion(self):
        workflow = yaml.load((ROOT / ".github/workflows/ci.yml").read_text(), Loader=yaml.BaseLoader)
        gate = workflow["jobs"]["frontend"]
        self.assertIn("tier == 'frontend'", gate["if"])
        steps = {step.get("name"): step for step in gate["steps"]}
        self.assertIn("success()", steps["Record verified frontend completion"]["if"])
        self.assertIn("steps.backend.outputs.ready == 'true'", steps["Record verified frontend completion"]["if"])
        self.assertIn("steps.backend.outcome == 'success'", steps["Record verified frontend completion"]["if"])
        self.assertIn('test -n "$CI_BACKEND_IMAGE"', steps["Run complete functional Chromium suite against selected backend"]["run"])
        for suite in evidence.SUITES:
            job = workflow["jobs"][suite]
            self.assertEqual(["classification", "frontend"], job["needs"])
            self.assertIn("needs.frontend.outputs.complete != 'true'", job["if"])
            self.assertIn("needs.frontend.result != 'success'", job["if"])
        publisher = {step.get("name"): step for step in workflow["jobs"]["browser"]["steps"]}
        self.assertIn("pull_request", publisher["Publish backend image"]["if"])
        self.assertIn("steps.backend_export.outcome == 'success'", publisher["Publish backend image"]["if"])
        self.assertEqual("true", publisher["Publish backend image"]["continue-on-error"])
        self.assertIn("ci_frontend.py export", publisher["Export backend image"]["run"])

    def test_backend_publication_requires_successful_distribution_inspection(self):
        workflow = yaml.load((ROOT / ".github/workflows/ci.yml").read_text(), Loader=yaml.BaseLoader)
        steps = {step.get("name"): step for step in workflow["jobs"]["browser"]["steps"]}
        self.assertEqual("backend_export", steps["Export backend image"]["id"])
        self.assertIn("steps.backend_export.outcome == 'success'", steps["Publish backend image"]["if"])
        trusted = workflow["jobs"]["frontend"]["steps"][1]["run"]
        self.assertIn("'check-distribution.py'", trusted)

    def test_gate_executes_base_helper_not_proposed_helper(self):
        workflow = yaml.load((ROOT / ".github/workflows/ci.yml").read_text(), Loader=yaml.BaseLoader)
        script = workflow["jobs"]["frontend"]["steps"][1]["run"]
        code = script.split("python3 - <<'PY'\n", 1)[1].rsplit("\nPY", 1)[0]
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            def git(*args):
                return subprocess.check_output(["git", *args], cwd=root, stderr=subprocess.DEVNULL).decode().strip()
            git("init", "-q")
            git("config", "user.name", "Synthetic")
            git("config", "user.email", "ci@example.invalid")
            (root / "scripts").mkdir()
            helper = root / "scripts/ci_frontend.py"
            helper.write_text("import os\nwith open(os.environ['GITHUB_OUTPUT'], 'a') as f: f.write('ready=false\\n')\n")
            for name in ("ci_policy.py", "ci_evidence.py", "ci_proof.py", "check-distribution.py"):
                (root / "scripts" / name).write_text("# synthetic trusted dependency\n")
            git("add", ".")
            git("commit", "-qm", "trusted")
            base = git("rev-parse", "HEAD")
            helper.write_text("raise SystemExit('untrusted head must not execute')")
            event = root / "event.json"
            event.write_text(json.dumps({"before": base}))
            output = root / "output.txt"
            subprocess.run([sys.executable, "-c", code], cwd=root, check=True, capture_output=True,
                           env=dict(os.environ, GITHUB_EVENT_NAME="push", GITHUB_EVENT_PATH=str(event), RUNNER_TEMP=temporary, GITHUB_OUTPUT=str(output)))
            self.assertEqual("ready=false\n", output.read_text())


if __name__ == "__main__":
    unittest.main()
