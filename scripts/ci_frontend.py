"""Frontend CI image supply and trusted-source compatibility verification (#81)."""
import argparse
import base64
import datetime as dt
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.request
import zipfile

import ci_evidence as evidence
import ci_proof
from ci_policy import git, commit, event_result, path_tier

IMAGE = re.compile(r"sha256:[0-9a-f]{64}")
MAX_ARCHIVE = 600_000_000
MAX_AGE = dt.timedelta(hours=24)
MAX_EXPANDED = 2_000_000_000
ARTIFACT = "ci-backend-2"


def sha256(path):
    result = hashlib.sha256()
    with open(path, "rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def ensure_commit(repo, sha):
    if not ci_proof.SHA.fullmatch(sha or ""):
        raise ValueError("Invalid backend source commit")
    existing = subprocess.run(["git", "-C", str(repo), "cat-file", "-e", sha + "^{commit}"], capture_output=True)
    if existing.returncode == 0:
        return
    origin = git(repo, "remote", "get-url", "origin").decode().strip().removesuffix(".git")
    if origin != "https://github.com/" + os.environ["GITHUB_REPOSITORY"]:
        raise ValueError("Unexpected source repository")
    header = "AUTHORIZATION: basic " + base64.b64encode(("x-access-token:" + os.environ["GH_TOKEN"]).encode()).decode()
    result = subprocess.run(["git", "-C", str(repo), "fetch", "--no-tags", "--no-recurse-submodules", "origin", sha],
                            capture_output=True, timeout=60, env=dict(os.environ, GIT_CONFIG_COUNT="2",
                            GIT_CONFIG_KEY_0="http.https://github.com/.extraheader", GIT_CONFIG_VALUE_0=header,
                            GIT_CONFIG_KEY_1="core.hooksPath", GIT_CONFIG_VALUE_1="/dev/null", GIT_TERMINAL_PROMPT="0"))
    if result.returncode:
        raise ValueError("App-certified source object unavailable")


def backend_key(repo, sha):
    commit(repo, sha)
    entries = []
    # Exact modes/blob identities for every non-website/non-metadata input.
    # This includes API/schema, dependencies, Docker/build files, tests and policy.
    for entry in git(repo, "ls-tree", "-r", "-z", sha).split(b"\0"):
        if not entry:
            continue
        header, name = entry.split(b"\t", 1)
        path = name.decode("utf-8", errors="strict")
        mode, kind, oid = header.decode("ascii").split()
        if path_tier(path) in ("frontend", "metadata"):
            if mode != "100644" or kind != "blob":
                raise ValueError("unsupported website/metadata mode")
            continue
        if kind != "blob" or mode not in ("100644", "100755"):
            raise ValueError("unsupported backend input")
        entries.append((path, mode, oid))
    return evidence.digest(entries)


def trusted_full_run(run, jobs, now):
    if any(run.get(k) != v for k, v in {"status": "completed", "conclusion": "success",
                                       "path": ".github/workflows/ci.yml", "run_attempt": 1}.items()):
        return False
    try:
        proof = ci_proof.certified(evidence.api, run, ci_proof.config()["evidence_epoch"], now, MAX_AGE)
    except (ValueError, KeyError, TypeError, OSError, subprocess.SubprocessError):
        return False
    if not all(ci_proof.executed(proof, suite) for suite in evidence.SUITES):
        return False
    if not dt.timedelta(0) <= now - evidence.stamp(run["created_at"]) <= MAX_AGE:
        return False
    required = set(evidence.SUITES.values()) | {"Classify complete change set", "Policy and metadata validation"}
    by_name = {job["name"]: job for job in jobs}
    if len(by_name) != len(jobs) or not required.issubset(by_name):
        return False
    if any(by_name[name].get("conclusion") != "success" for name in required):
        return False
    for name in evidence.SUITES.values():
        steps = {step["name"]: step.get("conclusion") for step in by_name[name]["steps"]}
        if steps.get("Execute suite") != "success":
            return False
    steps = {s["name"]: s.get("conclusion") for s in by_name[evidence.SUITES["browser"]]["steps"]}
    return all(steps.get(name) == "success" for name in ("Export backend image", "Publish backend image"))


def validate_manifest(repo, manifest, run, artifact, candidate):
    if artifact.get("name") != ARTIFACT or artifact.get("expired") or artifact.get("workflow_run", {}).get("id") != run["id"]:
        raise ValueError("untrusted artifact identity")
    proof = ci_proof.certified(evidence.api, run, ci_proof.config()["evidence_epoch"], dt.datetime.now(dt.timezone.utc), MAX_AGE)
    source = proof["checkout_sha"]
    ensure_commit(repo, source)
    if manifest.get("epoch") != ci_proof.config()["evidence_epoch"]:
        raise ValueError("Backend image belongs to another evidence epoch")
    if manifest.get("version") != 2 or manifest.get("source") != source or manifest.get("run_id") != run["id"]:
        raise ValueError("source identity mismatch")
    if manifest.get("tree") != git(repo, "rev-parse", source + "^{tree}").decode().strip():
        raise ValueError("source tree mismatch")
    key = backend_key(repo, candidate)
    if backend_key(repo, source) != key or manifest.get("backend_key") != key:
        raise ValueError("API/schema/build inputs incompatible")
    if not IMAGE.fullmatch(manifest.get("image", "")) or not re.fullmatch("[0-9a-f]{64}", manifest.get("archive_sha256", "")):
        raise ValueError("invalid image/archive digest")


def download_archive(artifact, target):
    if not 0 < artifact.get("size_in_bytes", 0) <= MAX_ARCHIVE:
        raise ValueError("unsupported artifact size")
    url = f"https://api.github.com/repos/{os.environ['GITHUB_REPOSITORY']}/actions/artifacts/{int(artifact['id'])}/zip"
    request = urllib.request.Request(url, headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"],
                                                 "User-Agent": "vampiredatabase-ci-backend"})
    size = 0
    with urllib.request.build_opener(evidence.SafeRedirect()).open(request, timeout=60) as response, open(target, "wb") as stream:
        while chunk := response.read(1024 * 1024):
            evidence.remaining()
            size += len(chunk)
            if size > MAX_ARCHIVE:
                raise ValueError("oversized backend archive")
            stream.write(chunk)
    if "sha256:" + sha256(target) != artifact.get("digest"):
        raise ValueError("GitHub artifact digest mismatch")


