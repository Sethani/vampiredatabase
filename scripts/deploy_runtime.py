"""Locked deployment/recovery with immutable images and deep public acceptance.

This program runs on the VPS. No image stream or production credential is returned
to the Actions runner. bootstrap/recover-api are explicit owner SSH operations,
not additional commands granted to the automated deployment key.
"""
import argparse
import contextlib
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import uuid

from ci_policy import git, commit
import deployment_images as image
import deployment_state as state
from deployment_receipt import validate, REPOSITORY
from deployment_checks import database_api
import release_assets

ACTIVE = 'data/deployment-active.json'
BOOTSTRAP = 'data/deployment-bootstrap.json'
MAINTENANCE_ACTIVITY = 'data/maintenance-activity.json'


def write_json(path, value):
    path = Path(path)
    if path.is_symlink():
        raise ValueError('Redirected operator output')
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, temporary = tempfile.mkstemp(prefix='.pending-', dir=path.parent)
    try:
        with os.fdopen(fd, 'w', encoding='utf-8') as file:
            json.dump(value, file, sort_keys=True)
        os.chmod(temporary, 0o600)
        os.replace(temporary, path)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)


@contextlib.contextmanager
def locked(root):
    import fcntl
    path = Path(root) / '.deploy.lock'
    if path.is_symlink():
        raise ValueError('Redirected deployment lock')
    with path.open('a') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        yield


@contextlib.contextmanager
def maintenance_activity(root, operation_name, sha, target_operation=None):
    """Durable intent under .deploy.lock; failed/interrupted operations stay unsafe.

    This is not deployment authorization or attestation. Only an exact retry can
    replace pending intent; the existing deployment/recovery checks still apply.
    """
    path = Path(root) / MAINTENANCE_ACTIVITY
    if path.parent.is_symlink():
        raise ValueError('Redirected maintenance activity directory')
    intent = {'version': 1, 'operation': operation_name, 'sha': sha,
              'target_operation': target_operation, 'phase': 'pending'}
    if path.exists() or path.is_symlink():
        if path.is_symlink():
            raise ValueError('Redirected maintenance activity')
        prior = json.loads(path.read_text())
        if prior.get('phase') != 'complete' and prior != intent:
            raise ValueError('Unresolved operator activity requires exact retry or owner review')
    write_json(path, intent)
    yield
    write_json(path, dict(intent, phase='complete'))


