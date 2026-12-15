"""Local Docker identity inspection. Image bytes stay inside a local process pipe."""
import hashlib
import json
import re
import subprocess
import tarfile
import threading

DIGEST = re.compile(r'sha256:[a-f0-9]{64}')
PLATFORM = 'linux/amd64'


def command(args, **kwargs):
    result = subprocess.run(args, capture_output=True, timeout=180, **kwargs)
    if result.returncode:
        raise ValueError('Local image operation failed; no image contents logged')
    return result.stdout


def inspect(reference, platform=None):
    args = ['docker', 'image', 'inspect']
    if platform:
        args += ['--platform', platform]
    data = json.loads(command([*args, reference]))
    if len(data) != 1:
        raise ValueError('Ambiguous image identity')
    return data[0]


def configuration_digest(reference):
    # This stream never enters SSH/stdout/artifacts or a persistent image archive.
    process = subprocess.Popen(['docker', 'image', 'save', reference], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    deadline = threading.Timer(180, lambda: process.kill() if process.poll() is None else None)
    deadline.daemon = True
    deadline.start()
    small = {}
    manifest = None
    try:
        with tarfile.open(fileobj=process.stdout, mode='r|') as archive:
            for member in archive:
                if member.isfile() and member.size <= 262144:
                    if len(small) > 128:
                        raise ValueError('Image metadata limit exceeded')
                    data = archive.extractfile(member).read()
                    if member.name == 'manifest.json':
                        manifest = json.loads(data)
                    elif re.fullmatch(r'(?:blobs/sha256/)?[a-f0-9]{64}(?:\.json)?', member.name):
                        small[member.name] = data
        if process.wait(timeout=15) or not manifest or len(manifest) != 1:
            raise ValueError('Local image manifest unavailable')
        name = manifest[0]['Config']
        value = name.split('/')[-1].removesuffix('.json')
        if not re.fullmatch('[a-f0-9]{64}', value) or name not in small or hashlib.sha256(small[name]).hexdigest() != value:
            raise ValueError('Image configuration digest mismatch')
        return 'sha256:' + value
    finally:
        deadline.cancel()
        if process.poll() is None:
            process.kill()
        process.wait()
        process.stdout.close()


def identity(reference):
    root = inspect(reference)
    selected = inspect(reference, PLATFORM)
    index = root['Id']
    platform = selected.get('Descriptor', {}).get('digest', selected['Id'])
    if not DIGEST.fullmatch(index) or not DIGEST.fullmatch(platform):
        raise ValueError('Invalid Docker descriptor')
    if selected.get('Os') != 'linux' or selected.get('Architecture') != 'amd64':
        raise ValueError('Unexpected runtime platform')
    return {'index': index, 'platform_manifest': platform, 'configuration': configuration_digest(reference), 'platform': PLATFORM}


def same_platform(first, second):
    return (first.get('platform') == PLATFORM
            and all(DIGEST.fullmatch(first.get(k, '')) for k in ('platform_manifest', 'configuration'))
            and all(first.get(key) == second.get(key) for key in ('platform_manifest', 'configuration', 'platform')))


def retain(reference, tag):
    before = identity(reference)  # Fail before touching a running container if unavailable.
    command(['docker', 'image', 'tag', reference, tag])
    if inspect(tag)['Id'] != before['index']:
        raise ValueError('Recovery tag changed identity')
    return {**before, 'retained_tag': tag}
