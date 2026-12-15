"""Web-only activation/rollback; runs inside the existing VPS owner/deploy boundary."""
import copy
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

from ci_policy import classify, git
from ci_frontend import backend_key
import deployment_components as components
import deployment_state as state
import deployment_images as images
from deployment_receipt import validate
import release_assets
import deploy_runtime as runtime

PRESERVED = ('api', 'db', 'backup', 'cloudflared')


def route(root, marker, target, release):
    """Unknown compatibility selects the full path; runtime drift is never adopted."""
    if release.get('mode') != 'automatic':
        return {'mode': 'full', 'reason': 'Explicit manual deployments retain full behavior'}
    try:
        current = components.resolve(root, marker)
        delta = classify(root, current['frontend']['sha'], target, allow_empty=True)
        if delta['tier'] != 'frontend' or delta['reason'] != 'complete verified diff':
            return {'mode': 'full', 'reason': 'Complete undeployed delta is mixed, metadata-only or unknown'}
        if backend_key(root, target) != current['backend']['compatibility']:
            return {'mode': 'full', 'reason': 'Target backend/API/schema/build/policy inputs differ'}
        return {'mode': 'frontend', 'reason': 'Exact undeployed website delta and deployed backend key match',
                'components': current}
    except (ValueError, KeyError, TypeError, OSError, UnicodeError, subprocess.SubprocessError):
        return {'mode': 'full', 'reason': 'Deployed component compatibility is unavailable'}


def unchanged(before, after):
    runtime.unchanged_infrastructure(before, after)
    for role in PRESERVED:
        if before[role] != after[role]:
            raise ValueError('Web-only operation changed backend, backup, storage or tunnel identity')


def restore_bytes(path, data):
    path = Path(path)
    if path.is_symlink():
        raise ValueError('Redirected recovery output')
    fd, pending = tempfile.mkstemp(prefix='.restore-', dir=path.parent)
    try:
        with os.fdopen(fd, 'wb') as file:
            file.write(data)
        os.chmod(pending, 0o600)
        os.replace(pending, path)
    finally:
        if os.path.exists(pending):
            os.unlink(pending)


def web_up(backend):
    backend.compose(['up', '-d', '--no-deps', '--no-build', '--pull', 'never', '--force-recreate',
                     '--wait', '--wait-timeout', '180', 'web'], timeout=240)
    backend.compose(['exec', '-T', 'web', 'nginx', '-t'])


def accept(backend, plan, before):
    after = backend.containers()
    unchanged(before, after)
    runtime.verify_identity(plan, after)
    runtime.database_api(backend.compose)
    backend.compose(['exec', '-T', 'cloudflared', 'cloudflared', 'tunnel', '--metrics', '127.0.0.1:2000', 'ready'])
    release_assets.verify_public(plan['assets'])
    plan['acceptance'] = dict.fromkeys(('identity', 'database_api', 'public_assets', 'tunnel'), True)
    plan['preserved'] = {'before': {r: before[r] for r in PRESERVED},
                         'after': {r: after[r] for r in PRESERVED}}


def activate(backend, plan, directory, before, verification):
    """Keep the old successful evidence; restore only the frontend on failure."""
    root = backend.root
    recovery = json.loads((directory / 'recovery.json').read_text())
    old_marker = (directory / 'previous-marker.json').read_bytes()
    if (root / state.MARKER).read_bytes() != old_marker:
        raise ValueError('Successful evidence changed during web-only activation')
    plan['verification_release'] = verification
    plan['phase'] = 'frontend-activating'
    plan['acceptance'] = {}
    runtime.write_json(directory / 'plan.json', plan)
    try:
        web_up(backend)
        plan['phase'] = 'frontend-acceptance'
        runtime.write_json(directory / 'plan.json', plan)
        accept(backend, plan, before)
        # State writer rechecks component keys, exact roles, selectors and storage.
        state.write(root, plan)
    except Exception:
        if (root / state.MARKER).read_bytes() != old_marker:
            raise ValueError('Evidence changed; automatic recovery stopped for owner review') from None
        # Exact byte restoration preserves the previous attestation's selector digest.
        restore_bytes(root / runtime.ACTIVE, (directory / 'previous-active.json').read_bytes())
        backend.run(['git', 'reset', '--hard', recovery['source']])
        web_up(backend)
        previous = json.loads(old_marker)
        accept(backend, previous, recovery['containers'])
        state.attested(root, previous, {r: backend.containers()[r]['index'] for r in state.ROLES})
        plan['phase'] = 'frontend-restored-after-failure'
        runtime.write_json(directory / 'plan.json', plan)
        raise ValueError('Frontend activation failed; previous compatible website restored, backend unchanged') from None
    plan['phase'] = 'complete'
    runtime.write_json(directory / 'plan.json', plan)
    return {'sha': plan['sha'], 'frontend_sha': plan['components']['frontend']['sha'],
            'backend_sha': plan['components']['backend']['sha'], 'mode': plan['mode'],
            'operation': directory.name, 'attested': True}


