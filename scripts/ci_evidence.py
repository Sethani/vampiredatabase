"""Conservative, non-transitive reuse of same-repository CI suite evidence."""
import argparse
import concurrent.futures
import datetime as dt
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import time
import urllib.request
import urllib.parse
import zipfile

import ci_proof

VERSION = 2
MAX_AGE = dt.timedelta(hours=6)
DEADLINE = float("inf")
BRANCHES = {"dev-ben", "dev-jen", "testing"}
SUITES = {
    "snapshot": "Snapshot browser reproduction (synthetic only)",
    "database-access": "PostgreSQL administration and audit checks",
    "browser": "Synthetic Chromium smoke tests",
    "java": "Java build and tests",
    "docker": "Compose validation and image builds",
}
# Mutable registry references actually used by the current suites. Changes to CI,
# this inventory or its consumers require fresh CI, never inherited evidence.
IMAGES = ["postgres:17-alpine", "postgres:18-alpine", "nginx:1.27-alpine",
          "nginx:1.31-alpine", "maven:3.9.11-eclipse-temurin-25",
          "eclipse-temurin:25-jre", "python:3.13-alpine", "testcontainers/ryuk:0.12.0", "alpine:3.17"]
PINNED = [
    "postgres:17-alpine@sha256:6f30057d31f5861b66f3545d4821f987aacf1dd920765f0acadea0c58ff975b1",
    "postgres:18-alpine@sha256:4239b4eefbca93fc6c8acc998198c6fdccfdf74d1c05f4aebf882998bdc01411",
    "nginx:1.31-alpine@sha256:7fc0fb4af7bf006aeb31aea88069976060f8f0a0a86b667126742cc17f4e31ae",
    "cloudflare/cloudflared:2026.12.0@sha256:cfe98613e211b393c5dd7dfd7adc4d302a16d87d7601b5f193edf343cc1e0254",
]


def remaining():
    seconds = min(120, DEADLINE - time.monotonic())
    if seconds <= 0:
        raise TimeoutError("evidence verification budget exhausted")
    return seconds


def command(*args):
    return subprocess.check_output(args, stderr=subprocess.STDOUT, timeout=remaining()).decode("utf-8").strip()


def api(path):
    return json.loads(command("gh", "api", "repos/" + os.environ["GITHUB_REPOSITORY"] + "/" + path))


def digest(value):
    return hashlib.sha256(json.dumps(value, sort_keys=True, separators=(",", ":")).encode()).hexdigest()


def stamp(value):
    return dt.datetime.fromisoformat(value.replace("Z", "+00:00"))


def eligible(event_name, event, base, head, repo="."):
    if event_name not in ("push", "pull_request"):
        return False
    if event_name == "pull_request" and event["pull_request"]["head"]["repo"]["full_name"] != os.environ["GITHUB_REPOSITORY"]:
        return False
    if not base or base == "0" * 40:
        return False
    # Reuse requires independent App certification below, including approved policy identity.
    # A policy change can reuse an identical certified execution; it cannot certify itself.
    return True


def resolve_image(image):
    resolved = command("docker", "buildx", "imagetools", "inspect", image, "--format", "{{.Manifest.Digest}}")
    if not re.fullmatch("sha256:[0-9a-f]{64}", resolved):
        raise ValueError("unresolved image")
    local = subprocess.run(["docker", "image", "inspect", image, "--format", "{{json .RepoDigests}}"],
                           capture_output=True, text=True, timeout=min(30, remaining()))
    if local.returncode == 0 and not any(d.endswith("@" + resolved) for d in json.loads(local.stdout) or []):
        raise ValueError("local tag differs from registry resolution")
    return image, resolved