class Backend:
    def __init__(self, root):
        self.root = Path(root).resolve()
        if os.environ.get('DOCKER_HOST'):
            raise ValueError('Deployment requires the VPS-local Docker Engine')
        context = self.run(['docker', 'context', 'show']).decode().strip()
        endpoint = json.loads(self.run(['docker', 'context', 'inspect', context]))[0]['Endpoints']['docker']['Host']
        if not endpoint.startswith('unix://'):
            raise ValueError('Deployment image inspection must remain local to the VPS')

    def run(self, args, timeout=180, env=None):
        result = subprocess.run(args, cwd=self.root, env=env, capture_output=True, timeout=timeout)
        if result.returncode:
            raise ValueError('Runtime operation failed; inspect restricted local operation evidence')
        return result.stdout

    def compose(self, args, timeout=180, base=False):
        env = dict(os.environ, VAMPIRE_COMPOSE_BASE='1' if base else '0')
        return self.run(['sh', 'scripts/compose-vps.sh', *args], timeout=timeout, env=env)

    def model(self):
        return json.loads(self.compose(['config', '--format', 'json'], base=True))

    def containers(self):
        result = {}
        for role in (*state.ROLES, 'cloudflared'):
            container = self.compose(['ps', '-a', '-q', role]).decode().strip()
            if not re.fullmatch('[a-f0-9]{12,64}', container):
                raise ValueError('Missing or ambiguous runtime container')
            data = json.loads(self.run(['docker', 'inspect', container]))[0]
            result[role] = {'id': container, 'index': data['Image'], 'running': data['State']['Running'],
                            'platform_hint': (data.get('ImageManifestDescriptor') or {}).get('digest')
                            or (data['Config'].get('Labels') or {}).get('com.docker.compose.image'),
                            'mounts': data['Mounts'] if role == 'db' else []}
        return result

    def preflight(self, target):
        if not re.fullmatch('[a-f0-9]{40}', target):
            raise ValueError('Invalid release revision')
        origin = git(self.root, 'remote', 'get-url', 'origin').decode().strip().removesuffix('.git')
        if origin not in ('https://github.com/' + REPOSITORY, 'git@github.com:' + REPOSITORY):
            raise ValueError('Unexpected deployment source')
        if (git(self.root, 'branch', '--show-current').decode().strip() != 'production'
                or git(self.root, 'status', '--porcelain', '--untracked-files=no').strip()
                or not (self.root / '.vps-active').is_file()):
            raise ValueError('Expected clean activated VPS Production checkout')
        self.run(['git', 'fetch', 'origin', 'production'], env=dict(os.environ, GIT_TERMINAL_PROMPT='0'))
        commit(self.root, target)
        if git(self.root, 'rev-parse', 'origin/production').decode().strip() != target:
            raise ValueError('Superseded release refused')

    def build(self, role, sha, directory, model):
        build = model['services'][role]['build']
        args = build.get('args', {})
        if (set(args) - {'POSTGRES_IMAGE'} or Path(build['context']).resolve() != self.root
                or build['dockerfile'] != 'docker/' + role + '/Dockerfile'):
            raise ValueError('Unexpected build inputs')
        tag = 'vampire-release-' + role + ':' + directory.name
        iid = directory / (role + '.iid')
        command = ['docker', 'build', '--iidfile', str(iid), '--label', 'org.opencontainers.image.revision=' + sha,
                   '--file', build['dockerfile'], '--tag', tag]
        for key, value in args.items():
            command += ['--build-arg', key + '=' + value]
        with (directory / (role + '-build.log')).open('wb') as log:
            process = subprocess.run([*command, '.'], cwd=self.root, stdout=log, stderr=subprocess.STDOUT, timeout=1200)
        if process.returncode:
            raise ValueError('Build failed; restricted local build log retained')
        expected = iid.read_text().strip()
        if not image.DIGEST.fullmatch(expected) or image.inspect(tag)['Id'] != expected:
            raise ValueError('Build output changed before activation')
        return {**image.identity(expected), 'retained_tag': tag, 'build_sha': sha}


def operation(root, sha):
    base = Path(root) / 'data/deployment-operations'
    if base.is_symlink() or (Path(root) / 'data').is_symlink():
        raise ValueError('Redirected operator directory')
    directory = base / (sha[:12] + '-' + uuid.uuid4().hex[:12])
    directory.mkdir(parents=True, mode=0o700)
    os.chmod(directory, 0o700)
    return directory


def retain_current(backend, directory, containers, approved=None):
    result = {}
    approved = approved or {}
    for role in state.ROLES:
        current = containers[role]
        reference = current['index']
        try:
            image.inspect(reference)
        except ValueError:
            exception = approved.get(role, {})
            if (exception.get('observed_index') != current['index']
                    or exception.get('platform_manifest') != current['platform_hint']):
                raise ValueError('Exact recovery image unavailable; owner-reviewed legacy equivalence is required BEFORE touching runtime')
            reference = exception['retained_tag']
            alternative = image.identity(reference)
            if alternative['index'] != exception.get('index') or not image.same_platform(alternative, exception):
                raise ValueError('Approved legacy recovery alternative changed')
        tag = 'vampire-recovery-' + role + ':' + directory.name
        result[role] = {**image.retain(reference, tag), 'observed_index': current['index']}
    return result


def selectors(root, plan):
    root = Path(root)
    return {'x-vampire-deployment': {'operation': plan['operation'], 'sha': plan['sha']}, 'services': {
        'api': {'image': plan['roles']['api']['index'], 'pull_policy': 'never'},
        'backup': {'image': plan['roles']['backup']['index'], 'pull_policy': 'never'},
        'web': {'image': plan['roles']['web']['index'], 'pull_policy': 'never', 'volumes': [
            {'type': 'bind', 'source': str(root / 'data/frontend-releases' / plan['assets']['tree']),
             'target': '/usr/share/nginx/html', 'read_only': True},
            {'type': 'bind', 'source': str(root / 'data/frontend-releases'),
             'target': '/var/lib/vampiredatabase/frontend-releases', 'read_only': True}]}}}