def prepare(backend, marker, before, sha, release, component_record, assets, mode):
    root = backend.root
    directory = runtime.operation(root, sha)
    active = root / runtime.ACTIVE
    if not active.is_file() or active.is_symlink():
        raise ValueError('Web-only activation requires existing verified immutable selectors')
    # Retain exact web identity. No API/backup build or backup/database operation.
    web = marker['roles']['web']
    retained = images.retain(web['index'], 'vampire-frontend-recovery:' + directory.name)
    if not images.same_platform(retained, web) or retained['index'] != web['index']:
        raise ValueError('Web recovery identity changed')
    old_marker = (root / state.MARKER).read_bytes()
    (directory / 'previous-marker.json').write_bytes(old_marker)
    (directory / 'previous-active.json').write_bytes(active.read_bytes())
    runtime.write_json(directory / 'recovery.json', {'containers': before,
        'source': git(root, 'rev-parse', 'HEAD').decode().strip(), 'images': marker['roles']})
    plan = {'version': 3, 'mode': mode, 'sha': sha, 'tree': release['tree'], 'release': release,
            'operation': directory.name, 'roles': copy.deepcopy(marker['roles']), 'acceptance': {},
            'db_mounts': marker['db_mounts'], 'assets': assets, 'components': component_record}
    components.resolve(root, plan)
    release_assets.verify_local(root / 'data/frontend-releases' / assets['tree'], assets)
    runtime.write_json(directory / 'plan.json', plan)
    # The source changes, but the live web is already mounted outside the checkout.
    backend.run(['git', 'reset', '--hard', sha])
    runtime.write_json(active, runtime.selectors(root, plan))
    plan['active_digest'] = release_assets.digest(active.read_bytes())
    runtime.write_json(directory / 'plan.json', plan)
    return activate(backend, plan, directory, before, release)


def deploy(backend, marker, before, sha, release, selected):
    validate(backend.root, release, sha)
    runtime.verify_identity(marker, before)
    current = copy.deepcopy(selected['components'])
    current['frontend'] = {'sha': sha, 'release': release}
    assets = release_assets.build(backend.root, sha, backend.root / 'data/frontend-releases')
    return prepare(backend, marker, before, sha, release, current, assets, 'frontend')


def resume(backend, plan, directory, before, release):
    if plan['mode'] != 'frontend':
        raise ValueError('Pending owner rollback requires owner review, not automatic deployment')
    recovery = json.loads((directory / 'recovery.json').read_text())
    unchanged(recovery['containers'], before)
    components.resolve(backend.root, plan)
    release_assets.verify_local(backend.root / 'data/frontend-releases' / plan['assets']['tree'], plan['assets'])
    return activate(backend, plan, directory, before, release)


def rollback(backend, expected_sha, target_operation, apply=False):
    """Owner SSH operation; preview by default, never added to the automated key."""
    if not re.fullmatch('[a-f0-9]{12}-[a-f0-9]{12}', target_operation or ''):
        raise ValueError('Select an exact retained successful deployment operation')
    root = backend.root
    marker = json.loads((root / state.MARKER).read_text())
    if marker['sha'] != expected_sha:
        raise ValueError('Successful release changed; review rollback again')
    before = backend.containers()
    state.attested(root, marker, {r: before[r]['index'] for r in state.ROLES})
    runtime.verify_identity(marker, before)
    directory = root / 'data/deployment-operations' / target_operation
    if directory.is_symlink():
        raise ValueError('Redirected rollback evidence')
    target = json.loads((directory / 'plan.json').read_text())
    if target.get('phase') != 'complete' or target.get('operation') != target_operation:
        raise ValueError('Rollback requires a retained successful operation')
    current = components.resolve(root, marker)
    previous = components.resolve(root, target)
    if previous['backend']['compatibility'] != current['backend']['compatibility']:
        raise ValueError('Previous frontend is incompatible with the current backend')
    assets = target['assets']
    release_assets.verify_local(root / 'data/frontend-releases' / assets['tree'], assets)
    if not apply:
        return {'apply': False, 'release_sha': expected_sha, 'frontend_sha': previous['frontend']['sha'],
                'backend_sha': current['backend']['sha'], 'target_operation': target_operation}
    current['frontend'] = previous['frontend']
    return prepare(backend, marker, before, marker['sha'], marker['release'], current, assets, 'frontend-rollback')
