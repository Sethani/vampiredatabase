"""Explicit operator action over SSH stdin. Never used by CI or application startup."""
import base64
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time

ROOT = Path('/opt/stacks/vampire-database')
DB = 'vampiredatabase-prod-db-1'


def atomic_environment(file, content):
    temporary = file.with_name('.env.db-access.tmp')
    descriptor = os.open(temporary, os.O_CREAT | os.O_TRUNC | os.O_WRONLY, 0o600)
    with os.fdopen(descriptor, 'wb') as handle:
        handle.write(content)
        handle.flush()
        os.fsync(handle.fileno())
    os.replace(temporary, file)


def rotate(environment_file, old_verifier, password, verifier, stop, change_password, start, health, backup, original_environment=None):
    """Keep the old credential/config available until both application and backup work."""
    old_environment = original_environment if original_environment is not None else environment_file.read_bytes()
    text = old_environment.decode('utf-8')
    replacement, count = re.subn(r'^PROD_DB_PASSWORD\s*=.*$', 'PROD_DB_PASSWORD=' + password, text, flags=re.MULTILINE)
    if count != 1:
        raise RuntimeError('Expected exactly one PROD_DB_PASSWORD assignment')
    try:
        stop()
        atomic_environment(environment_file, replacement.encode('utf-8'))
        change_password(verifier)
        start()
        health()
        backup()
    except Exception:
        atomic_environment(environment_file, old_environment)
        change_password(old_verifier)
        start()
        health()
        raise RuntimeError('Password rotation failed; original credential and services restored') from None


def main(payload):
    import fcntl
    import signal
    # Finish or roll back the bounded operation if the SSH client disconnects.
    signal.signal(signal.SIGHUP, signal.SIG_IGN)
    if not re.fullmatch(r'[a-f0-9]{32}', payload['operation']):
        raise RuntimeError('Invalid operation identifier')
    if not re.fullmatch(r'[A-Za-z0-9_-]{43}', payload['application']['password']):
        raise RuntimeError('Expected generated application credential')
    if not (ROOT / '.vps-active').is_file() or (ROOT / '.env').is_symlink():
        raise RuntimeError('Expected active VPS and regular runtime environment file')
    capsule = ROOT / 'secrets' / ('db-access-' + payload['operation'])
    with (ROOT / '.deploy.lock').open('a') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        if (capsule / 'receipt.json').is_file():
            print((capsule / 'receipt.json').read_text())
            return
        capsule.mkdir(mode=0o700, exist_ok=True)
        stage = 'preflight'

        def private_write(name, content):
            descriptor = os.open(capsule / name, os.O_CREAT | os.O_TRUNC | os.O_WRONLY, 0o600)
            with os.fdopen(descriptor, 'w') as handle:
                handle.write(content)

        def run(arguments, input=None):
            result = subprocess.run(arguments, input=input, text=True, capture_output=True, cwd=ROOT, timeout=180)
            if result.returncode:
                # Do not echo SQL, verifier strings, environment contents or container logs.
                private_write('failure-stage.txt', stage + '\n')
                raise RuntimeError('Operator command failed at ' + stage)
            return result.stdout.strip()

        def sql(statement):
            prefix = "SET ROLE NONE; SET log_statement='none'; SET log_min_error_statement='panic'; SET log_parameter_max_length=0; "
            return run(['docker', 'exec', '-i', DB, 'psql', '-X', '-q', '-A', '-t', '-U', 'vampire', '-d', 'vampiredatabase', '-v', 'ON_ERROR_STOP=1'], prefix + statement)

        def compose(*arguments):
            return run(['sh', str(ROOT / 'scripts/compose-vps.sh'), *arguments])

        def health():
            run(['docker', 'exec', 'vampiredatabase-prod-web-1', 'nginx', '-t'])
            run(['docker', 'exec', 'vampiredatabase-prod-web-1', 'nginx', '-s', 'reload'])
            for attempt in range(60):
                result = subprocess.run(['docker', 'exec', 'vampiredatabase-prod-web-1', 'wget', '-q', '-O', '/dev/null', 'http://127.0.0.1/api/health'], capture_output=True)
                if result.returncode == 0:
                    return
                time.sleep(1)
            raise RuntimeError('Application readiness failed')

        def backup():
            compose('exec', '-T', 'backup', '/opt/vampiredatabase/backup/run-backup.sh')

        def change_password(verifier):
            if not re.fullmatch(r'(SCRAM-SHA-256\$[^\s\']+|md5[a-f0-9]{32})', verifier):
                raise RuntimeError('Invalid verifier')
            sql("ALTER ROLE vampire PASSWORD '" + verifier + "';")

        try:
            binding = json.loads(run(['docker', 'inspect', DB, '--format', '{{json .HostConfig.PortBindings}}']))
            if binding != {'5432/tcp': [{'HostIp': '127.0.0.1', 'HostPort': '15432'}]}:
                raise RuntimeError('Unexpected database binding; refusing changes')
            if sql("SELECT current_database();") != 'vampiredatabase':
                raise RuntimeError('Wrong database')
            if (capsule / 'original.env').exists() and (capsule / 'original-verifier.txt').exists():
                # Resume a disconnected/interrupted attempt from a matched credential/config.
                stage = 'interrupted-operation recovery'
                compose('stop', 'api', 'backup')
                atomic_environment(ROOT / '.env', (capsule / 'original.env').read_bytes())
                change_password((capsule / 'original-verifier.txt').read_text())
                compose('up', '-d', '--no-build', '--no-deps', '--force-recreate', 'api', 'backup')
            health()
            stage = 'recovery snapshot'
            backup()
            if not (capsule / 'original-verifier.txt').exists():
                private_write('original.env', (ROOT / '.env').read_text())
                private_write('original-roles.sql', run(['docker', 'exec', DB, 'pg_dumpall', '-U', 'vampire', '--roles-only']))
                private_write('original-verifier.txt', sql("SELECT rolpassword FROM pg_authid WHERE rolname='vampire';"))
            stage = 'database access setup'
            sql(payload['setupSql'])
            stage = 'personal credentials'
            sql('BEGIN;\n' + '\n'.join(payload['personalSql']) + '\nCOMMIT;')
            stage = 'application password rotation'
            rotate(ROOT / '.env', (capsule / 'original-verifier.txt').read_text(),
                   payload['application']['password'], payload['application']['verifier'],
                   lambda: compose('stop', 'api', 'backup'), change_password,
                   lambda: compose('up', '-d', '--no-build', '--no-deps', '--force-recreate', 'api', 'backup'), health, backup,
                   original_environment=(capsule / 'original.env').read_bytes())
            stage = 'final verification'
            after = json.loads(run(['docker', 'inspect', DB, '--format', '{{json .HostConfig.PortBindings}}']))
            if after != binding:
                raise RuntimeError('Unexpected binding change')
            receipt = {'status': 'complete', 'operation': payload['operation'], 'database': 'vampiredatabase',
                       'accounts': ['sethani', 'veerybird'], 'superuser': False, 'applicationPasswordRotated': True,
                       'completedAt': time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()), 'recoveryDirectory': str(capsule)}
            private_write('receipt.json', json.dumps(receipt))
            print(json.dumps(receipt))
        except Exception as error:
            print(json.dumps({'status': 'failed', 'stage': stage, 'message': str(error), 'recoveryDirectory': str(capsule)}))
            sys.exit(1)


if __name__ == '__main__':
    main(globals().get('PAYLOAD') or json.load(sys.stdin))
