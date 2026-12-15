"""Bounded, credential-free readiness through the actual API and Nginx path."""
import json
import subprocess
import time


def database_api(compose, attempts=12, pause=time.sleep, clock=time.monotonic):
    deadline = clock() + 90
    for _ in range(attempts):
        if clock() >= deadline:
            break
        try:
            compose(['exec', '-T', 'api', 'getent', 'hosts', 'db'], timeout=min(6, max(1, deadline-clock())))
            for page in ('global', 'login'):
                value = compose(['exec', '-T', 'web', 'wget', '-T', '5', '-q', '-O', '-',
                                 'http://127.0.0.1/api/references/site-elements/translations/' + page + '?language=EN'], timeout=min(8, max(1, deadline-clock())))
                data = json.loads(value)
                if not isinstance(data, list) or not data:
                    raise ValueError('Database-backed API readiness failed')
            return True
        except (ValueError, json.JSONDecodeError, subprocess.SubprocessError):
            pause(1)
    raise ValueError('API DNS/database readiness did not succeed within the bounded budget')