def unchanged_infrastructure(before, after):
    for role in ('db', 'cloudflared'):
        if before[role]['id'] != after[role]['id'] or before[role]['index'] != after[role]['index']:
            raise ValueError('Unapproved infrastructure recreation')
    if before['db']['mounts'] != after['db']['mounts']:
        raise ValueError('PostgreSQL mounts changed')


def verify_identity(plan, containers):
    if any(not containers[role]['running'] or containers[role]['index'] != plan['roles'][role]['index'] for role in state.ROLES):
        raise ValueError('Running images differ from the intended immutable build outputs')
    for role in state.ROLES:
        if containers[role].get('platform_hint') not in (None, plan['roles'][role]['index'], plan['roles'][role]['platform_manifest']):
            raise ValueError('Running platform differs from the intended platform manifest')


def finish(backend, plan, directory, before, verification):
    """Both first activation and a retry recheck every acceptance condition."""
    root = backend.root
    plan['acceptance'] = {}
    plan['verification_release'] = verification
    def phase(name):
        plan['phase'] = name
        write_json(directory / 'plan.json', plan)
    phase('activating')
    backend.compose(['up', '-d', '--no-deps', '--no-build', '--pull', 'never', '--force-recreate',
                     '--wait', '--wait-timeout', '180', 'api', 'backup', 'web'], timeout=240)
    backend.compose(['exec', '-T', 'web', 'nginx', '-t'])
    backend.compose(['exec', '-T', 'web', 'nginx', '-s', 'reload'])
    after = backend.containers()
    unchanged_infrastructure(before, after)
    verify_identity(plan, after)
    plan['acceptance']['identity'] = True
    phase('database-readiness')
    database_api(backend.compose)
    plan['acceptance']['database_api'] = True
    phase('tunnel-readiness')
    backend.compose(['exec', '-T', 'cloudflared', 'cloudflared', 'tunnel', '--metrics', '127.0.0.1:2000', 'ready'])
    plan['acceptance']['tunnel'] = True
    phase('public-assets')
    release_assets.verify_public(plan['assets'])
    plan['acceptance']['public_assets'] = True
    phase('attesting')
    state.write(root, plan)
    phase('complete')
    return {'sha': plan['sha'], 'operation': directory.name, 'attested': True}


def pending(backend, sha, release):
    path = backend.root / ACTIVE
    if not path.is_file() or path.is_symlink():
        return None
    selected = json.loads(path.read_text()).get('x-vampire-deployment', {})
    if selected.get('sha') != sha:
        return None
    op = selected.get('operation', '')
    if not re.fullmatch('[a-f0-9]{12}-[a-f0-9]{12}', op):
        raise ValueError('Invalid pending deployment pointer')
    directory = backend.root / 'data/deployment-operations' / op
    if directory.is_symlink():
        raise ValueError('Redirected pending deployment')
    plan = json.loads((directory / 'plan.json').read_text())
    if plan.get('phase') == 'complete':
        return None
    validate(backend.root, plan['release'], sha)
    if (plan.get('sha') != sha or plan.get('tree') != release['tree']
            or plan['active_digest'] != release_assets.digest(path.read_bytes())):
        raise ValueError('Pending release differs from protected source or selectors')
    before = backend.containers()
    if not before['db']['running'] or not before['cloudflared']['running']:
        raise ValueError('Infrastructure recovery needs separate review')
    verify_identity(plan, {r: dict(c, running=True) if r in ('api', 'web', 'backup') else c for r, c in before.items()})
    recovery = json.loads((directory / 'recovery.json').read_text())
    unchanged_infrastructure(recovery['containers'], before)
    if plan.get('mode') in ('frontend', 'frontend-rollback'):
        from frontend_deployment import resume
        return resume(backend, plan, directory, before, release)
    return finish(backend, plan, directory, before, release)