def fingerprint(suite):
    if not os.environ.get("ImageVersion") or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted":
        raise ValueError("unidentified runner image")
    if command("git", "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("tracked execution inputs are dirty")
    # Auxiliary image defaults belong to this reviewed Testcontainers version.
    # A dependency upgrade must review this inventory before borrowing evidence.
    if "<testcontainers.version>1.21.4</testcontainers.version>" not in Path("pom.xml").read_text():
        raise ValueError("unaudited Testcontainers image defaults")
    values = {"image": os.environ["ImageVersion"], "os": os.environ.get("ImageOS"), "suite": suite,
              "tools": [command(*c) for c in [("node", "--version"), ("java", "-version"),
                        ("python3", "--version"), ("mvn", "--version"),
                        ("docker", "version", "--format", "{{.Client.Version}} {{.Server.Version}} {{.Server.Os}} {{.Server.Arch}} {{.Server.KernelVersion}}"),
                        ("docker", "compose", "version")]],
              "packages": command("dpkg-query", "-W", "-f=${Package}=${Version}\n"),
              "images": {}, "apt": {}}
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        values["images"] = dict(executor.map(resolve_image, IMAGES + PINNED))
    for path in sorted(Path("/var/lib/apt/lists").glob("*")):
        if path.is_file() and path.name != "lock":
            values["apt"][path.name] = hashlib.sha256(path.read_bytes()).hexdigest()
    if suite in ("snapshot", "browser"):
        files = sorted(Path.home().glob(".cache/ms-playwright/**/chrome"))
        if not files:
            raise ValueError("browser executable missing")
        values["chromium"] = [hashlib.sha256(p.read_bytes()).hexdigest() for p in files]
    return digest(values)


def verified(record, run, artifact, jobs, expected, now):
    """All provenance/coverage comes from GitHub, never just artifact assertions."""
    suite = expected["suite"]
    if run.get("status") != "completed" or run.get("conclusion") != "success":
        return False
    if run.get("path") != ".github/workflows/ci.yml" or run.get("run_attempt") != 1:
        return False
    try:
        certified = ci_proof.certified(api, run, expected["epoch"], now)
    except (ValueError, KeyError, TypeError, OSError, subprocess.SubprocessError):
        return False
    if certified["tree"] != expected["tree"] or not ci_proof.executed(certified, suite, expected["fingerprint"]):
        return False
    age = now - stamp(run["created_at"])
    if not dt.timedelta(0) <= age <= MAX_AGE:
        return False
    if artifact.get("expired") or artifact.get("name") != f"ci-evidence-{suite}-1":
        return False
    if artifact.get("workflow_run", {}).get("id") != run["id"]:
        return False
    if any(record.get(k) != expected[k] for k in ("version", "epoch", "suite", "tree", "fingerprint")):
        return False
    if record.get("run_id") != run["id"] or record.get("sha") != certified["checkout_sha"] or record.get("executed") is not True:
        return False
    matching = [j for j in jobs if j["name"] == SUITES[suite]]
    if len(matching) != 1 or matching[0].get("conclusion") != "success":
        return False
    steps = {s["name"]: s.get("conclusion") for s in matching[0]["steps"]}
    return all(steps.get(n) == "success" for n in ("Prepare execution inputs", "Execute suite", "Record executed evidence", "Publish executed evidence"))


def read_record(artifact, member="evidence.json"):
    if artifact.get("size_in_bytes", 1_000_001) > 1_000_000:
        raise ValueError("oversized evidence")
    raw = download(artifact["id"])
    if "sha256:" + hashlib.sha256(raw).hexdigest() != artifact.get("digest"):
        raise ValueError("artifact digest mismatch")
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        if archive.namelist() != [member] or archive.getinfo(member).file_size > 16000:
            raise ValueError("unexpected evidence archive")
        return json.loads(archive.read(member))


class SafeRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, message, headers, new_url):
        if urllib.parse.urlsplit(new_url).scheme != "https":
            raise ValueError("insecure artifact redirect")
        result = super().redirect_request(request, fp, code, message, headers, new_url)
        # GitHub redirects the archive to signed storage; never forward its token.
        result.remove_header("Authorization")
        return result


def download(artifact_id):
    url = f"https://api.github.com/repos/{os.environ['GITHUB_REPOSITORY']}/actions/artifacts/{int(artifact_id)}/zip"
    request = urllib.request.Request(url, headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"],
                                                 "User-Agent": "vampiredatabase-ci-evidence"})
    with urllib.request.build_opener(SafeRedirect()).open(request, timeout=min(60, remaining())) as response:
        raw = response.read(1_000_001)
    if len(raw) > 1_000_000:
        raise ValueError("oversized archive response")
    return raw


