"""Validate the protected caller's receipt against local immutable Git objects.

App/CI verification happens before credential access in security_operator. This is
an audited SSH caller receipt, not a transferable certificate or candidate artifact.
No GitHub credential is copied to the VPS.
"""
import json
from pathlib import Path
from ci_policy import commit, git
from repository_policy import policy_digest

REPOSITORY = 'Sethani/vampiredatabase'


def validate(root, value, sha):
    commit(root, sha)
    config = json.loads(git(root, 'show', sha + ':.github/ci-security.json'))
    if (value.get('version') != 1 or value.get('repository') != REPOSITORY or value.get('source_sha') != sha
            or value.get('tree') != git(root, 'rev-parse', sha + '^{tree}').decode().strip()
            or value.get('policy') != policy_digest(root, sha)
            or value.get('app_id') != config.get('gate_app_id') or value.get('app_id') in (None, 0, 15368)):
        raise ValueError('Protected release receipt differs from source or configured App')
    if any(type(value.get(k)) is not int or value[k] <= 0 for k in ('deployment_run', 'ci_run')):
        raise ValueError('Missing protected execution association')
    if value.get('mode') == 'automatic':
        if type(value.get('release_pr')) is not int or value['release_pr'] <= 0:
            raise ValueError('Missing release PR association')
        parents = git(root, 'show', '-s', '--format=%P', sha).decode().split()
        if parents != [value.get('base_sha'), value.get('head_sha')]:
            raise ValueError('Release receipt differs from merge parents')
    elif value.get('mode') != 'manual-owner':
        raise ValueError('Unknown protected release mode')
    if value.get('owner_actor') not in config['approval_actors']:
        raise ValueError('Runtime deployment needs owner authorization')
    return value
