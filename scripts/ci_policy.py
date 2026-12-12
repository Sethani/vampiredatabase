"""Conservative full-diff policy. Stdlib only; safe to execute from a trusted base revision."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess

SHA = re.compile(r"[0-9a-f]{40}")
METADATA = re.compile(r"(?:README[.]md|docs/(?:[^/]+/)*[^/]+[.]md|[.]github/ISSUE_TEMPLATE/[^/]+[.]yml|[.]github/PULL_REQUEST_TEMPLATE[.]md)")
FRONTEND = re.compile(r"frontend/(?:[^/]+/)*[^/]+[.](?:html|css|js|mjs|png|jpg|jpeg|gif|svg|ico|webp|woff|woff2|ttf|webmanifest|json|map)")


def git(repo, *args):
    return subprocess.check_output(["git", "-c", "core.quotepath=false", *args], cwd=repo, stderr=subprocess.DEVNULL)


def commit(repo, sha):
    if not isinstance(sha, str) or not SHA.fullmatch(sha):
        raise ValueError("Missing or invalid commit")
    if git(repo, "cat-file", "-t", sha).strip() != b"commit":
        raise ValueError("Expected commit object")
    return sha


def path_tier(path):
    if not path or any(ord(c) < 32 for c in path) or path.startswith("/") or "\\" in path or any(p in ("", ".", "..") for p in path.split("/")):
        return "full"
    if METADATA.fullmatch(path):
        return "metadata"
    if FRONTEND.fullmatch(path):
        return "frontend"
    return "full"


def parse_diff(raw):
    chunks = raw.split(b"\0")
    entries = []
    i = 0
    while i < len(chunks) - 1:
        header = chunks[i].decode("ascii")
        i += 1
        parts = header.split()
        if len(parts) != 5 or not parts[0].startswith(":"):
            raise ValueError("Invalid raw diff")
        old_mode, new_mode = parts[0][1:], parts[1]
        status = parts[4]
        if not re.fullmatch(r"(?:[AMD]|R[0-9]{1,3})", status):
            raise ValueError("Unsupported diff status")
        first = chunks[i].decode("utf-8", errors="strict")
        i += 1
        second = first
        if status.startswith("R"):
            second = chunks[i].decode("utf-8", errors="strict")
            i += 1
        if old_mode not in ("000000", "100644") or new_mode not in ("000000", "100644"):
            raise ValueError("Unexpected file mode or type")
        expected = ("000000", "100644") if status == "A" else ("100644", "000000") if status == "D" else ("100644", "100644")
        if (old_mode, new_mode) != expected:
            raise ValueError("Inconsistent file status/mode")
        entries.append((first, second))
    if i != len(chunks) - 1 or chunks[-1] != b"":
        raise ValueError("Incomplete raw diff")
    return entries


def classify(repo, base, head, pull_request=False, allow_empty=False):
    try:
        commit(repo, base)
        commit(repo, head)
        if pull_request:
            base = git(repo, "merge-base", base, head).decode().strip()
        raw = git(repo, "diff", "--raw", "--no-abbrev", "-z", "--no-ext-diff", "--no-textconv", "--find-renames", base, head, "--")
        if len(raw) > 16_000_000:
            raise ValueError("Diff exceeds inspection limit")
        entries = parse_diff(raw) if raw else []
        if not entries and not allow_empty:
            raise ValueError("No changed files to classify")
        tiers = {path_tier(path) for pair in entries for path in pair}
        tier = "full" if "full" in tiers else "frontend" if "frontend" in tiers else "metadata"
        return {"tier": tier, "effective_tier": "metadata" if tier == "metadata" else "full", "reason": "complete verified diff", "files": len(entries)}
    except (ValueError, UnicodeError, IndexError, subprocess.SubprocessError, OSError):
        return {"tier": "full", "effective_tier": "full", "reason": "unavailable, ambiguous or unsupported diff", "files": None}


def event_result(repo, event_name, event):
    if event_name == "pull_request":
        pr = event.get("pull_request", {})
        return classify(repo, pr.get("base", {}).get("sha"), pr.get("head", {}).get("sha"), pull_request=True)
    if event_name == "push":
        return classify(repo, event.get("before"), event.get("after"))
    return {"tier": "full", "effective_tier": "full", "reason": "manual or unsupported event", "files": None}


def release_decision(repo, base, head, deployed, same_repo=True, testing=False, manual=False):
    if manual:
        return {"runtime_required": True, "allowed": True, "reason": "explicit manual operation"}
    if not same_repo:
        return {"runtime_required": False, "allowed": False, "reason": "external release source refused"}
    if not testing:
        eligible = classify(repo, base, head, pull_request=True)["effective_tier"] == "metadata"
        return {"runtime_required": False, "allowed": eligible, "reason": "metadata direct route" if eligible else "application releases require testing"}
    # The PR delta alone cannot identify pending runtime changes.
    if deployed and classify(repo, deployed, head, allow_empty=True)["effective_tier"] == "metadata":
        return {"runtime_required": False, "allowed": True, "reason": "verified deployed runtime differs only by metadata"}
    return {"runtime_required": True, "allowed": True, "reason": "runtime difference or unverified deployment state"}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", default=".")
    parser.add_argument("--event", default=os.environ.get("GITHUB_EVENT_NAME", "workflow_dispatch"))
    parser.add_argument("--event-file", default=os.environ.get("GITHUB_EVENT_PATH"))
    args = parser.parse_args()
    try:
        event = json.loads(Path(args.event_file).read_text(encoding="utf-8")) if args.event_file else {}
        result = event_result(args.repo, args.event, event)
    except (OSError, ValueError, TypeError, AttributeError):
        result = event_result(args.repo, "unknown", {})
    print(json.dumps(result))
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as file:
            file.write(f"tier={result['tier']}\neffective_tier={result['effective_tier']}\n")


if __name__ == "__main__":
    main()
