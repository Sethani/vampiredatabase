"""Validate the single nonsecret maintenance image selector; never source .env."""
from pathlib import Path
import re
import sys

IMAGE = re.compile(r'cloudflare/cloudflared(?::[0-9][A-Za-z0-9._-]*)?@sha256:[0-9a-f]{64}')


def read(path):
    path = Path(path)
    if path.is_symlink() or not path.is_file():
        raise ValueError('Unsafe production environment file')
    entries = []
    for line in path.read_text(encoding='utf-8').splitlines():
        if re.match(r'^\s*(?:export\s+)?CLOUDFLARED_IMAGE\b', line):
            entries.append(line)
    if not entries:
        return ''
    if len(entries) != 1 or not entries[0].startswith('CLOUDFLARED_IMAGE='):
        raise ValueError('Noncanonical maintenance pin')
    value = entries[0][len('CLOUDFLARED_IMAGE='):]
    if not IMAGE.fullmatch(value):
        raise ValueError('Invalid immutable maintenance pin')
    return value


if __name__ == '__main__':
    try:
        print(read(sys.argv[1]))
    except (OSError, ValueError, UnicodeError, IndexError):
        print('Invalid cloudflared maintenance configuration', file=sys.stderr)
        sys.exit(1)
