"""Record/attest the successful VPS application revision without exposing configuration."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from ci_policy import classify, commit, git

ROLES = ("api", "web", "backup", "db")
MARKER = ".deployed-application.json"


def images(root):
    result = {}
    for role in ROLES:
        container = subprocess.check_output(["sh", "scripts/compose-vps.sh", "ps", "-q", role], cwd=root, stderr=subprocess.DEVNULL).decode().strip()
        if not re.fullmatch(r"[0-9a-f]{12,64}", container):
            raise ValueError("Missing or ambiguous runtime service")
        data = json.loads(subprocess.check_output(["docker", "inspect", container], cwd=root, stderr=subprocess.DEVNULL))[0]
        if not data["State"]["Running"] or not re.fullmatch(r"sha256:[0-9a-f]{64}", data["Image"]):
            raise ValueError("Unverified runtime service")
        result[role] = data["Image"]
    return result


def attested(root, state, current_images):
    if not isinstance(state, dict):
        raise ValueError("Invalid runtime marker")
    sha = commit(root, state.get("sha"))
    if state.get("version") != 1 or set(state.get("images", {})) != set(ROLES) or state["images"] != current_images:
        raise ValueError("Runtime images differ from the successful deployment")
    if git(root, "status", "--porcelain", "--untracked-files=no").strip():
        raise ValueError("Tracked runtime changes")
    head = git(root, "rev-parse", "HEAD").decode().strip()
    if classify(root, sha, head, allow_empty=True)["effective_tier"] != "metadata":
        raise ValueError("Unrecorded runtime source changes")
    return sha


def read(root):
    marker = Path(root) / MARKER
    if marker.is_symlink():
        raise ValueError("Redirected runtime marker")
    state = json.loads(marker.read_text(encoding="utf-8"))
    return attested(root, state, images(root))


def write(root):
    root = Path(root)
    marker = root / MARKER
    if marker.is_symlink():
        raise ValueError("Redirected runtime marker")
    sha = git(root, "rev-parse", "HEAD").decode().strip()
    state = {"version": 1, "sha": sha, "images": images(root)}
    attested(root, state, state["images"])
    fd, temporary = tempfile.mkstemp(prefix=".deployment-", dir=root)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as file:
            json.dump(state, file)
            file.write("\n")
        os.chmod(temporary, 0o600)
        os.replace(temporary, marker)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("operation", choices=("read", "write"))
    parser.add_argument("--root", default=".")
    args = parser.parse_args()
    if args.operation == "write":
        write(args.root)
        print("Successful application deployment recorded")
    else:
        try:
            print("DEPLOYED_APPLICATION_SHA=" + read(args.root))
        except (ValueError, TypeError, KeyError, OSError, subprocess.SubprocessError):
            print("DEPLOYED_APPLICATION_SHA=unknown")
