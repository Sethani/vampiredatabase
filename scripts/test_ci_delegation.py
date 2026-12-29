"""Synthetic authorization boundary tests. No GitHub writes, credentials or live dispatches."""
import copy
import io
import json
import os
from pathlib import Path
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import repository_gate
from repository_gate import Gate
import repository_policy as policy
import security_operator as operator


SETTINGS = {"approval_actors": ["Sethani"],
            "testing_approval_actors": ["Veerybird", "JenniferBoshuizen"],
            "evidence_epoch": "synthetic-delegation-epoch"}
CURRENT = {"number": 42, "head_sha": "a" * 40, "base_sha": "b" * 40,
           "checkout_sha": "c" * 40, "tree": "d" * 40, "policy": "e" * 64,
           "scope": "application", "base_ref": "testing", "tier": "full"}


def inputs(current=CURRENT, decision="approve"):
    return {"approval_pr": str(current["number"]), "approval_decision": decision,
            **{"approval_" + key: current[key] for key in ("head_sha", "base_sha", "tree", "policy", "scope")}}


class ActorPolicyTest(unittest.TestCase):
    def test_owner_delegate_and_unrelated_write_collaborator_matrix(self):
        for actor in ("Sethani", "Veerybird", "JenniferBoshuizen", "goblinbot", "Unknown"):
            for base in ("testing", "production"):
                for scope in ("application", "policy"):
                    with self.subTest(actor=actor, base=base, scope=scope):
                        current = dict(CURRENT, base_ref=base, scope=scope)
                        allowed = actor == "Sethani" or (actor in SETTINGS["testing_approval_actors"] and base == "testing" and scope == "application")
                        if allowed:
                            self.assertEqual("owner" if actor == "Sethani" else "testing-delegate",
                                             policy.approval_role(SETTINGS, actor, current))
                        else:
                            with self.assertRaises(ValueError): policy.approval_role(SETTINGS, actor, current)
        self.assertEqual("testing-delegate", policy.approval_role(SETTINGS, "veerybird", CURRENT))

    def test_actor_configuration_fails_closed_and_old_owner_configuration_still_works(self):
        self.assertEqual("owner", policy.approval_role({"approval_actors": ["Sethani"]}, "Sethani", CURRENT))
        for change in ({"approval_actors": []}, {"testing_approval_actors": "Veerybird"},
                       {"testing_approval_actors": ["Veerybird", "veerybird"]},
                       {"testing_approval_actors": ["Sethani"]}, {"testing_approval_actors": ["*"]}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                policy.approval_role(dict(SETTINGS, **change), "Sethani", CURRENT)
        for change in ({"scope": "unknown"}, {"base_ref": "dev-jen"}):
            with self.assertRaises(ValueError): policy.approval_role(SETTINGS, "Sethani", dict(CURRENT, **change))

    def test_delegate_dispatch_cannot_refresh_gate_mint_baseline_or_replay(self):
        for actor in SETTINGS["testing_approval_actors"]:
            for decision in ("approve", "revoke"):
                self.assertEqual("testing-delegate", policy.approval_dispatch_role(SETTINGS, inputs(decision=decision), actor, actor, 1))
            for value in ({}, {"baseline_run_id": "123"}, dict(inputs(), baseline_run_id="123"),
                          dict(inputs(), approval_decision="unknown"), dict(inputs(), approval_pr="0")):
                with self.assertRaises(ValueError): policy.approval_dispatch_role(SETTINGS, value, actor, actor, 1)
            for triggering, attempt in (("Sethani", 1), (actor, 2)):
                with self.assertRaises(ValueError): policy.approval_dispatch_role(SETTINGS, inputs(), actor, triggering, attempt)
        self.assertEqual("owner", policy.approval_dispatch_role(SETTINGS, {"baseline_run_id": "123"}, "Sethani", "Sethani", 1))


class PublisherTest(unittest.TestCase):
    def setUp(self):
        self.current = copy.deepcopy(CURRENT)
        self.pr = {"number": 42, "state": "open", "draft": False,
                   "head": {"sha": CURRENT["head_sha"]}, "base": {"sha": CURRENT["base_sha"]}}
        self.gate = Gate.__new__(Gate)
        self.gate.settings, self.gate.repository, self.gate.app_id = copy.deepcopy(SETTINGS), "test/repo", 90001
        self.gate.default = "f" * 40
        self.gate.fetch = lambda _: CURRENT["checkout_sha"]
        self.writes = []
        self.fresh = self.pr
        self.reads = 0
        def api(path, method="GET", body=None):
            if method == "POST":
                self.writes.append(body)
                return {}
            self.reads += 1
            return self.pr if self.reads == 1 else self.fresh
        self.gate.api = api

    def publish(self, actor, values=None):
        env = dict(GITHUB_ACTOR=actor, GITHUB_TRIGGERING_ACTOR=actor, GITHUB_RUN_ATTEMPT="1", GITHUB_RUN_ID="100")
        with patch.dict(os.environ, env), patch("repository_gate.policy.candidate", return_value=self.current):
            self.gate.approve(values or inputs(self.current))

    def test_publisher_audits_both_named_delegates_and_owner_decisions(self):
        for actor in ("Sethani", *SETTINGS["testing_approval_actors"]):
            for decision in ("approve", "revoke"):
                self.reads = 0
                self.publish(actor, inputs(decision=decision))
                check = self.writes[-1]
                self.assertEqual("VD testing owner approval", check["name"], "Existing App-bound context must remain stable")
                self.assertEqual("success" if decision == "approve" else "failure", check["conclusion"])
                value = json.loads(check["output"]["text"][len(policy.APPROVAL_MARKER):])
                self.assertEqual(actor, value["actor"])
                self.assertEqual("owner" if actor == "Sethani" else "testing-delegate", value["actor_role"])
                self.assertEqual(100, value["approval_run"])
                self.assertEqual(decision, value["decision"])
                for key in ("head_sha", "base_sha", "tree", "policy", "scope", "number", "base_ref"):
                    self.assertEqual(CURRENT[key], value[key])

    def test_direct_delegate_dispatch_cannot_authorize_production_or_policy_even_with_forged_inputs(self):
        for actor in SETTINGS["testing_approval_actors"]:
            for change in ({"base_ref": "production"}, {"scope": "policy"}, {"base_ref": "production", "scope": "policy"}):
                self.current = dict(CURRENT, **change)
                with self.subTest(actor=actor, change=change), self.assertRaises(ValueError):
                    self.publish(actor, inputs())
        with self.assertRaises(ValueError): self.publish("goblinbot")
        self.assertEqual([], self.writes)

    def test_each_exact_identity_and_concurrent_ref_change_blocks_publishing(self):
        for key in ("head_sha", "base_sha", "tree", "policy", "scope"):
            changed = inputs(); changed["approval_" + key] = "different"
            with self.subTest(key=key), self.assertRaises(ValueError): self.publish("Veerybird", changed)
        for side in ("head", "base"):
            self.reads = 0; self.fresh = copy.deepcopy(self.pr); self.fresh[side]["sha"] = "f" * 40
            with self.assertRaises(ValueError): self.publish("Veerybird")
        for field, value in (("state", "closed"), ("draft", True)):
            self.reads = 0; self.fresh = dict(self.pr, **{field: value})
            with self.assertRaises(ValueError): self.publish("Veerybird")
        self.assertEqual([], self.writes)

    def test_owner_still_authorizes_production_and_policy(self):
        for change in ({"base_ref": "production"}, {"scope": "policy"}):
            self.reads = 0; self.current = dict(CURRENT, **change)
            self.publish("Sethani")
            self.assertEqual("success", self.writes[-1]["conclusion"])

    def test_manual_baselines_remain_owner_only(self):
        self.gate.api = lambda _: {"event": "workflow_dispatch", "head_branch": "production",
                                   "head_repository": {"full_name": "test/repo"}, "actor": {"login": "Veerybird"}}
        with patch("repository_gate.subprocess.run") as fetch, patch.object(self.gate, "publish") as publish:
            self.gate.baseline(123)
            fetch.assert_not_called(); publish.assert_not_called()


class RecordedDecisionTest(unittest.TestCase):
    def setUp(self):
        self.current = copy.deepcopy(CURRENT)
        self.gate = Gate.__new__(Gate)
        self.gate.settings, self.gate.repository, self.gate.app_id = copy.deepcopy(SETTINGS), "test/repo", 90001

    def check(self, actor, conclusion="success", identity=1, **fields):
        value = {**self.current, "owner": actor, "actor": actor, "epoch": SETTINGS["evidence_epoch"], "repository": "test/repo", **fields}
        return {"id": identity, "name": "VD testing owner approval", "app": {"id": 90001}, "status": "completed",
                "conclusion": conclusion, "output": {"text": policy.APPROVAL_MARKER + json.dumps(value)}}

    def load(self, *checks):
        self.gate.api = lambda _: {"total_count": len(checks), "check_runs": checks}

    def test_current_actor_scope_and_role_are_checked_on_read(self):
        self.load(self.check("Veerybird", actor_role="testing-delegate")); self.assertTrue(self.gate.owner_approved(self.current))
        for check in (self.check("goblinbot"), self.check("Veerybird", actor_role="owner"),
                      self.check("Veerybird", owner="Sethani"), self.check("Veerybird", decision="revoke")):
            self.load(check); self.assertFalse(self.gate.owner_approved(self.current))
        self.load(self.check("Veerybird"))
        self.gate.settings["testing_approval_actors"] = []
        self.assertFalse(self.gate.owner_approved(self.current), "Removing delegation must invalidate its old grants")

    def test_decision_is_bound_to_each_candidate_identity(self):
        self.load(self.check("Veerybird"))
        for key in ("head_sha", "base_sha", "tree", "policy", "scope", "number", "base_ref"):
            with self.subTest(key=key):
                self.assertFalse(self.gate.owner_approved(dict(self.current, **{key: "different"})))

    def test_revocation_cannot_fall_back_to_standing_metadata_and_reapproval_is_explicit(self):
        self.current["tier"] = "metadata"
        self.load(); self.assertTrue(self.gate.owner_approved(self.current))
        self.load(self.check("standing-metadata-policy")); self.assertTrue(self.gate.owner_approved(self.current))
        grant = self.check("Sethani"); revoke = self.check("Veerybird", "failure", 2, decision="revoke")
        self.load(grant, revoke); self.assertFalse(self.gate.owner_approved(self.current))
        self.load(grant, revoke, self.check("JenniferBoshuizen", identity=3))
        self.assertTrue(self.gate.owner_approved(self.current))
        self.load(self.check("goblinbot")); self.assertFalse(self.gate.owner_approved(self.current))

    def test_production_reader_cannot_trust_delegate_or_standing_application_authority(self):
        production = dict(CURRENT, base_ref="production")
        with self.assertRaises(ValueError): policy.approval_record_role(SETTINGS, production, {"actor": "Veerybird"})
        with self.assertRaises(ValueError): policy.approval_record_role(SETTINGS, production, {"owner": "standing-metadata-policy"})
        self.assertEqual("owner", policy.approval_record_role(SETTINGS, production, {"owner": "Sethani"}))
        self.assertEqual("standing-metadata-policy", policy.approval_record_role(SETTINGS, dict(production, tier="metadata"), {"owner": "standing-metadata-policy"}))


class BridgeTest(unittest.TestCase):
    def setUp(self):
        self.actor = "Veerybird"; self.current = copy.deepcopy(CURRENT); self.calls = []
        self.pr = {"state": "open", "draft": False,
                   "head": {"sha": CURRENT["head_sha"]}, "base": {"sha": CURRENT["base_sha"]}}
        self.fresh = self.pr; self.reads = 0
        self.default = "f" * 40; self.head = self.default; self.dirty = b""
        def api(path, method="GET", body=None):
            if path == "user": return {"login": self.actor}
            if method == "POST": self.calls.append(body); return {}
            self.reads += 1
            return self.pr if self.reads == 1 else self.fresh
        def git(root, *args):
            if args[:2] == ("remote", "get-url"): return b"https://github.com/Sethani/vampiredatabase.git"
            if args[0] == "status": return self.dirty
            return (self.head if args[-1] == "HEAD" else self.default if args[-1] == "refs/gate/default" else CURRENT["checkout_sha"]).encode()
        for p in (patch("security_operator.api", side_effect=api), patch("security_operator.git", side_effect=git),
                  patch("security_operator.ci_proof.config", return_value=copy.deepcopy(SETTINGS)),
                  patch("security_operator.subprocess.run", return_value=SimpleNamespace(returncode=0)),
                  patch("security_operator.policy.candidate", side_effect=lambda *a: self.current)):
            p.start(); self.addCleanup(p.stop)
        self.output = io.StringIO(); p = patch("sys.stdout", self.output); p.start(); self.addCleanup(p.stop)

    def apply(self, **overrides):
        args = dict(pr_number=42, scope=self.current["scope"], reviewed_tree=CURRENT["tree"], reviewed_policy=CURRENT["policy"],
                    reviewed_head=CURRENT["head_sha"], reviewed_base=CURRENT["base_sha"], apply=True)
        operator.approval(**dict(args, **overrides))

    def test_bridge_preview_exposes_actor_role_without_dispatch_and_apply_binds_all_identities(self):
        self.apply(apply=False)
        value = json.loads(self.output.getvalue())
        self.assertFalse(value["published"]); self.assertEqual("testing-delegate", value["approval_preview"]["actor_role"])
        self.assertEqual([], self.calls)
        self.reads = 0; self.apply()
        self.assertEqual("production", self.calls[0]["ref"])
        self.assertEqual(inputs(), self.calls[0]["inputs"])

    def test_bridge_denies_unrelated_user_production_and_policy(self):
        for actor, change in [("goblinbot", {}), ("Veerybird", {"base_ref": "production"}),
                              ("JenniferBoshuizen", {"scope": "policy"})]:
            self.actor = actor; self.current = dict(CURRENT, **change)
            with self.assertRaises(ValueError): self.apply()
        self.assertEqual([], self.calls)

    def test_owner_bridge_keeps_production_policy_and_revocation(self):
        self.actor = "Sethani"; self.current = dict(CURRENT, base_ref="production", scope="policy")
        self.apply(decision="revoke")
        self.assertEqual(inputs(self.current, "revoke"), self.calls[0]["inputs"])

    def test_same_tree_new_head_or_base_is_not_the_reviewed_candidate(self):
        for key in ("head_sha", "base_sha"):
            self.current = dict(CURRENT, **{key: "9" * 40})
            with self.subTest(key=key), self.assertRaises(ValueError): self.apply()
        for key in ("reviewed_head", "reviewed_base", "reviewed_tree", "reviewed_policy"):
            self.current = copy.deepcopy(CURRENT)
            with self.assertRaises(ValueError): self.apply(**{key: None})
        self.assertEqual([], self.calls)

    def test_bridge_requires_clean_released_checkout_and_rechecks_ref_changes(self):
        self.head = CURRENT["head_sha"]
        with self.assertRaises(ValueError): self.apply()
        self.head = self.default; self.dirty = b" M scripts/repository_policy.py"
        with self.assertRaises(ValueError): self.apply()
        self.dirty = b""; self.reads = 0; self.fresh = copy.deepcopy(self.pr); self.fresh["head"]["sha"] = "9" * 40
        with self.assertRaises(ValueError): self.apply()
        self.assertEqual([], self.calls)


class DispatchBoundaryTest(unittest.TestCase):
    def test_named_delegate_dispatch_reaches_publisher_without_administrative_operations(self):
        with tempfile.TemporaryDirectory() as temporary:
            event = Path(temporary) / "event.json"; event.write_text(json.dumps({"inputs": inputs()}), encoding="utf-8")
            for actor in SETTINGS["testing_approval_actors"]:
                env = dict(GITHUB_REPOSITORY="test/repo", GITHUB_REPOSITORY_ID="123", GITHUB_REF="refs/heads/production",
                           GITHUB_EVENT_NAME="workflow_dispatch", GITHUB_EVENT_PATH=str(event), CI_GATE_APP_ID="90001",
                           CI_GATE_INSTALLATION_ID="123", CI_GATE_PRIVATE_KEY="synthetic-test-placeholder",
                           GITHUB_ACTOR=actor, GITHUB_TRIGGERING_ACTOR=actor, GITHUB_RUN_ATTEMPT="1")
                with patch.dict(os.environ, env), patch("repository_gate.ci_proof.config", return_value=SETTINGS), \
                     patch("repository_gate.installation_token", return_value="synthetic-test-token"), \
                     patch("repository_gate.request") as request, patch("repository_gate.Gate") as constructor:
                    gate = constructor.return_value; gate.pages.return_value = []
                    repository_gate.main()
                    gate.approve.assert_called_once_with(inputs())
                    gate.baseline.assert_not_called()
                    request.assert_called_once_with("/installation/token", "synthetic-test-token", "DELETE")

    def test_rejected_direct_dispatches_never_mint_app_credentials(self):
        cases = [("goblinbot", "goblinbot", 1, inputs()),
                 ("Veerybird", "Veerybird", 2, inputs()), ("Veerybird", "Sethani", 1, inputs()),
                 ("Veerybird", "Veerybird", 1, {}), ("Veerybird", "Veerybird", 1, {"baseline_run_id": "123"}),
                 ("JenniferBoshuizen", "JenniferBoshuizen", 1, dict(inputs(), baseline_run_id="123"))]
        with tempfile.TemporaryDirectory() as temporary:
            event = Path(temporary) / "event.json"
            for actor, triggering, attempt, values in cases:
                event.write_text(json.dumps({"inputs": values}), encoding="utf-8")
                env = dict(GITHUB_REPOSITORY="test/repo", GITHUB_REF="refs/heads/production", GITHUB_EVENT_NAME="workflow_dispatch",
                           GITHUB_EVENT_PATH=str(event), CI_GATE_APP_ID="90001", GITHUB_ACTOR=actor,
                           GITHUB_TRIGGERING_ACTOR=triggering, GITHUB_RUN_ATTEMPT=str(attempt))
                with self.subTest(actor=actor, inputs=values), patch.dict(os.environ, env), \
                     patch("repository_gate.ci_proof.config", return_value=SETTINGS), \
                     patch("repository_gate.installation_token") as mint:
                    with self.assertRaises(ValueError): repository_gate.main()
                    mint.assert_not_called()


class ProductionBoundaryTest(unittest.TestCase):
    def test_delegate_native_merger_does_not_replace_owner_authorization(self):
        current = dict(CURRENT, base_ref="production")
        proof = {**current, "epoch": SETTINGS["evidence_epoch"]}
        pr = {"merged": True, "number": 42, "base": {"ref": "production"},
              "head": {"sha": CURRENT["head_sha"], "repo": {"full_name": "test/repo"}}}
        env = dict(GITHUB_REF="refs/heads/production", GITHUB_EVENT_NAME="push", GITHUB_ACTOR="Veerybird",
                   GITHUB_REPOSITORY="test/repo", CI_GATE_APP_ID="90001", CI_GATE_ENABLED="true")
        def git(root, *args):
            if args[0] == "show": return (CURRENT["base_sha"] + " " + CURRENT["head_sha"]).encode()
            return (CURRENT["tree"] if args[-1].endswith('^{tree}') else "f" * 40).encode()
        for actor, allowed in (("Sethani", True), ("Veerybird", False), ("JenniferBoshuizen", False), ("goblinbot", False)):
            decision = {**proof, "repository": "test/repo", "owner": actor}
            checks = [{"id": 1, "name": "Production acceptance"},
                      {"id": 2, "name": "VD production owner approval", "app": {"id": 90001},
                       "status": "completed", "conclusion": "success",
                       "output": {"text": policy.APPROVAL_MARKER + json.dumps(decision)}}]
            with self.subTest(actor=actor), patch.dict(os.environ, env), \
                 patch("security_operator.release_context.load", return_value={"pull_request": pr}), \
                 patch("security_operator.ci_proof.config", return_value=SETTINGS), patch("security_operator.git", side_effect=git), \
                 patch("security_operator.api", return_value={"total_count": 2, "check_runs": checks}), \
                 patch("security_operator.ci_proof.parse", return_value=proof), \
                 patch("security_operator.policy.policy_digest", return_value=CURRENT["policy"]):
                if allowed: operator.verify_release()
                else:
                    with self.assertRaises(ValueError): operator.verify_release()

    def test_delegate_cannot_dispatch_manual_production_even_readonly(self):
        env = dict(GITHUB_REF="refs/heads/production", GITHUB_EVENT_NAME="workflow_dispatch",
                   GITHUB_ACTOR="Veerybird", GITHUB_TRIGGERING_ACTOR="Veerybird")
        with patch.dict(os.environ, env), patch("security_operator.release_context.load", return_value={"inputs": {"operation": "check-vps"}}), \
             patch("security_operator.ci_proof.config", return_value=SETTINGS), patch("security_operator.api") as api:
            with self.assertRaises(ValueError): operator.verify_release()
            api.assert_not_called()


if __name__ == "__main__":
    unittest.main()