def load_archive(repo, artifact, run, candidate, directory):
    archive = directory / "artifact.zip"
    download_archive(artifact, archive)
    with zipfile.ZipFile(archive) as source:
        if sorted(source.namelist()) != ["backend.tar.gz", "manifest.json"]:
            raise ValueError("unexpected archive members")
        if source.getinfo("manifest.json").file_size > 16000 or source.getinfo("backend.tar.gz").file_size > MAX_ARCHIVE:
            raise ValueError("oversized archive member")
        manifest = json.loads(source.read("manifest.json"))
        validate_manifest(repo, manifest, run, artifact, candidate)
        image = directory / "backend.tar.gz"
        with source.open("backend.tar.gz") as src, open(image, "wb") as dest:
            shutil.copyfileobj(src, dest, length=1024 * 1024)
    if sha256(image) != manifest["archive_sha256"]:
        raise ValueError("backend image archive digest mismatch")
    # Bound expanded data before Docker reads it, including compressed bombs.
    expanded = 0
    with gzip.open(image, "rb") as stream:
        while chunk := stream.read(1024 * 1024):
            evidence.remaining()
            expanded += len(chunk)
            if expanded > MAX_EXPANDED:
                raise ValueError("expanded image exceeds limit")
    # Inspect all saved layers, not just the merged runtime filesystem.
    subprocess.run([sys.executable, str(Path(__file__).with_name("check-distribution.py")), str(image)], check=True)
    evidence.command("docker", "load", "--input", str(image))
    actual = evidence.command("docker", "image", "inspect", manifest["image"], "--format", "{{.Id}}")
    if actual != manifest["image"]:
        raise ValueError("loaded image digest mismatch")
    platform = evidence.command("docker", "image", "inspect", actual, "--format", "{{.Os}}/{{.Architecture}}")
    if platform != "linux/amd64":
        raise ValueError("unsupported backend image platform")
    return manifest