def bootstrap(backend, target, apply=False, equivalence=None):
    """One-time source-only upgrade; no containers, credentials or attestation change."""
    root = backend.root
    backend.preflight(target)
    before = backend.containers()
    old_sha = git(root, 'rev-parse', 'HEAD').decode().strip()
    if git(root, 'diff', '--name-only', old_sha, target, '--', 'frontend').strip():
        raise ValueError('Bootstrap must not expose frontend changes; prepare a separately reviewed migration')
    marker = (root / state.MARKER).read_bytes()
    state.attested(root, json.loads(marker), {r: before[r]['index'] for r in state.ROLES})
    if not apply:
        missing = []
        for role in state.ROLES:
            try:
                image.inspect(before[role]['index'])
            except ValueError:
                missing.append(role)
        return {'source': old_sha, 'target': target, 'containers_changed': False, 'apply': False,
                'images': {r: before[r]['index'] for r in state.ROLES}, 'unavailable_exact_images': missing,
                'platform_hints': {r: before[r].get('platform_hint') for r in missing}}
    if equivalence and equivalence.get('source') != old_sha:
        raise ValueError('Legacy equivalence review belongs to another source')
    directory = operation(root, target)
    retained = retain_current(backend, directory, before, (equivalence or {}).get('roles'))
    # Save the original marker as evidence, never rewrite it to fit the new code.
    (directory / 'previous-marker.json').write_bytes(marker)
    backend.run(['git', 'reset', '--hard', target])
    after = backend.containers()
    if before != after or (root / state.MARKER).read_bytes() != marker:
        raise ValueError('Bootstrap changed live state')
    result = {'source': old_sha, 'target': target, 'previous_marker_digest': release_assets.digest(marker),
              'retained_roles': retained, 'operation': directory.name, 'containers_changed': False, 'apply': True,
              'container_ids': {r: c['id'] for r, c in before.items()}, 'db_mounts': before['db']['mounts']}
    write_json(root / BOOTSTRAP, result)
    return result


def deploy(backend, sha, release):
    root = backend.root
    backend.preflight(sha)
    validate(root, release, sha)
    resumed = pending(backend, sha, release)
    if resumed is not None:
        return resumed
    before = backend.containers()
    if not all(c['running'] for c in before.values()):
        raise ValueError('Existing runtime is not healthy enough for an ordinary release')
    approved = {}
    marker = json.loads((root / state.MARKER).read_text())
    actual = {r: before[r]['index'] for r in state.ROLES}
    if marker.get('images') != actual:
        raise ValueError('Existing runtime differs from its last successful attestation; review provenance before deployment')
    migrated = False
    bootstrap_file = root / BOOTSTRAP
    if bootstrap_file.is_file():
        migration = json.loads(bootstrap_file.read_text())
        if (migration['target'] == sha and migration['previous_marker_digest']
                == release_assets.digest((root / state.MARKER).read_bytes())):
            if (migration['container_ids'] != {r: c['id'] for r, c in before.items()}
                    or migration['db_mounts'] != before['db']['mounts']):
                raise ValueError('Runtime changed after the reviewed bootstrap')
            approved = migration['retained_roles']
            migrated = True
    if not migrated:
        state.attested(root, marker, actual)
        from frontend_deployment import route, deploy as deploy_frontend
        selected = route(root, marker, sha, release)
        if selected['mode'] == 'frontend':
            return deploy_frontend(backend, marker, before, sha, release, selected)
    directory = operation(root, sha)
    recovery = retain_current(backend, directory, before, approved)
    write_json(directory / 'recovery.json', {'containers': before, 'images': recovery})
    if (root / ACTIVE).exists():
        (directory / 'previous-active.json').write_bytes((root / ACTIVE).read_bytes())
    backend.compose(['exec', '-T', 'backup', '/opt/vampiredatabase/backup/run-backup.sh'])
    backend.run(['git', 'reset', '--hard', sha])
    model = backend.model()
    plan = {'version': 2, 'sha': sha, 'tree': release['tree'], 'release': release,
            'operation': directory.name, 'roles': {}, 'acceptance': {},
            'db_mounts': sorted(before['db']['mounts'], key=lambda mount: mount['Destination'])}
    # Database and tunnel must remain the existing instances. New major versions use their separate operator.
    plan['roles']['db'] = image.retain(model['services']['db']['image'], 'vampire-release-db:' + directory.name)
    if plan['roles']['db']['index'] != before['db']['index']:
        raise ValueError('A PostgreSQL image change requires the separate reviewed upgrade operator')
    plan['roles']['web'] = image.retain(model['services']['web']['image'], 'vampire-release-web:' + directory.name)
    for role in ('api', 'backup'):
        plan['roles'][role] = backend.build(role, sha, directory, model)
    plan['assets'] = release_assets.build(root, sha, root / 'data/frontend-releases')
    write_json(directory / 'plan.json', plan)
    write_json(root / ACTIVE, selectors(root, plan))
    plan['active_digest'] = release_assets.digest((root / ACTIVE).read_bytes())
    return finish(backend, plan, directory, before, release)