def lookup(expected):
    now = dt.datetime.now(dt.timezone.utc)
    # Bounded lookup; missed/parallel evidence costs execution, never correctness.
    runs = api("actions/workflows/ci.yml/runs?status=success&per_page=20")["workflow_runs"]
    for run in runs:
        if run["id"] == int(os.environ["GITHUB_RUN_ID"]) or run.get("run_attempt") != 1:
            continue
        if now - stamp(run["created_at"]) > MAX_AGE:
            continue
        try:
            proof = ci_proof.certified(api, run, expected["epoch"], now)
        except (ValueError, KeyError, TypeError, OSError, subprocess.SubprocessError):
            continue
        if proof["tree"] != expected["tree"] or not ci_proof.executed(proof, expected["suite"], expected["fingerprint"]):
            continue
        artifacts = api(f"actions/runs/{run['id']}/artifacts?per_page=100")["artifacts"]
        matches = [a for a in artifacts if a["name"] == f"ci-evidence-{expected['suite']}-1"]
        if len(matches) != 1:
            continue
        artifact = matches[0]
        record = read_record(artifact)
        jobs = api(f"actions/runs/{run['id']}/attempts/1/jobs?per_page=100")["jobs"]
        if verified(record, run, artifact, jobs, expected, now):
            folder = Path(os.environ["RUNNER_TEMP"]) / ("ci-evidence-" + expected["suite"])
            folder.mkdir(exist_ok=True)
            (folder / "reuse.json").write_text(json.dumps({**expected, "source_run_id": run["id"]}), encoding="utf-8")
            return run["html_url"]
    return None


def main():
    global DEADLINE
    DEADLINE = time.monotonic() + 120
    parser = argparse.ArgumentParser()
    parser.add_argument("operation", choices=("lookup", "prepare", "record"))
    parser.add_argument("--suite", required=True, choices=SUITES)
    args = parser.parse_args()
    folder = Path(os.environ["RUNNER_TEMP"]) / ("ci-evidence-" + args.suite)
    folder.mkdir(exist_ok=True)
    pending = folder / "pending.json"
    evidence = folder / "evidence.json"
    reuse = None
    state = {}
    reason = "no equivalent successful execution"
    try:
        if args.operation == "record":
            state = json.loads(pending.read_text())
            if command("git", "rev-parse", "HEAD^{tree}") != state["tree"]:
                raise ValueError("candidate changed during suite")
            if fingerprint(args.suite) != state["fingerprint"]:
                raise ValueError("execution inputs changed during suite")
            state.update(executed=True)
            evidence.write_text(json.dumps(state), encoding="utf-8")
            return
        pending.unlink(missing_ok=True)
        event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())
        name = os.environ["GITHUB_EVENT_NAME"]
        base = event.get("pull_request", {}).get("base", {}).get("sha") if name == "pull_request" else event.get("before")
        sha = command("git", "rev-parse", "HEAD")
        state["tree"] = command("git", "rev-parse", "HEAD^{tree}")
        if args.operation == "lookup" and not eligible(name, event, base, sha):
            reason = "manual, external or unavailable base: execute fresh"
            raise ValueError("fresh execution required")
        state = {"version": VERSION, "suite": args.suite, "tree": command("git", "rev-parse", "HEAD^{tree}"),
                 "epoch": ci_proof.config()["evidence_epoch"],
                 "sha": sha, "run_id": int(os.environ["GITHUB_RUN_ID"]), "fingerprint": fingerprint(args.suite)}
        pending.write_text(json.dumps(state), encoding="utf-8")
        if args.operation == "prepare":
            return
        reuse = lookup(state)
    except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError, zipfile.BadZipFile):
        # Never publish partial evidence or turn a lookup failure into a skip.
        if args.operation == "record":
            print("Evidence unavailable; suite result is retained, no reusable evidence published")
            return
        if reason == "no equivalent successful execution":
            reason = "unavailable or unverified inputs/evidence; execute fresh"
    tree = state.get("tree", "unavailable")
    message = f"{args.suite}, tested tree `{tree}`: " + (f"reused executed suite from {reuse}" if reuse else reason)
    print(message)
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
        summary.write(message + "\n\n")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write("reuse=" + ("true" if reuse else "false") + "\n")


if __name__ == "__main__":
    main()