def select(repo, event_name, event):
    if event_name not in ("push", "pull_request") or event_result(repo, event_name, event)["tier"] != "frontend":
        raise ValueError("not a verified website-only change")
    if event_name == "pull_request" and event["pull_request"]["head"]["repo"]["full_name"] != os.environ["GITHUB_REPOSITORY"]:
        raise ValueError("external candidate")
    candidate = git(repo, "rev-parse", "HEAD").decode().strip()
    key = backend_key(repo, candidate)
    now = dt.datetime.now(dt.timezone.utc)
    runs = evidence.api("actions/workflows/ci.yml/runs?status=success&per_page=20")["workflow_runs"]
    for run in runs:
        if run["id"] == int(os.environ["GITHUB_RUN_ID"]):
            continue
        try:
            proof = ci_proof.certified(evidence.api, run, ci_proof.config()["evidence_epoch"], now, MAX_AGE)
            ensure_commit(repo, proof["checkout_sha"])
        except (ValueError, KeyError, TypeError, OSError, subprocess.SubprocessError):
            continue
        if backend_key(repo, proof["checkout_sha"]) != key:
            continue
        jobs = evidence.api(f"actions/runs/{run['id']}/attempts/1/jobs?per_page=100")["jobs"]
        if not trusted_full_run(run, jobs, now):
            continue
        artifacts = evidence.api(f"actions/runs/{run['id']}/artifacts?per_page=100")["artifacts"]
        matches = [a for a in artifacts if a["name"] == ARTIFACT]
        if len(matches) != 1:
            continue
        with tempfile.TemporaryDirectory(prefix="ci-backend-", dir=os.environ["RUNNER_TEMP"]) as temporary:
            manifest = load_archive(repo, matches[0], run, candidate, Path(temporary))
        return manifest, run["html_url"]
    raise ValueError("no available compatible full-CI backend image")


def export(repo, target):
    target.mkdir(parents=True, exist_ok=True)
    if evidence.command("git", "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("dirty image source")
    sha = git(repo, "rev-parse", "HEAD").decode().strip()
    tested = (Path(os.environ["RUNNER_TEMP"]) / "ci-tested-backend-id").read_text().strip()
    if not IMAGE.fullmatch(tested):
        raise ValueError("missing functional-test image identity")
    image = evidence.command("docker", "image", "inspect", tested, "--format", "{{.Id}}")
    if not IMAGE.fullmatch(image):
        raise ValueError("invalid image identity")
    raw = target / "backend.tar"
    evidence.command("docker", "image", "save", "--output", str(raw), image)
    packed = target / "backend.tar.gz"
    with open(raw, "rb") as src, gzip.GzipFile(filename=str(packed), mode="wb", compresslevel=6, mtime=0) as dest:
        shutil.copyfileobj(src, dest, length=1024 * 1024)
    subprocess.run([sys.executable, str(Path(__file__).with_name("check-distribution.py")), str(packed)], check=True)
    raw.unlink()
    manifest = {"version": 2, "epoch": ci_proof.config()["evidence_epoch"], "source": sha, "tree": git(repo, "rev-parse", "HEAD^{tree}").decode().strip(),
                "run_id": int(os.environ["GITHUB_RUN_ID"]), "backend_key": backend_key(repo, sha),
                "image": image, "archive_sha256": sha256(packed)}
    (target / "manifest.json").write_text(json.dumps(manifest), encoding="utf-8")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("operation", choices=("select", "export"))
    parser.add_argument("--repo", default=".")
    args = parser.parse_args()
    evidence.DEADLINE = time.monotonic() + 300
    if args.operation == "export":
        export(args.repo, Path(os.environ["RUNNER_TEMP"]) / "ci-backend")
        return
    selected = None
    reason = "unavailable/unverified backend image: full CI required"
    try:
        event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())
        selected, source = select(args.repo, os.environ["GITHUB_EVENT_NAME"], event)
        reason = f"Verified backend `{selected['image']}` from {source}; source `{selected['source']}`, backend inputs `{selected['backend_key']}`"
    except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError, zipfile.BadZipFile):
        pass
    print(reason)
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
        summary.write(reason + "\n\n")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write("ready=" + ("true" if selected else "false") + "\n")
        if selected:
            output.write("image=" + selected["image"] + "\n")


if __name__ == "__main__":
    main()
