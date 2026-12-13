"""Read-only validation of evidence certified by the dedicated repository GitHub App.

Neither a check name nor the ordinary GitHub Actions integration can certify evidence.
Only JSON data is read; no artifact content is executed.
"""
import datetime as dt
import json
import os
from pathlib import Path
import re

CHECKS = {"testing": "Testing acceptance", "production": "Production acceptance"}
CHECK = CHECKS["production"]
BASELINE = "VD CI baseline"
MARKER = "VD-CI-PROOF-2\n"
SHA = re.compile(r"[0-9a-f]{40}")
HASH = re.compile(r"[0-9a-f]{64}")


def config(root="."):
    result = json.loads((Path(root) / ".github/ci-security.json").read_text(encoding="utf-8"))
    if result.get("version") != 1 or not re.fullmatch(r"[a-zA-Z0-9_-]{8,80}", result.get("evidence_epoch", "")):
        raise ValueError("Invalid security/evidence epoch")
    return result


def app_id():
    value = int(os.environ.get("CI_GATE_APP_ID", "0") or "0")
    if value <= 0 or value == 15368:  # Ordinary GitHub Actions is not the independent publisher.
        raise ValueError("Dedicated CI gate App is not configured")
    return value


def parse(check, epoch, now, max_age=dt.timedelta(hours=6)):
    if check.get("app", {}).get("id") != app_id() or check.get("name") not in (*CHECKS.values(), BASELINE):
        raise ValueError("Untrusted check publisher")
    if check.get("status") != "completed" or check.get("conclusion") != "success":
        raise ValueError("Incomplete acceptance proof")
    text = check.get("output", {}).get("text", "")
    if not isinstance(text, str) or len(text) > 60000 or not text.startswith(MARKER):
        raise ValueError("Missing bounded acceptance proof")
    value = json.loads(text[len(MARKER):])
    if value.get("version") != 2 or value.get("epoch") != epoch:
        raise ValueError("Evidence belongs to another epoch")
    if not SHA.fullmatch(value.get("checkout_sha", "")) or not SHA.fullmatch(value.get("tree", "")):
        raise ValueError("Invalid tested source identity")
    if not HASH.fullmatch(value.get("policy", "")):
        raise ValueError("Missing approved policy identity")
    created = dt.datetime.fromisoformat(value["run_created_at"].replace("Z", "+00:00"))
    if created.tzinfo is None or not dt.timedelta(0) <= now - created <= max_age:
        raise ValueError("Expired or future-dated execution")
    if value.get("head_sha") != check.get("head_sha") or not SHA.fullmatch(value.get("head_sha", "")):
        raise ValueError("Proof/check source mismatch")
    return value


def matches_run(value, run):
    return (
        value.get("run_id") == run.get("id")
        and value.get("head_sha") == run.get("head_sha")
        and value.get("run_created_at") == run.get("created_at")
        and run.get("status") == "completed"
        and run.get("conclusion") == "success"
        and run.get("path") == ".github/workflows/ci.yml"
        and run.get("event") in ("push", "pull_request", "workflow_dispatch")
        and run.get("run_attempt") == 1
        and all(value.get(key) == run.get(source) for key, source in
                (("run_event", "event"), ("head_branch", "head_branch"),
                 ("workflow_id", "workflow_id"), ("run_attempt", "run_attempt")))
        and value.get("head_repository") == run.get("head_repository", {}).get("full_name")
    )


def certified(fetch, run, epoch, now, max_age=dt.timedelta(hours=6)):
    checks = fetch(f"commits/{run['head_sha']}/check-runs?app_id={app_id()}&per_page=100&filter=all")
    if checks.get("total_count", 101) > 100:
        raise ValueError("Acceptance proof pagination requires investigation")
    latest = {}
    for check in checks.get("check_runs", []):
        name = check.get("name")
        if name not in latest or check.get("id", 0) > latest[name].get("id", 0):
            latest[name] = check
    for check in latest.values():
        try:
            value = parse(check, epoch, now, max_age)
            if matches_run(value, run):
                return value
        except (ValueError, KeyError, TypeError):
            continue
    raise ValueError("No App-certified execution")


def executed(value, suite, fingerprint=None):
    entry = value.get("suites", {}).get(suite, {})
    return (entry.get("executed") is True
            and HASH.fullmatch(entry.get("fingerprint", "")) is not None
            and (fingerprint is None or entry.get("fingerprint") == fingerprint))
