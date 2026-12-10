"""Explicit PostgreSQL 17 -> 18 operator. CI imports only the synthetic helpers.

No credentials/SQL/log contents are printed. Production is never accessed on import.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import signal
import subprocess
import sys
import time

IMAGE18 = 'postgres:18-alpine@sha256:4239b4eefbca93fc6c8acc998198c6fdccfdf74d1c05f4aebf882998bdc01411'
ROOT = Path('/opt/stacks/vampire-database')
DATABASE = 'vampiredatabase'
DB = 'vampiredatabase-prod-db-1'
VOLUME18 = 'vampiredatabase-prod_postgres18-data'
BINDING = {'5432/tcp': [{'HostIp': '127.0.0.1', 'HostPort': '15432'}]}
SAFE_OPTIONS = '-c role=none -c default_transaction_read_only=off -c TimeZone=UTC -c extra_float_digits=3 -c log_statement=none -c log_min_error_statement=panic -c log_parameter_max_length=0 -c log_parameter_max_length_on_error=0'


def private_write(path, data):
    descriptor = os.open(path, os.O_CREAT | os.O_TRUNC | os.O_WRONLY, 0o600)
    with os.fdopen(descriptor, 'wb') as handle:
        handle.write(data if isinstance(data, bytes) else data.encode())
        handle.flush()
        os.fsync(handle.fileno())


def atomic_environment(path, data):
    temporary = path.with_name('.env.pg-upgrade.tmp')
    private_write(temporary, data)
    os.replace(temporary, path)


def upgraded_environment(original):
    updates = {'POSTGRES_IMAGE': IMAGE18, 'POSTGRES_DATA_VOLUME_NAME': VOLUME18,
               'POSTGRES_DATA_MOUNT': '/var/lib/postgresql',
               'POSTGRES_BACKUP_IMAGE': 'vampiredatabase-prod-backup:pg18'}
    text = original.decode()
    for key, value in updates.items():
        pattern = r'^' + key + r'\s*=.*$'
        if len(re.findall(pattern, text, re.MULTILINE)) > 1:
            raise RuntimeError('Duplicate migration selector')
        if re.search(pattern, text, re.MULTILINE):
            text = re.sub(pattern, key + '=' + value, text, flags=re.MULTILINE)
        else:
            text = text.rstrip('\r\n') + '\n' + key + '=' + value + '\n'
    return text.encode()


def compare_data(before, after):
    for key in ('tables', 'sequences', 'large_objects_sha256'):
        if before[key] != after[key]:
            raise RuntimeError('Restored data mismatch: ' + key)
    if sorted(x.split('|')[0] for x in before['extensions']) != sorted(x.split('|')[0] for x in after['extensions']):
        raise RuntimeError('Extension inventory mismatch')


def coordinated_cutover(prepare, switch, validate, rollback, open_traffic):
    """No automatic rollback after public writes may have resumed."""
    try:
        prepare()
        switch()
        validate()
    except Exception:
        rollback()
        raise
    open_traffic()


class Engine:
    def __init__(self, root, capsule):
        self.root, self.capsule = Path(root), Path(capsule)
        self.stage = 'preflight'

    def run(self, args, data=None, output=None, timeout=300, env=None):
        with (open(output, 'wb') if output else open(os.devnull, 'wb')) as target:
            result = subprocess.run(args, cwd=self.root, input=data,
                                    stdout=target if output else subprocess.PIPE,
                                    stderr=subprocess.PIPE, timeout=timeout, env=env)
        if result.returncode:
            private_write(self.capsule / 'private-error.log', result.stderr)
            raise RuntimeError('Command failed at ' + self.stage)
        return result.stdout.decode().strip() if not output else ''

    def sql(self, container, statement, database=DATABASE):
        return self.run(['docker', 'exec', '-i', '-e', 'PGOPTIONS=' + SAFE_OPTIONS, container,
                         'psql', '-X', '-qAt', '-v', 'ON_ERROR_STOP=1', '-U', 'vampire', '-d', database], statement.encode())

    def ready(self, container):
        for attempt in range(90):
            result = subprocess.run(['docker', 'exec', container, 'pg_isready', '-h', '127.0.0.1', '-U', 'vampire'], capture_output=True)
            if result.returncode == 0:
                return
            time.sleep(1)
        raise RuntimeError('Database readiness timeout')

    def create(self, container, image, volume=None):
        mount = '/var/lib/postgresql' if image.startswith('postgres:18') else '/var/lib/postgresql/data'
        args = ['docker', 'run', '-d', '--name', container, '--network', 'none']
        args += ['--mount', 'type=volume,source=' + volume + ',target=' + mount] if volume else ['--tmpfs', mount]
        env = dict(os.environ, POSTGRES_PASSWORD=secrets.token_urlsafe(32))
        self.run(args + ['-e', 'POSTGRES_USER=vampire', '-e', 'POSTGRES_DB=postgres',
                         '-e', 'POSTGRES_PASSWORD', '-e', 'POSTGRES_INITDB_ARGS=--auth-host=scram-sha-256', image], env=env)
        self.ready(container)

    def snapshot(self, container):
        self.stage = 'private logical snapshot'
        databases = self.databases(container)
        private_write(self.capsule / 'databases.json', json.dumps(databases))
        for index, database in enumerate(databases):
            dump = self.capsule / ('database-' + str(index) + '.dump')
            private_write(dump, b'')
            self.run(['docker', 'exec', '-e', 'PGOPTIONS=' + SAFE_OPTIONS, container,
                      'pg_dump', '-U', 'vampire', '-d', database, '-Fc', '--create'], output=dump)
        roles = self.run(['docker', 'exec', '-e', 'PGOPTIONS=' + SAFE_OPTIONS, container,
                          'pg_dumpall', '-U', 'vampire', '--roles-only'])
        # The fresh cluster already has the same bootstrap role. All ALTER ROLE
        # statements, including its original SCRAM verifier, are retained.
        roles, count = re.subn(r'^CREATE ROLE "?vampire"?;\s*$', '', roles, flags=re.MULTILINE)
        if count != 1:
            raise RuntimeError('Unexpected bootstrap role export')
        private_write(self.capsule / 'roles.sql', roles)

    def restore(self, container):
        self.stage = 'roles and database restore'
        self.sql(container, (self.capsule / 'roles.sql').read_text(), 'postgres')
        databases = json.loads((self.capsule / 'databases.json').read_text())
        for index, database in enumerate(databases):
            self.run(['docker', 'cp', str(self.capsule / ('database-' + str(index) + '.dump')), container + ':/tmp/upgrade.dump'])
            self.run(['docker', 'exec', '-e', 'PGOPTIONS=' + SAFE_OPTIONS, container, 'pg_restore',
                      '--exit-on-error', '--clean', '--if-exists', '--create', '-U', 'vampire',
                      '-d', 'template1' if database == 'postgres' else 'postgres', '/tmp/upgrade.dump'])
        self.run(['docker', 'exec', container, 'rm', '-f', '/tmp/upgrade.dump'])

    def databases(self, container):
        return json.loads(self.sql(container, "SELECT json_agg(datname ORDER BY datname) FROM pg_database WHERE NOT datistemplate;", 'postgres'))

    def fingerprint(self, container, label, database=DATABASE):
        output = self.capsule / (label + '-fingerprint.json')
        def query(statement):
            return self.sql(container, statement, database)
        def copied(statement):
            text = query(statement)
            return (text + '\n').encode() if text else b''
        value = {'tables': {}, 'sequences': {}}
        tables = query("SELECT format('%I.%I',schemaname,tablename) FROM pg_tables WHERE schemaname NOT IN ('pg_catalog','information_schema') ORDER BY 1;").splitlines()
        for table in tables:
            data = copied('COPY (SELECT row_to_json(t)::text FROM ' + table + ' t ORDER BY row_to_json(t)::text COLLATE "C") TO STDOUT;')
            value['tables'][table] = {'rows': int(query('SELECT count(*) FROM ' + table)), 'sha256': hashlib.sha256(data).hexdigest()}
        sequences = query("SELECT format('%I.%I',schemaname,sequencename) FROM pg_sequences WHERE schemaname NOT IN ('pg_catalog','information_schema') ORDER BY 1;").splitlines()
        for sequence in sequences:
            value['sequences'][sequence] = query('SELECT last_value,is_called FROM ' + sequence)
        value['extensions'] = query('SELECT extname,extversion FROM pg_extension ORDER BY extname;').splitlines()
        value['large_objects_sha256'] = hashlib.sha256(copied("COPY (SELECT loid,pageno,encode(data,'hex') FROM pg_largeobject ORDER BY loid,pageno) TO STDOUT;")).hexdigest()
        value['sha256'] = hashlib.sha256(json.dumps(value, sort_keys=True, separators=(',', ':')).encode()).hexdigest()
        private_write(output, json.dumps(value, sort_keys=True))
        return value

    def identities(self, container, database=DATABASE):
        # Includes verifiers only in memory/private comparison; emit only a hash.
        query = """SELECT json_build_object(
          'roles',(SELECT json_agg(r ORDER BY rolname) FROM
            (SELECT rolname,rolsuper,rolinherit,rolcreaterole,rolcreatedb,rolcanlogin,
              rolreplication,rolconnlimit,rolpassword,rolvaliduntil,rolbypassrls,
              (SELECT setconfig FROM pg_db_role_setting WHERE setdatabase=0 AND setrole=a.oid) rolconfig
             FROM pg_authid a WHERE rolname !~ '^pg_') r),
          'memberships',(SELECT json_agg(r ORDER BY role_name,member_name) FROM
            (SELECT role.rolname role_name,member.rolname member_name,grantor.rolname grantor_name,
              m.admin_option,m.inherit_option,m.set_option FROM pg_auth_members m
             JOIN pg_roles role ON role.oid=m.roleid JOIN pg_roles member ON member.oid=m.member
             JOIN pg_roles grantor ON grantor.oid=m.grantor WHERE member.rolname !~ '^pg_') r),
          'settings',(SELECT json_agg(r ORDER BY role_name) FROM
            (SELECT coalesce(rolname,'*') role_name,setconfig FROM pg_db_role_setting s
             LEFT JOIN pg_roles ON oid=setrole WHERE setdatabase=(SELECT oid FROM pg_database WHERE datname=current_database())
             AND setrole<>0) r))::text;"""
        value = json.loads(self.sql(container, query, database))
        for role in value['roles'] or []:
            if role['rolconfig']:
                role['rolconfig'].sort()
        for setting in value['settings'] or []:
            setting['setconfig'].sort()
        return hashlib.sha256(json.dumps(value, sort_keys=True).encode()).hexdigest()

    def ownership(self, container, database=DATABASE):
        query = """SELECT json_build_object(
          'database',(SELECT pg_get_userbyid(datdba) FROM pg_database WHERE datname=current_database()),
          'schemas',(SELECT json_agg(r ORDER BY nspname) FROM
            (SELECT nspname,pg_get_userbyid(nspowner) owner FROM pg_namespace
             WHERE nspname NOT LIKE 'pg_%' AND nspname <> 'information_schema') r),
          'objects',(SELECT json_agg(r ORDER BY schema_name,relname) FROM
            (SELECT n.nspname schema_name,c.relname,c.relkind,pg_get_userbyid(c.relowner) owner,
              (SELECT array_agg(a::text ORDER BY a::text) FROM unnest(c.relacl) a) acl
             FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
             WHERE n.nspname NOT LIKE 'pg_%' AND n.nspname<>'information_schema') r),
          'triggers',(SELECT json_agg(r ORDER BY schema_name,relname,tgname) FROM
            (SELECT n.nspname schema_name,c.relname,t.tgname,t.tgenabled,pg_get_triggerdef(t.oid) definition
             FROM pg_trigger t JOIN pg_class c ON c.oid=t.tgrelid JOIN pg_namespace n ON n.oid=c.relnamespace
             WHERE NOT t.tgisinternal AND n.nspname NOT LIKE 'pg_%') r),
          'events',(SELECT json_agg(r ORDER BY evtname) FROM
            (SELECT evtname,evtevent,evtenabled,evttags,pg_get_userbyid(evtowner) owner FROM pg_event_trigger) r))::text;"""
        return hashlib.sha256(json.dumps(json.loads(self.sql(container, query, database)), sort_keys=True).encode()).hexdigest()

    def audit_probe(self, container):
        self.stage = 'transactional personal audit probe'
        sequence = self.sql(container, "SELECT pg_get_serial_sequence('vd_audit.events','id');")
        if not re.fullmatch(r'[a-z_]+\.[a-z_]+', sequence):
            raise RuntimeError('Unexpected audit identity sequence')
        last, called = self.sql(container, 'SELECT last_value,is_called FROM ' + sequence).split('|')
        statement = """BEGIN;
          SET SESSION AUTHORIZATION sethani; SET ROLE vd_app_admin;
          CREATE TABLE public.pg18_upgrade_probe(id integer PRIMARY KEY, payload text);
          INSERT INTO public.pg18_upgrade_probe VALUES(1,'synthetic migration check');
          RESET ROLE; RESET SESSION AUTHORIZATION;
          SET SESSION AUTHORIZATION veerybird; SET ROLE vd_app_admin;
          ALTER TABLE public.pg18_upgrade_probe ADD COLUMN verified boolean;
          UPDATE public.pg18_upgrade_probe SET verified=true;
          RESET ROLE; RESET SESSION AUTHORIZATION;
          SELECT count(DISTINCT actor) FROM vd_audit.events
            WHERE transaction_id=pg_current_xact_id()::text AND actor IN ('sethani','veerybird');
          ROLLBACK;"""
        try:
            if self.sql(container, statement).strip() != '2':
                raise RuntimeError('Personal attribution probe failed')
        finally:
            # Sequence increments do not roll back. Only isolated staging/fixture
            # databases are probed, so restoring the prior value is race-free.
            self.sql(container, "SELECT setval('" + sequence + "'," + str(int(last)) + ',' + ('true' if called == 't' else 'false') + ');')


def production(mode, operation):
    import fcntl
    signal.signal(signal.SIGHUP, signal.SIG_IGN)
    if not re.fullmatch('[a-f0-9]{32}', operation):
        raise RuntimeError('Invalid operation identifier')
    if not (ROOT / '.vps-active').is_file() or (ROOT / '.env').is_symlink():
        raise RuntimeError('Expected active VPS and regular environment')
    capsule = ROOT / 'secrets' / ('pg18-' + operation)
    capsule.mkdir(mode=0o700, exist_ok=True)
    os.chmod(capsule, 0o700)
    e = Engine(ROOT, capsule)
    def compose(*args):
        return e.run(['sh', str(ROOT / 'scripts/compose-vps.sh'), *args])
    def receipt(status, **extra):
        result = dict(status=status, operation=operation, stage=e.stage,
                      recoveryDirectory=str(capsule), **extra)
        private_write(capsule / 'receipt.json', json.dumps(result))
        print(json.dumps(result), flush=True)
    with (ROOT / '.deploy.lock').open('a') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        if (capsule / 'completed.json').exists():
            print((capsule / 'completed.json').read_text())
            return
        if (capsule / 'cutover-started').exists():
            raise RuntimeError('Interrupted cutover requires recovery review; do not retry blindly')
        version = int(e.sql(DB, 'SHOW server_version_num;')) // 10000
        binding = json.loads(e.run(['docker', 'inspect', DB, '--format', '{{json .HostConfig.PortBindings}}']))
        mounts = json.loads(e.run(['docker', 'inspect', DB, '--format', '{{json .Mounts}}']))
        source_volume = [x['Name'] for x in mounts if x.get('Destination') == '/var/lib/postgresql/data' and x['Type'] == 'volume']
        if version != 17 or binding != BINDING or source_volume != ['vampiredatabase-prod_postgres-data']:
            raise RuntimeError('Unexpected source version, storage or binding')
        if e.sql(DB, "SELECT count(*) FROM pg_roles WHERE rolsuper AND rolname !~ '^pg_' AND rolname <> 'vampire';") != '0':
            raise RuntimeError('Unexpected additional superusers')
        databases = e.databases(DB)
        if DATABASE not in databases or 'postgres' not in databases:
            raise RuntimeError('Expected application and bootstrap databases')
        e.run(['docker', 'pull', IMAGE18])
        if mode == 'preflight':
            receipt('preflight-passed', sourceVersion=17, targetVersion=18)
            return
        old_environment = (ROOT / '.env').read_bytes()
        thaw, freeze, close_access = '', '', ''
        expected_identities, expected_ownership = {}, {}
        for database in databases:
            quoted = '"' + database.replace('"', '""') + '"'
            old_limit = int(e.sql(DB, "SELECT datconnlimit FROM pg_database WHERE datname=current_database();", database))
            old_readonly = e.sql(DB, "SELECT coalesce((SELECT split_part(v,'=',2) FROM pg_db_role_setting s,unnest(setconfig) v WHERE setdatabase=(SELECT oid FROM pg_database WHERE datname=current_database()) AND setrole=0 AND v LIKE 'default_transaction_read_only=%'),'unset');", database)
            if old_readonly not in ('unset', 'off', 'false'):
                raise RuntimeError('Source database already read-only')
            thaw += 'ALTER DATABASE ' + quoted + ' CONNECTION LIMIT ' + str(old_limit) + '; ALTER DATABASE ' + quoted + ' ' + ('RESET default_transaction_read_only;' if old_readonly == 'unset' else "SET default_transaction_read_only='" + old_readonly + "';")
            close_access += 'ALTER DATABASE ' + quoted + ' CONNECTION LIMIT 0;'
            freeze += 'ALTER DATABASE ' + quoted + ' CONNECTION LIMIT 0; ALTER DATABASE ' + quoted + ' SET default_transaction_read_only=on;'
            expected_identities[database] = e.identities(DB, database)
            expected_ownership[database] = e.ownership(DB, database)
        if mode == 'rehearse':
            fixtures = ['vampire-pg18-rehearsal-' + operation[:12], 'vampire-pg17-rehearsal-' + operation[:12]]
            try:
                e.snapshot(DB)
                source_image = e.run(['docker', 'inspect', DB, '--format', '{{.Config.Image}}'])
                # Normalize a source digest-only reference for its PG17 mount layout.
                e.create(fixtures[1], source_image)
                e.restore(fixtures[1])
                e.create(fixtures[0], IMAGE18)
                e.restore(fixtures[0])
                for index, database in enumerate(databases):
                    before, after = e.fingerprint(fixtures[1], 'rehearsal17-' + str(index), database), e.fingerprint(fixtures[0], 'rehearsal18-' + str(index), database)
                    compare_data(before, after)
                    if any(e.identities(fixture, database) != expected_identities[database] for fixture in fixtures):
                        raise RuntimeError('Role/membership/database-login settings mismatch')
                    if any(e.ownership(fixture, database) != expected_ownership[database] for fixture in fixtures):
                        raise RuntimeError('Ownership/grants/audit metadata mismatch')
                after = e.fingerprint(fixtures[0], 'rehearsal18-app')
                e.audit_probe(fixtures[0])
                compare_data(after, e.fingerprint(fixtures[0], 'rehearsal18-after-probe'))
                private_write(capsule / 'rehearsal-passed', IMAGE18)
                receipt('rehearsal-passed', sourceVersion=17, targetVersion=18, tables=len(after['tables']), sequences=len(after['sequences']))
            finally:
                for fixture in fixtures:
                    subprocess.run(['docker', 'rm', '-f', '-v', fixture], capture_output=True)
            return
        if not (capsule / 'rehearsal-passed').exists() or (capsule / 'rehearsal-passed').read_text() != IMAGE18:
            raise RuntimeError('Matching successful rehearsal is required')
        # Fail before any outage if the prepared storage selectors have not been released.
        model = json.loads(compose('config', '--format', 'json'))
        if 'name' not in model['volumes']['postgres-data'] or 'POSTGRES_DATA_MOUNT' not in (ROOT / 'docker-compose.vps.yml').read_text():
            raise RuntimeError('Release the reviewed migration tooling before cutover')
        exists = subprocess.run(['docker', 'volume', 'inspect', VOLUME18], capture_output=True)
        if exists.returncode == 0:
            raise RuntimeError('Target volume already exists; refusing to overwrite it')
        e.run(['docker', 'build', '--build-arg', 'POSTGRES_IMAGE=' + IMAGE18, '-f', 'docker/backup/Dockerfile', '-t', 'vampiredatabase-prod-backup:pg18', '.'])
        private_write(capsule / 'original.env', old_environment)
        private_write(capsule / 'thaw.sql', thaw)
        private_write(capsule / 'cutover-started', str(time.time()))
        stage_container = 'vampire-pg18-stage-' + operation[:12]
        frozen = False
        started = time.monotonic()
        def prepare():
            nonlocal frozen
            e.stage = 'maintenance and source freeze'
            compose('stop', 'web', 'api', 'backup')
            frozen = True
            e.sql(DB, freeze + " SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE backend_type='client backend' AND pid<>pg_backend_pid();")
            e.snapshot(DB)
            before = {database: e.fingerprint(DB, 'cutover17-' + str(index), database) for index, database in enumerate(databases)}
            e.run(['docker', 'volume', 'create', '--label', 'vampire.pg18.operation=' + operation,
                   '--label', 'com.docker.compose.project=vampiredatabase-prod',
                   '--label', 'com.docker.compose.volume=postgres-data', VOLUME18])
            e.create(stage_container, IMAGE18, VOLUME18)
            e.restore(stage_container)
            e.sql(stage_container, thaw)
            for index, database in enumerate(databases):
                compare_data(before[database], e.fingerprint(stage_container, 'cutover18-' + str(index), database))
                if e.identities(stage_container, database) != expected_identities[database]:
                    raise RuntimeError('Role and database-login configuration mismatch')
                if e.ownership(stage_container, database) != expected_ownership[database]:
                    raise RuntimeError('Ownership/grants/audit metadata mismatch')
            e.audit_probe(stage_container)
            compare_data(before[DATABASE], e.fingerprint(stage_container, 'cutover18-after-probe'))
            # Keep personal access closed until the traffic commit point.
            e.sql(stage_container, close_access)
            e.run(['docker', 'stop', '-t', '60', stage_container])
            e.run(['docker', 'rm', stage_container])
        def switch():
            e.stage = 'switch to validated PostgreSQL 18 volume'
            atomic_environment(ROOT / '.env', upgraded_environment(old_environment))
            compose('up', '-d', '--no-build', '--no-deps', '--force-recreate', 'db')
            e.ready(DB)
            if int(e.sql(DB, 'SHOW server_version_num;')) // 10000 != 18:
                raise RuntimeError('Expected PostgreSQL 18')
            if json.loads(e.run(['docker', 'inspect', DB, '--format', '{{json .HostConfig.PortBindings}}'])) != BINDING:
                raise RuntimeError('Loopback binding changed')
        def validate():
            e.stage = 'private API and backup validation'
            compose('up', '-d', '--no-build', '--no-deps', 'api', 'backup')
            for attempt in range(90):
                result = subprocess.run(['docker', 'exec', DB, 'wget', '-q', '-O', '/dev/null', 'http://api:8080/api/health'], capture_output=True)
                if result.returncode == 0:
                    break
                time.sleep(1)
            else:
                raise RuntimeError('Private API readiness failed')
            compose('exec', '-T', 'backup', '/opt/vampiredatabase/backup/run-backup.sh')
        def rollback():
            e.stage = 'rollback to preserved PostgreSQL 17 volume'
            subprocess.run(['docker', 'rm', '-f', stage_container], capture_output=True)
            compose('stop', 'api', 'backup')
            atomic_environment(ROOT / '.env', old_environment)
            compose('up', '-d', '--no-build', '--no-deps', '--force-recreate', 'db')
            e.ready(DB)
            if frozen:
                e.sql(DB, thaw)
            compose('up', '-d', '--no-build', '--no-deps', 'api', 'backup', 'web')
            compose('exec', '-T', 'web', 'nginx', '-s', 'reload')
            receipt('rolled-back', sourceVersion=17)
        def open_traffic():
            e.stage = 'commit and reopen traffic'
            # From here, failures require forward recovery: never discard new writes.
            private_write(capsule / 'traffic-commit', str(time.time()))
            e.sql(DB, thaw)
            compose('up', '-d', '--no-build', '--no-deps', 'web')
            compose('exec', '-T', 'web', 'nginx', '-s', 'reload')
            for attempt in range(60):
                result = subprocess.run(['docker', 'exec', 'vampiredatabase-prod-web-1', 'wget', '-q', '-O', '/dev/null', 'http://127.0.0.1/api/health'], capture_output=True)
                if result.returncode == 0:
                    break
                time.sleep(1)
            else:
                raise RuntimeError('Post-cutover readiness needs attention; PostgreSQL 18 data preserved')
            e.stage = 'complete'
            result = dict(status='complete', operation=operation, sourceVersion=17, targetVersion=18,
                          originalVolume=source_volume[0], activeVolume=VOLUME18, image=IMAGE18,
                          maintenanceSeconds=round(time.monotonic()-started, 1), recoveryDirectory=str(capsule),
                          completedAt=time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()))
            private_write(capsule / 'completed.json', json.dumps(result))
            print(json.dumps(result), flush=True)
        coordinated_cutover(prepare, switch, validate, rollback, open_traffic)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--mode', choices=['preflight', 'rehearse', 'upgrade'], required=True)
    parser.add_argument('--operation', required=True)
    parser.add_argument('--apply-production', action='store_true')
    args = parser.parse_args()
    if args.mode == 'upgrade' and not args.apply_production:
        parser.error('Explicit --apply-production is required')
    try:
        production(args.mode, args.operation)
    except Exception as error:
        # Never echo command output, source SQL or environment data.
        print(json.dumps({'status': 'failed', 'message': str(error)}))
        sys.exit(1)
