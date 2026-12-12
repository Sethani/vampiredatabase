import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from ci_policy import classify, event_result, parse_diff, path_tier, release_decision


class Repository(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git("init", "-q")
        self.git("config", "user.name", "Synthetic CI")
        self.git("config", "user.email", "ci@example.invalid")
        self.git("config", "core.autocrlf", "false")
        self.git("config", "core.filemode", "false")
        self.base = self.change("README.md", "initial")

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.root, stderr=subprocess.DEVNULL).decode().strip()

    def change(self, name, content):
        file = self.root / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(content, encoding="utf-8")
        self.git("add", "--", name)
        self.git("commit", "-qm", "synthetic change")
        return self.git("rev-parse", "HEAD")


class ChangePolicyTest(Repository):
    def test_metadata_nested_docs_and_form(self):
        for path in ("docs/a.md", "docs/nested/a.md", ".github/ISSUE_TEMPLATE/new.yml", ".github/PULL_REQUEST_TEMPLATE.md"):
            head = self.change(path, "data")
            self.assertEqual("metadata", classify(self.root, self.base, head)["effective_tier"])

    def test_complete_pr_and_push_ranges_not_last_commit(self):
        self.change("src/main/App.java", "backend")
        head = self.change("docs/change.md", "notes")
        for event, body in [("push", {"before": self.base, "after": head}), ("pull_request", {"pull_request": {"base": {"sha": self.base}, "head": {"sha": head}}})]:
            self.assertEqual("full", event_result(self.root, event, body)["effective_tier"])

    def test_pr_merge_base_excludes_target_only_changes(self):
        branch = self.git("branch", "--show-current")
        self.git("checkout", "-qb", "proposal")
        head = self.change("docs/proposal.md", "notes")
        self.git("checkout", branch)
        target = self.change("src/main/new.java", "target-only")
        self.assertEqual("metadata", classify(self.root, target, head, pull_request=True)["tier"])
        self.assertEqual("full", classify(self.root, target, head)["tier"])

    def test_frontend_is_recognized_but_still_full(self):
        for suffix in ("html", "js", "css", "svg"):
            head = self.change("frontend/probe." + suffix, "website")
            result = classify(self.root, self.base, head)
            self.assertEqual("frontend", result["tier"])
            self.assertEqual("full", result["effective_tier"])

    def test_unknown_contract_dependency_and_policy_paths(self):
        for path in ("AGENTS.md", "package.json", "openapi/api.yml", "scripts/ci_policy.py", ".github/workflows/ci.yml", "docker/api/Dockerfile", "docs/script.py", "README.MD"):
            self.assertEqual("full", path_tier(path))

    def test_metadata_rename_and_unsafe_rename(self):
        self.change("docs/old.md", "same text")
        base = self.git("rev-parse", "HEAD")
        self.git("mv", "docs/old.md", "docs/new.md")
        self.git("commit", "-qm", "rename")
        self.assertEqual("metadata", classify(self.root, base, self.git("rev-parse", "HEAD"))["tier"])
        base = self.git("rev-parse", "HEAD")
        self.git("mv", "docs/new.md", "outside.md")
        self.git("commit", "-qm", "unsafe rename")
        self.assertEqual("full", classify(self.root, base, self.git("rev-parse", "HEAD"))["tier"])

    def test_deletion_and_file_modes(self):
        base = self.change("docs/remove.md", "notes")
        self.git("rm", "docs/remove.md")
        self.git("commit", "-qm", "delete")
        self.assertEqual("metadata", classify(self.root, base, self.git("rev-parse", "HEAD"))["tier"])
        for mode in ("100755", "120000", "160000"):
            raw = f":100644 {mode} {'a'*40} {'b'*40} M".encode() + b"\0docs/a.md\0"
            with self.assertRaises(ValueError):
                parse_diff(raw)

    def test_failure_fallback_manual_empty_and_new_branch(self):
        for base in (None, "0" * 40, "f" * 40, "--help"):
            self.assertEqual("full", classify(self.root, base, self.base)["effective_tier"])
        self.assertEqual("full", classify(self.root, self.base, self.base)["effective_tier"])
        self.assertEqual("full", event_result(self.root, "workflow_dispatch", {})["effective_tier"])
        self.assertEqual("full", event_result(self.root, "push", {"before": "0" * 40, "after": self.base})["effective_tier"])
        with self.assertRaises((ValueError, UnicodeError)):
            parse_diff(b":100644 100644 a b M\0docs/\xff.md\0")
        for path in ("docs/../README.md", "docs//a.md", "docs/a\n.md", "docs\\a.md"):
            self.assertEqual("full", path_tier(path))

    def test_actual_deployed_delta_prevents_skipping_pending_app(self):
        deployed = self.base
        application = self.change("src/main/App.java", "pending app")
        docs = self.change("docs/update.md", "metadata")
        self.assertEqual("metadata", classify(self.root, application, docs)["tier"])
        self.assertTrue(release_decision(self.root, application, docs, deployed, testing=True)["runtime_required"])
        self.assertFalse(release_decision(self.root, application, docs, application, testing=True)["runtime_required"])
        self.assertTrue(release_decision(self.root, application, docs, None, testing=True)["runtime_required"])

    def test_sync_preserves_pending_app_but_release_is_still_full(self):
        self.git("checkout", "-qb", "testing")
        pending = self.change("src/main/pending.java", "unreleased")
        self.git("checkout", "-qb", "metadata-production", self.base)
        docs = self.change("docs/sync.md", "notes")
        self.git("checkout", "-qb", "sync-into-testing", pending)
        self.git("merge", "--no-edit", docs)
        synced = self.git("rev-parse", "HEAD")
        self.assertEqual("unreleased", (self.root / "src/main/pending.java").read_text())
        self.assertEqual("metadata", classify(self.root, pending, synced, pull_request=True)["tier"])
        self.assertEqual("full", classify(self.root, docs, synced, pull_request=True)["tier"])
        self.assertTrue(release_decision(self.root, docs, synced, self.base, testing=True)["runtime_required"])

    def test_git_executable_and_symlink_modes_are_full(self):
        self.git("update-index", "--chmod=+x", "README.md")
        self.git("commit", "-qm", "executable metadata")
        self.assertEqual("full", classify(self.root, self.base, self.git("rev-parse", "HEAD"))["tier"])
        oid = subprocess.check_output(["git", "hash-object", "-w", "--stdin"], cwd=self.root, input=b"README.md").decode().strip()
        base = self.git("rev-parse", "HEAD")
        self.git("update-index", "--add", "--cacheinfo", "120000," + oid + ",docs/link.md")
        self.git("commit", "-qm", "symlink metadata")
        self.assertEqual("full", classify(self.root, base, self.git("rev-parse", "HEAD"))["tier"])

    def test_cli_emits_distinct_github_output_lines_for_metadata(self):
        import os
        import sys
        head = self.change("docs/cli.md", "metadata")
        event = self.root / "event.json"
        event.write_text(json.dumps({"before": self.base, "after": head}), encoding="utf-8")
        output = self.root / "output.txt"
        script = Path(__file__).with_name("ci_policy.py").resolve()
        subprocess.run([sys.executable, str(script), "--repo", str(self.root), "--event", "push", "--event-file", str(event)],
            env=dict(os.environ, GITHUB_OUTPUT=str(output)), check=True, capture_output=True)
        self.assertEqual(["tier=metadata", "effective_tier=metadata"], output.read_text().splitlines())

    def test_release_routes_and_manual_full(self):
        docs = self.change("docs/update.md", "notes")
        direct = release_decision(self.root, self.base, docs, None)
        self.assertTrue(direct["allowed"])
        self.assertFalse(direct["runtime_required"])
        self.assertFalse(release_decision(self.root, self.base, docs, None, same_repo=False)["allowed"])
        app = self.change("frontend/index.html", "app")
        self.assertFalse(release_decision(self.root, docs, app, None)["allowed"])
        self.assertTrue(release_decision(self.root, docs, app, docs, testing=True)["runtime_required"])
        self.assertFalse(release_decision(self.root, docs, app, app, testing=True)["runtime_required"])
        self.assertTrue(release_decision(self.root, docs, app, app, manual=True)["runtime_required"])


if __name__ == "__main__":
    unittest.main()
