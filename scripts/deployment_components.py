"""Bind independently deployed frontend/backend sources to immutable Git objects."""
import copy
from ci_policy import commit, git
from ci_frontend import backend_key
from deployment_receipt import validate


def full(root, sha, release):
    validate(root, release, sha)
    return {'backend': {'sha': sha, 'release': release, 'compatibility': backend_key(root, sha)},
            'frontend': {'sha': sha, 'release': release}}


def resolve(root, marker):
    if marker.get('version') not in (2, 3):
        raise ValueError('Frontend isolation requires verified v2/v3 deployment evidence')
    value = copy.deepcopy(marker.get('components'))
    if value is None and marker['version'] == 2:
        value = full(root, marker['sha'], marker['release'])
    if not isinstance(value, dict) or set(value) != {'backend', 'frontend'}:
        raise ValueError('Missing split deployment identities')
    backend, frontend = value['backend'], value['frontend']
    for component in (backend, frontend):
        commit(root, component['sha'])
        validate(root, component['release'], component['sha'])
    key = backend_key(root, backend['sha'])
    if (backend.get('compatibility') != key or backend_key(root, frontend['sha']) != key
            or backend_key(root, marker['sha']) != key):
        raise ValueError('Deployed components or release contain incompatible backend inputs')
    if marker['assets']['tree'] != git(root, 'rev-parse', frontend['sha'] + '^{tree}').decode().strip():
        raise ValueError('Asset manifest belongs to another frontend source')
    # A recorded backend build cannot be relabelled as a newer frontend revision.
    for role in ('api', 'backup'):
        if marker['roles'][role].get('build_sha', backend['sha']) != backend['sha']:
            raise ValueError('Backend image build source differs from its component identity')
    return value
