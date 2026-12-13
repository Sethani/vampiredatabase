"""Resolve branch-context releases from provider metadata, never PR-supplied files."""
import json
import os
from pathlib import Path
import re
import subprocess

from ci_policy import git


def api(path):
    result = subprocess.run(["gh", "api", path], capture_output=True, text=True, timeout=60)
    if result.returncode:
        raise ValueError("Release metadata unavailable; credentials remain inaccessible")
    return json.loads(result.stdout)


def resolve(event, repository, sha, parents, fetch):
    if (event.get("ref") != "refs/heads/production" or event.get("deleted")
            or event.get("forced") or event.get("after") != sha
            or not re.fullmatch(r"[0-9a-f]{40}", sha)
            or event.get("repository", {}).get("full_name") != repository):
        raise ValueError("Unexpected Production branch event")
    prefix = f"repos/{repository}/"
    current = fetch(prefix + "git/ref/heads/production")
    if current.get("object", {}).get("sha") != sha:
        raise ValueError("Superseded Production release")
    associated = fetch(prefix + f"commits/{sha}/pulls?per_page=100")
    if not isinstance(associated, list) or len(associated) >= 100:
        raise ValueError("Release PR association is ambiguous or incomplete")
    matches = []
    for candidate in associated:
        if candidate.get("merge_commit_sha") != sha:
            continue
        pr = fetch(prefix + f"pulls/{int(candidate['number'])}")
        if (pr.get("merged") is True and pr.get("state") == "closed"
                and pr.get("merge_commit_sha") == sha
                and pr.get("base", {}).get("ref") == "production"
                and pr.get("base", {}).get("repo", {}).get("full_name") == repository
                and pr.get("head", {}).get("repo", {}).get("full_name") == repository):
            matches.append(pr)
    if len(matches) != 1:
        raise ValueError("Require one exact merged same-repository Production PR")
    pr = matches[0]
    if parents != [pr["base"]["sha"], pr["head"]["sha"]]:
        raise ValueError("Release merge parents differ from the approved PR")
    return {"pull_request": pr}


def load():
    event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))
    kind = os.environ["GITHUB_EVENT_NAME"]
    if kind == "workflow_dispatch":
        return event
    if kind != "push" or os.environ.get("GITHUB_REF") != "refs/heads/production":
        raise ValueError("Automatic release requires the Production branch context")
    sha = git(".", "rev-parse", "HEAD").decode().strip()
    if sha != os.environ.get("GITHUB_SHA"):
        raise ValueError("Checkout differs from the triggered Production revision")
    parents = git(".", "show", "-s", "--format=%P", sha).decode().split()
    return resolve(event, os.environ["GITHUB_REPOSITORY"], sha, parents, api)
