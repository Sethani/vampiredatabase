"""Record the actual lightweight candidate after validation; contains no secrets."""
import json
import os
from pathlib import Path
import subprocess
import ci_proof

if __name__ == "__main__":
    def git(*args):
        return subprocess.check_output(["git", *args]).decode().strip()
    target = Path(os.environ["RUNNER_TEMP"]) / "ci-light"
    target.mkdir(exist_ok=True)
    (target / "evidence.json").write_text(json.dumps({
        "version": 2, "epoch": ci_proof.config()["evidence_epoch"],
        "run_id": int(os.environ["GITHUB_RUN_ID"]), "sha": git("rev-parse", "HEAD"),
        "tree": git("rev-parse", "HEAD^{tree}")}), encoding="utf-8")