def recover_api(backend, expected_sha, apply=False):
    root = backend.root
    marker = (root / state.MARKER).read_bytes()
    plan = json.loads(marker)
    if plan.get('version') not in (2, 3) or plan['sha'] != expected_sha:
        raise ValueError('Recovery requires the exact successful v2/v3 release; legacy markers need reviewed migration')
    before = backend.containers()
    verify_identity(plan, {r: dict(c, running=True) if r == 'api' else c for r, c in before.items()})
    state.attested(root, plan, {r: before[r]['index'] for r in state.ROLES})
    wanted = plan['roles']['api']
    if image.identity(wanted['index']) != {k: wanted[k] for k in ('index', 'platform_manifest', 'configuration', 'platform')}:
        raise ValueError('Exact recovery image unavailable or changed')
    if not apply:
        return {'sha': expected_sha, 'index': wanted['index'], 'apply': False}
    with maintenance_activity(root, 'recover-api', expected_sha):
        backend.compose(['up', '-d', '--no-deps', '--no-build', '--pull', 'never', '--force-recreate', 'api'])
        backend.compose(['exec', '-T', 'web', 'nginx', '-s', 'reload'])
        database_api(backend.compose)
        after = backend.containers()
        if any(before[r]['id'] != after[r]['id'] for r in ('db', 'backup', 'web', 'cloudflared')):
            raise ValueError('Recovery touched another service')
        verify_identity(plan, after)
        if marker != (root / state.MARKER).read_bytes():
            raise ValueError('Recovery changed the successful attestation')
        state.read(root)
    return {'sha': expected_sha, 'index': wanted['index'], 'apply': True, 'attestation_unchanged': True}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('operation', choices=('deploy', 'bootstrap', 'recover-api', 'rollback-frontend'))
    parser.add_argument('sha')
    parser.add_argument('--root', default='.')
    parser.add_argument('--apply', action='store_true')
    parser.add_argument('--legacy-equivalence-file', type=Path)
    parser.add_argument('--target-operation')
    args = parser.parse_args()
    backend = Backend(args.root)
    with locked(backend.root):
        if args.operation == 'deploy':
            raw = sys.stdin.buffer.read(16385)
            if len(raw) > 16384:
                raise ValueError('Oversized release receipt')
            result = deploy(backend, args.sha, json.loads(raw))
        elif args.operation == 'bootstrap':
            exception = json.loads(args.legacy_equivalence_file.read_text()) if args.legacy_equivalence_file else None
            result = bootstrap(backend, args.sha, args.apply, exception)
        elif args.operation == 'recover-api':
            result = recover_api(backend, args.sha, args.apply)
        else:
            from frontend_deployment import rollback
            result = rollback(backend, args.sha, args.target_operation, args.apply)
    print(json.dumps(result))


if __name__ == '__main__':
    try:
        main()
    except Exception:
        raise SystemExit('Deployment/recovery refused; previous evidence and runtime data retained') from None
