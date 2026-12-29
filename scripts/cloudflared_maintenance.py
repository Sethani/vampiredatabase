"""Read-only maintenance eligibility. No pulls, pin writes, restarts or heartbeats."""
import argparse
import contextlib
import json
import os
from pathlib import Path
import re
import sys

import cloudflared_pin
import deploy_runtime as runtime
import deployment_images as images
import deployment_state as state
import release_assets
from ci_policy import git

OPERATION = re.compile(r'[0-9a-f]{12}-[0-9a-f]{12}')


def document(path):
    if path.is_symlink() or not path.is_file() or path.stat().st_size > 1024 * 1024:
        raise ValueError('Unsafe maintenance evidence')
    value = json.loads(path.read_text())
    if not isinstance(value, dict):
        raise ValueError('Invalid maintenance evidence')
    return value


def settled(root, marker):
    """Reject unfinished journals, including failures before selector publication."""
    root = Path(root)
    data = root / 'data'
    if data.is_symlink():
        raise ValueError('Redirected runtime data')
    activity = data / 'maintenance-activity.json'
    if activity.exists() or activity.is_symlink():
        value = document(activity)
        if value.get('version') != 1 or value.get('phase') != 'complete':
            raise ValueError('Pending operator activity')
    active = document(root / runtime.ACTIVE)
    pointer = active.get('x-vampire-deployment', {})
    if (pointer.get('operation') != marker.get('operation')
            or pointer.get('sha') != marker.get('sha')
            or 'cloudflared' in active.get('services', {})):
        raise ValueError('Unsettled runtime selectors')
    operations = data / 'deployment-operations'
    if operations.is_symlink() or not operations.is_dir():
        raise ValueError('Missing operation evidence')
    bootstrap_path = root / runtime.BOOTSTRAP
    bootstrap = document(bootstrap_path) if bootstrap_path.exists() or bootstrap_path.is_symlink() else None
    consumed_bootstrap = None
    if bootstrap:
        op = bootstrap.get('operation', '')
        if not OPERATION.fullmatch(op) or not re.fullmatch('[0-9a-f]{40}', bootstrap.get('target', '')):
            raise ValueError('Invalid bootstrap evidence')
        # A historical bootstrap legitimately has no plan.json. It is consumed
        # only by a separate successful release descended from its target.
        if (marker.get('operation') == op
                or git(root, 'merge-base', bootstrap['target'], marker['sha']).decode().strip() != bootstrap['target']):
            raise ValueError('Pending bootstrap')
        previous = operations / op / 'previous-marker.json'
        if previous.is_symlink() or not previous.is_file() or release_assets.digest(previous.read_bytes()) != bootstrap.get('previous_marker_digest'):
            raise ValueError('Unverified bootstrap recovery record')
        consumed_bootstrap = op
    seen = False
    for directory in operations.iterdir():
        if directory.is_symlink() or not directory.is_dir() or not OPERATION.fullmatch(directory.name):
            raise ValueError('Unknown operation evidence')
        if directory.name == consumed_bootstrap:
            if {p.name for p in directory.iterdir()} != {'previous-marker.json'}:
                raise ValueError('Unexpected bootstrap operation contents')
            continue
        plan = document(directory / 'plan.json')
        if plan.get('operation') != directory.name or plan.get('phase') != 'complete':
            raise ValueError('Incomplete deployment or recovery')
        if directory.name == marker.get('operation'):
            if plan.get('sha') != marker.get('sha') or plan.get('active_digest') != marker.get('active_digest'):
                raise ValueError('Successful plan differs from attestation')
            seen = True
    if not seen:
        raise ValueError('Missing successful operation')


def check(backend):
    root = backend.root
    if (not (root / '.vps-active').is_file() or (root / '.vps-active').is_symlink()
            or git(root, 'branch', '--show-current').decode().strip() != 'production'
            or git(root, 'status', '--porcelain', '--untracked-files=no').strip()):
        raise ValueError('Expected clean activated Production checkout')
    pin = cloudflared_pin.read(root / '.env')
    if not pin:
        raise ValueError('Explicit persistent maintenance pin required')
    marker = document(root / state.MARKER)
    settled(root, marker)
    containers = backend.containers()
    state.attested(root, marker, {r: containers[r]['index'] for r in state.ROLES})
    if not all(c['running'] for c in containers.values()):
        raise ValueError('Stopped service')
    for role, container in containers.items():
        inspected = json.loads(backend.run(['docker', 'inspect', container['id']]))[0]
        health = inspected['State'].get('Health')
        if (health is not None and health.get('Status') != 'healthy') or (role in ('web', 'db', 'cloudflared') and health is None):
            raise ValueError('Unhealthy service')
    model = json.loads(backend.compose(['config', '--format', 'json']))
    if model['services']['cloudflared']['image'] != pin or images.inspect(pin)['Id'] != containers['cloudflared']['index']:
        raise ValueError('Connector configuration/runtime drift')
    backend.compose(['exec', '-T', 'cloudflared', 'cloudflared', 'tunnel', '--metrics', '127.0.0.1:2000', 'ready'])
    runtime.database_api(backend.compose)
    return {'version': 1, 'eligible': True, 'sha': marker['sha'], 'pin': pin}


@contextlib.contextmanager
def inherited_lock(root, descriptor):
    """Use an inherited locked open-file description, retaining the parent's lock."""
    import fcntl
    expected = Path(root) / '.deploy.lock'
    actual, wanted = os.fstat(descriptor), expected.stat()
    if expected.is_symlink() or (actual.st_dev, actual.st_ino) != (wanted.st_dev, wanted.st_ino):
        raise ValueError('Wrong deployment lock descriptor')
    # flock on the inherited description preserves its existing lock. No unlock:
    # the caller must keep the descriptor through update, probes and rollback.
    fcntl.flock(descriptor, fcntl.LOCK_EX | fcntl.LOCK_NB)
    yield


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', default='.')
    parser.add_argument('--lock-fd', type=int)
    args = parser.parse_args()
    try:
        backend = runtime.Backend(args.root)
        lock = runtime.locked(backend.root) if args.lock_fd is None else inherited_lock(backend.root, args.lock_fd)
        with lock:
            result = check(backend)
        print(json.dumps(result, sort_keys=True))
        return 0
    except Exception:
        # Detailed exceptions can contain resolved configuration or private paths.
        print(json.dumps({'version': 1, 'eligible': False, 'reason': 'unsafe-or-unverified'}))
        return 1


if __name__ == '__main__':
    sys.exit(main())
