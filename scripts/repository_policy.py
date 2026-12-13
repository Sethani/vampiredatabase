"""Pure, fail-closed repository acceptance policy. Candidate Git objects are data only."""
import hashlib
import fnmatch
import json
import re
from ci_policy import git, classify, path_tier
from ci_proof import SHA

SUITES = {
    "snapshot": "Snapshot browser reproduction (synthetic only)",
    "database-access": "PostgreSQL administration and audit checks",
    "browser": "Synthetic Chromium smoke tests",
    "java": "Java build and tests",
    "docker": "Compose validation and image builds",
}
LIGHT = ("Classify complete change set", "Policy and metadata validation")
APPROVAL_MARKER = "VD-OWNER-APPROVAL-1\n"
# Changes to executable CI/build inputs require explicit policy approval, not ordinary app approval.
POLICY_INPUTS = (".github/", "scripts/", "docker/", "pom.xml", "package.json", "package-lock.json", ".mvn/", "mvnw", "mvnw.cmd", ".dockerignore", "AGENTS.md", ".gitattributes", "docker-compose*.yml", "playwright*.config.*", "browser/", "snapshot-browser/", "src/test/")


def policy_digest(repo, sha):
    entries = []
    for entry in git(repo, "ls-tree", "-r", "-z", sha).split(b"\0"):
        if not entry:
            continue
        header, name = entry.split(b"\t", 1)
        path = name.decode("utf-8")
        if path_tier(path) != "metadata" and any(fnmatch.fnmatchcase(path, p) or (p.endswith("/") and path.startswith(p)) for p in POLICY_INPUTS):
            entries.append((header.decode("ascii"), path))
    return hashlib.sha256(json.dumps(entries, separators=(",", ":")).encode()).hexdigest()


def candidate(repo, pr, merge_sha, default_sha, repository):
    if pr.get("state") != "open" or pr.get("draft"):
        raise ValueError("Pull request must be open and ready for review")
    base, head = pr["base"]["sha"], pr["head"]["sha"]
    if not all(SHA.fullmatch(x or "") for x in (base, head, merge_sha, default_sha)):
        raise ValueError("Invalid candidate identity")
    if pr["base"]["ref"] not in ("testing", "production"):
        raise ValueError("Unexpected integration target")
    if pr["base"]["repo"]["full_name"] != repository:
        raise ValueError("Unexpected base repository")
    parents = git(repo, "show", "-s", "--format=%P", merge_sha).decode().split()
    if parents != [base, head]:
        raise ValueError("Merge candidate is stale or does not match the current base/head")
    tier = classify(repo, base, merge_sha)["tier"]
    policy = policy_digest(repo, merge_sha)
    changed = policy != policy_digest(repo, default_sha)
    if pr["base"]["ref"] == "production" and pr["head"]["repo"]["full_name"] != repository:
        raise ValueError("Production releases require a same-repository integration source")
    if pr["base"]["ref"] == "production" and tier != "metadata":
        if pr["head"]["ref"] != "testing" or pr["head"]["repo"]["full_name"] != repository:
            raise ValueError("Application releases must come from this repository's testing branch")
    return {"head_sha": head, "base_sha": base, "checkout_sha": merge_sha,
            "tree": git(repo, "rev-parse", merge_sha + "^{tree}").decode().strip(),
            "policy": policy, "tier": tier, "scope": "policy" if changed else "application",
            "number": pr["number"], "base_ref": pr["base"]["ref"]}


def standing_metadata(current):
    return current["tier"] == "metadata" and current["scope"] != "policy"


def job_map(jobs):
    result = {job["name"]: job for job in jobs}
    if len(result) != len(jobs):
        raise ValueError("Duplicate CI job identity")
    return result


def steps(job):
    entries = job.get("steps", [])
    result = {entry["name"]: entry.get("conclusion") for entry in entries}
    if len(result) != len(entries):
        raise ValueError("Duplicate CI step identity")
    return result


def coverage(jobs, tier, records, current, epoch, reused):
    by_name = job_map(jobs)
    if any(by_name.get(name, {}).get("conclusion") != "success" for name in LIGHT):
        raise ValueError("Missing or failed policy/classification")
    if tier == "metadata":
        return {}
    # A successful frontend tier must actually execute its browser and complete verification.
    front = by_name.get("Frontend checks with verified backend", {})
    if tier == "frontend" and front.get("conclusion") == "success" and steps(front).get("Record verified frontend completion") == "success":
        proof = steps(front)
        if all(proof.get(name) == "success" for name in ("Select and load a trusted compatible backend", "Run complete functional Chromium suite against selected backend", "Record verified frontend completion")):
            return {"frontend": {"executed": True}}
        raise ValueError("Frontend completion is missing or forged")
    result = {}
    for suite, name in SUITES.items():
        job = by_name.get(name, {})
        if job.get("conclusion") != "success":
            raise ValueError("Missing, failed or cancelled required suite")
        status = steps(job)
        if status.get("Execute suite") == "success":
            record = records.get(suite, {})
            if (record.get("version") != 2 or record.get("epoch") != epoch
                    or record.get("suite") != suite or record.get("sha") != current["checkout_sha"]
                    or record.get("tree") != current["tree"] or record.get("executed") is not True
                    or not re.fullmatch(r"[0-9a-f]{64}", record.get("fingerprint", ""))):
                raise ValueError("Executed suite lacks matching bounded evidence")
            if status.get("Record executed evidence") != "success" or status.get("Publish executed evidence") != "success":
                raise ValueError("Execution evidence was not published")
            result[suite] = {"executed": True, "fingerprint": record["fingerprint"]}
        elif status.get("Execute suite") == "skipped" and suite in reused:
            # The caller independently verifies the original App proof and source execution.
            result[suite] = {"executed": False, "fingerprint": reused[suite]}
        else:
            raise ValueError("Skipped suite has no verified original execution")
    return result
