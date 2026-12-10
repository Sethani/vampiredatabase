#!/usr/bin/python3
"""Forced SSH command: two read-only requests, no shell or arbitrary paths."""
import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import sys

ROOT = Path('/opt/backups/vampire-database')
NAME = re.compile(r'vampiredatabase-prod-\d{8}-\d{6}-[A-Za-z0-9]{6}\.dump')


def open_archive(root, name):
    if not NAME.fullmatch(name):
        raise ValueError('Invalid archive name')
    fd = os.open(root / name, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    handle = os.fdopen(fd, 'rb')
    if not stat.S_ISREG(os.fstat(fd).st_mode):
        handle.close()
        raise ValueError('Not a regular archive')
    if handle.read(5)!=b'PGDMP':
        handle.close()
        raise ValueError('Not a PostgreSQL archive')
    handle.seek(0)
    return handle


def serve(request, root=ROOT, output=None):
    output = output or sys.stdout.buffer
    if request == 'manifest':
        files = [p for p in root.iterdir() if NAME.fullmatch(p.name) and not p.is_symlink() and p.is_file()]
        if not files:
            raise ValueError('No completed archive')
        latest = max(files, key=lambda p: (p.stat().st_mtime_ns, p.name))
        with open_archive(root, latest.name) as handle:
            before = os.fstat(handle.fileno())
            digest = hashlib.file_digest(handle, 'sha256').hexdigest()
            after = os.fstat(handle.fileno())
            if (before.st_size, before.st_mtime_ns) != (after.st_size, after.st_mtime_ns):
                raise ValueError('Archive changed')
        output.write((json.dumps(dict(name=latest.name, size=after.st_size, sha256=digest,
            createdAt=datetime.datetime.fromtimestamp(after.st_mtime, datetime.timezone.utc).isoformat())) + '\n').encode())
    elif request.startswith('download ') and NAME.fullmatch(request[9:]):
        with open_archive(root, request[9:]) as handle:
            while chunk := handle.read(1024 * 1024):
                output.write(chunk)
    else:
        raise ValueError('Request denied')


if __name__ == '__main__':
    try:
        serve(os.environ.get('SSH_ORIGINAL_COMMAND', ''))
    except Exception:
        print('Backup request denied or unavailable', file=sys.stderr)
        sys.exit(1)
