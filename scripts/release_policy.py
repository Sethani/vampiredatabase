"""Post-merge release routing. Only reviewed production code runs this with runtime evidence."""
import json
import os
from pathlib import Path
from ci_policy import release_decision
from validate_metadata import validate_tree


def decide(repo, event_name, event, repository, deployed=None):
    if event_name == "workflow_dispatch":
        return release_decision(repo, None, None, None, manual=True)
    pr = event.get("pull_request", {})
    same = pr.get("merged") is True and pr.get("base", {}).get("ref") == "production" and pr.get("head", {}).get("repo", {}).get("full_name") == repository
    base = pr.get("base", {}).get("sha")
    target = pr.get("merge_commit_sha")
    result = release_decision(repo, base, target, deployed, same_repo=same, testing=pr.get("head", {}).get("ref") == "testing")
    if result["allowed"] and not result["runtime_required"]:
        validate_tree(repo, target)
    return result


if __name__ == "__main__":
    event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))
    result = decide(".", os.environ["GITHUB_EVENT_NAME"], event, os.environ["GITHUB_REPOSITORY"], os.environ.get("DEPLOYED_APPLICATION_SHA"))
    print(json.dumps(result))
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as file:
        file.write("runtime_required=" + str(result["runtime_required"]).lower() + "\n")
    if not result["allowed"]:
        raise SystemExit("Release route refused; use testing for application changes")
