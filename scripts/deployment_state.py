"""Record/attest the successful VPS application revision without exposing configuration."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from ci_policy import classify, commit, git
from release_assets import verify_local, digest
from deployment_receipt import validate
import deployment_components as components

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


def storage(root):
    container = subprocess.check_output(['sh', 'scripts/compose-vps.sh', 'ps', '-q', 'db'], cwd=root).decode().strip()
    if not re.fullmatch('[a-f0-9]{12,64}', container):
        raise ValueError('Ambiguous PostgreSQL storage identity')
    data = json.loads(subprocess.check_output(['docker', 'inspect', container], cwd=root))[0]
    return sorted(data['Mounts'], key=lambda mount: mount['Destination'])


def attested(root, state, current_images):
    if not isinstance(state, dict):
        raise ValueError("Invalid runtime marker")
    sha = commit(root, state.get("sha"))
    if state.get("version") not in (1, 2, 3) or set(state.get("images", {})) != set(ROLES) or state["images"] != current_images:
        raise ValueError("Runtime images differ from the successful deployment")
    if git(root, "status", "--porcelain", "--untracked-files=no").strip():
        raise ValueError("Tracked runtime changes")
    head = git(root, "rev-parse", "HEAD").decode().strip()
    if classify(root, sha, head, allow_empty=True)["effective_tier"] != "metadata":
        raise ValueError("Unrecorded runtime source changes")
    if state['version'] in (2, 3):
        validate(root, state['release'], sha)
        if state['db_mounts'] != storage(root):
            raise ValueError('PostgreSQL storage differs from the accepted release')
        active = Path(root) / 'data/deployment-active.json'
        if active.is_symlink() or digest(active.read_bytes()) != state['active_digest']:
            raise ValueError('Active runtime selectors changed')
        verify_local(Path(root) / 'data/frontend-releases' / state['assets']['tree'], state['assets'])
        for role in ROLES:
            if state['roles'][role]['index'] != current_images[role]:
                raise ValueError('Recorded platform identity does not bind this runtime index')
        if state['version'] == 3:
            record = components.resolve(root, state)
            # After an owner rollback, reporting the branch/release SHA as fully
            # deployed would silently skip reapplying its actual website delta.
            return record['frontend']['sha']
    return sha


def read(root):
    marker = Path(root) / MARKER
    if marker.is_symlink():
        raise ValueError("Redirected runtime marker")
    state = json.loads(marker.read_text(encoding="utf-8"))
    return attested(root, state, images(root))


def write(root, plan=None):
    root = Path(root)
    marker = root / MARKER
    if marker.is_symlink():
        raise ValueError("Redirected runtime marker")
    if not isinstance(plan, dict) or plan.get('version') not in (2, 3) or not all(
            plan.get('acceptance', {}).get(key) is True for key in ('identity', 'database_api', 'public_assets', 'tunnel')):
        raise ValueError('A verified protected deployment plan is required; legacy writes cannot re-attest runtime')
    sha = git(root, "rev-parse", "HEAD").decode().strip()
    if plan['sha'] != sha or plan['tree'] != git(root, 'rev-parse', sha + '^{tree}').decode().strip():
        raise ValueError('Deployment plan differs from source')
    validate(root, plan['release'], sha)
    state = {"version": 3, "sha": sha, "images": {r: plan['roles'][r]['index'] for r in ROLES},
             'roles': plan['roles'], 'release': plan['release'], 'assets': plan['assets'],
             'active_digest': plan['active_digest'], 'operation': plan['operation'], 'db_mounts': plan['db_mounts'],
             'components': plan.get('components') or components.full(root, sha, plan['release']),
             'mode': plan.get('mode', 'full')}
    if plan.get('preserved'):
        state['preserved'] = plan['preserved']
    if plan.get('verification_release'):
        validate(root, plan['verification_release'], sha)
        state['verification_release'] = plan['verification_release']
    if state['db_mounts'] != storage(root):
        raise ValueError('PostgreSQL storage changed before attestation')
    if images(root) != state['images']:
        raise ValueError('Runtime differs from the intended build outputs')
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
    parser.add_argument('--plan', type=Path)
    args = parser.parse_args()
    if args.operation == "write":
        write(args.root, json.loads(args.plan.read_text()) if args.plan else None)
        print("Successful application deployment recorded")
    else:
        try:
            print("DEPLOYED_APPLICATION_SHA=" + read(args.root))
        except (ValueError, TypeError, KeyError, OSError, subprocess.SubprocessError):
            print("DEPLOYED_APPLICATION_SHA=unknown")
