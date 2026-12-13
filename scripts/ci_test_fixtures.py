"""Synthetic GitHub App/API fixtures shared by the CI policy regressions."""
import copy
import datetime as dt
import json
import os
import tempfile
from unittest.mock import patch

import ci_proof
from repository_policy import SUITES

EPOCH = "test-epoch-20261213"
REAL_DATETIME = dt.datetime


class FixedDatetime(REAL_DATETIME):
    @classmethod
    def now(cls, tz=None):
        value = REAL_DATETIME(2026, 12, 13, 1, tzinfo=dt.timezone.utc)
        return value if tz is None else value.astimezone(tz)


def certificate(run, tree, checkout=None, fingerprint="b" * 64):
    value = {"version": 2, "epoch": EPOCH, "head_sha": run["head_sha"],
             "checkout_sha": checkout or run["head_sha"], "tree": tree, "policy": "d" * 64,
             "run_id": run["id"], "run_created_at": run["created_at"],
             "run_event": run["event"], "head_branch": run["head_branch"],
             "workflow_id": run.get("workflow_id"), "run_attempt": run["run_attempt"],
             "head_repository": run["head_repository"]["full_name"],
             "suites": {suite: {"executed": True, "fingerprint": fingerprint} for suite in SUITES}}
    return {"id": 800, "name": ci_proof.BASELINE, "head_sha": run["head_sha"],
            "app": {"id": 90001}, "status": "completed", "conclusion": "success",
            "output": {"text": ci_proof.MARKER + json.dumps(value)}}


def install(test, run, tree, checkout=None, fingerprint="b" * 64):
    check = certificate(copy.deepcopy(run), tree, checkout, fingerprint)
    def fetch(path):
        if "check-runs?" in path:
            return {"total_count": 1, "check_runs": [copy.deepcopy(check)]}
        raise AssertionError("Unexpected external API call in synthetic fixture")
    temporary = tempfile.TemporaryDirectory(prefix="ci-proof-fixture-")
    test.addCleanup(temporary.cleanup)
    patches = [patch.dict(os.environ, CI_GATE_APP_ID="90001", RUNNER_TEMP=temporary.name),
               patch("ci_proof.config", return_value={"version": 1, "evidence_epoch": EPOCH}),
               patch("ci_evidence.api", side_effect=fetch),
               patch("ci_frontend.dt.datetime", FixedDatetime)]
    for replacement in patches:
        replacement.start()
        test.addCleanup(replacement.stop)
    return check
