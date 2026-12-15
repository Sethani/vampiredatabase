"""Build immutable public assets from committed source; no uploaded assets are inputs."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import tempfile
import urllib.request

from ci_policy import commit, git

TEXT = {'.html', '.js', '.mjs', '.css', '.json', '.webmanifest'}
STATIC_REFERENCE = re.compile(r'''(["'`(])/(js|css|favicon)/''')
STATIC_REFERENCE_BYTES = re.compile(STATIC_REFERENCE.pattern.encode('ascii'))
PUBLIC_ORIGIN = 'https://tantalum.sethani.nl'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def build(root, sha, store):
    commit(root, sha)
    tree = git(root, 'rev-parse', sha + '^{tree}').decode().strip()
    store = Path(store)
    store.mkdir(parents=True, exist_ok=True)
    if store.is_symlink():
        raise ValueError('Redirected asset store')
    os.chmod(store, 0o755)
    files = {}
    for row in git(root, 'ls-tree', '-r', '-z', sha, '--', 'frontend').split(b'\0'):
        if not row:
            continue
        header, name = row.split(b'\t', 1)
        name = name.decode('utf-8')
        if name.startswith('frontend/badges/'):
            continue
        mode, kind, blob = header.decode().split()
        relative = PurePosixPath(name).relative_to('frontend')
        if (mode != '100644' or kind != 'blob' or '..' in relative.parts or relative.as_posix() == 'manifest.json'
                or not re.fullmatch(r'[A-Za-z0-9_./-]+', relative.as_posix())):
            raise ValueError('Unsupported public asset')
        data = git(root, 'cat-file', 'blob', blob)
        if len(data) > 8_000_000:
            raise ValueError('Public asset exceeds size limit')
        if relative.suffix in TEXT:
            # Rewrite ASCII URL delimiters without recoding legacy source bytes.
            data = STATIC_REFERENCE_BYTES.sub(lambda m: m[1] + b'/assets/' + tree.encode('ascii') + b'/' + m[2] + b'/', data)
        files[relative.as_posix()] = data
    if not files or sum(map(len, files.values())) > 30_000_000:
        raise ValueError('Invalid public asset set')
    manifest = {'version': 1, 'tree': tree, 'files': {name: digest(data) for name, data in files.items()}}
    target = store / tree
    if target.exists():
        verify_local(target, manifest)
        return manifest
    staging = Path(tempfile.mkdtemp(prefix='.staging-', dir=store))
    try:
        for name, data in files.items():
            path = staging / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
            os.chmod(path, 0o644)
        (staging / 'manifest.json').write_text(json.dumps(manifest, sort_keys=True), encoding='utf-8')
        os.chmod(staging / 'manifest.json', 0o644)
        for path in [staging, *[p for p in staging.rglob('*') if p.is_dir()]]:
            os.chmod(path, 0o755)
        staging.rename(target)
    finally:
        if staging.exists():
            shutil.rmtree(staging)
    verify_local(target, manifest)
    return manifest


def verify_local(directory, manifest):
    directory = Path(directory)
    if directory.is_symlink() or not re.fullmatch('[a-f0-9]{40}', manifest.get('tree', '')):
        raise ValueError('Invalid release asset directory')
    actual = {}
    for path in directory.rglob('*'):
        if path.is_symlink():
            raise ValueError('Asset symlink refused')
        if path.is_file() and path.relative_to(directory).as_posix() != 'manifest.json':
            actual[path.relative_to(directory).as_posix()] = digest(path.read_bytes())
    if actual != manifest.get('files'):
        raise ValueError('Release assets differ from their committed manifest')
    if json.loads((directory / 'manifest.json').read_text(encoding='utf-8')) != manifest:
        raise ValueError('Asset manifest changed')


def public_paths(manifest):
    return {('/' + name if name.endswith('.html') else '/assets/' + manifest['tree'] + '/' + name): value
            for name, value in manifest['files'].items()}


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        raise ValueError('Public verification redirect refused')


def verify_public(manifest, origin=PUBLIC_ORIGIN, fetch=None):
    if origin != PUBLIC_ORIGIN and fetch is None:
        raise ValueError('Unexpected public verification origin')
    def download(path):
        request = urllib.request.Request(origin + path, headers={'User-Agent': 'VampireDatabase-ReleaseVerifier/1'})
        with urllib.request.build_opener(NoRedirect()).open(request, timeout=8) as response:
            if response.status != 200:
                raise ValueError('Public asset unavailable')
            data = response.read(8_000_001)
        if len(data) > 8_000_000:
            raise ValueError('Public asset too large')
        return data
    fetch = fetch or download
    def verify(item):
        path, expected = item
        if digest(fetch(path)) != expected:
            raise ValueError('Public release content is stale or mismatched')
    with ThreadPoolExecutor(max_workers=4) as executor:
        list(executor.map(verify, public_paths(manifest).items()))
    return {'verified_files': len(manifest['files']), 'tree': manifest['tree']}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', default='.')
    parser.add_argument('--sha', required=True)
    parser.add_argument('--store', required=True)
    args = parser.parse_args()
    result = build(args.root, args.sha, args.store)
    print(json.dumps({'tree': result['tree'], 'files': len(result['files'])}))
