"""Synthetic migration/recovery tests. Never calls production()."""
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
import uuid

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location('upgrade', ROOT / 'scripts/postgres-upgrade.py')
upgrade = importlib.util.module_from_spec(spec)
spec.loader.exec_module(upgrade)


class CoordinationTests(unittest.TestCase):
    def test_only_migration_selectors_change(self):
        source = b'PROD_DB_PASSWORD=synthetic-only\nJWT_KEY_DIRECTORY=/private/keys\nOTHER=keep\nPOSTGRES_IMAGE=postgres:17-alpine\n'
        result = upgrade.upgraded_environment(source)
        for line in source.splitlines()[:3]:
            self.assertIn(line, result.splitlines())
        self.assertIn(b'POSTGRES_DATA_MOUNT=/var/lib/postgresql\n', result)
        self.assertEqual(upgrade.upgraded_environment(result), result)
        with self.assertRaises(RuntimeError):
            upgrade.upgraded_environment(source + b'POSTGRES_IMAGE=duplicate\n')

    def test_failure_at_each_precommit_stage_rolls_back(self):
        for failed in ('prepare', 'switch', 'validate'):
            events = []
            def action(name):
                def work():
                    events.append(name)
                    if name == failed:
                        raise RuntimeError('synthetic failure')
                return work
            with self.assertRaises(RuntimeError):
                upgrade.coordinated_cutover(*(action(name) for name in ('prepare','switch','validate','rollback','open')))
            self.assertEqual(events[-1], 'rollback')
            self.assertNotIn('open', events)

    def test_success_and_postcommit_failure_do_not_roll_back(self):
        events = []
        upgrade.coordinated_cutover(*(lambda name=name: events.append(name) for name in ('prepare','switch','validate','rollback','open')))
        self.assertEqual(events, ['prepare','switch','validate','open'])
        events.clear()
        def fail_open():
            events.append('open')
            raise RuntimeError('synthetic postcommit failure')
        with self.assertRaises(RuntimeError):
            upgrade.coordinated_cutover(*(lambda name=name: events.append(name) for name in ('prepare','switch','validate','rollback')), fail_open)
        self.assertNotIn('rollback', events)

    def test_mismatch_refuses_cutover(self):
        before = dict(tables={'app': {'rows': 1}}, sequences={'app_id': '1|t'}, large_objects_sha256='same', extensions=['pgcrypto|1.3'])
        after = dict(before, extensions=['pgcrypto|1.4'])
        upgrade.compare_data(before, after)
        with self.assertRaises(RuntimeError):
            upgrade.compare_data(before, dict(after, tables={'app': {'rows': 0}}))


def docker_rehearsal():
    suffix = uuid.uuid4().hex[:12]
    source, target = 'vampire-upgrade-test17-' + suffix, 'vampire-upgrade-test18-' + suffix
    with tempfile.TemporaryDirectory(prefix='vampire-upgrade-synthetic-') as directory:
        e = upgrade.Engine(ROOT, Path(directory))
        try:
            e.create(source, 'postgres:17-alpine')
            e.sql(source, 'CREATE DATABASE vampiredatabase;', 'postgres')
            migrations = ROOT / 'src/main/resources/db/migration/schema'
            for path in sorted(migrations.glob('*.sql'), key=lambda p: int(re.match(r'V(\d+)', p.name)[1])):
                e.sql(source, path.read_text())
            e.sql(source, (ROOT / 'scripts/database-access.sql').read_text())
            e.sql(source, "ALTER ROLE sethani LOGIN PASSWORD 'synthetic-only'; ALTER ROLE veerybird LOGIN PASSWORD 'synthetic-only'; SET ROLE vd_app_admin; CREATE TABLE public.upgrade_fixture(id serial PRIMARY KEY,payload text); INSERT INTO public.upgrade_fixture(payload) VALUES('synthetic upgrade data');")
            before, identities, ownership = e.fingerprint(source, 'source'), e.identities(source), e.ownership(source)
            e.snapshot(source)
            e.create(target, upgrade.IMAGE18)
            e.restore(target)
            after = e.fingerprint(target, 'target')
            upgrade.compare_data(before, after)
            assert identities == e.identities(target), 'Role/verifier/membership/database-role settings mismatch'
            assert ownership == e.ownership(target), 'Ownership/grants/trigger metadata mismatch'
            e.audit_probe(target)
            upgrade.compare_data(after, e.fingerprint(target, 'target-after-probe'))
            assert int(e.sql(target, 'SHOW server_version_num;')) // 10000 == 18
            for person in ('sethani', 'veerybird'):
                result = e.run(['docker','exec','-e','PGPASSWORD=synthetic-only',target,'psql','-X','-qAt','-h','127.0.0.1','-U',person,'-d','vampiredatabase','-c','SELECT session_user || \'/\' || current_user;'])
                assert result == person + '/vd_app_admin', 'Personal authentication/default owner mismatch'
            print('PASS: PostgreSQL 17 -> 18 logical restore preserves data, sequences, verifiers, role settings, ownership, grants and personal auditing.')
        except Exception:
            error_file = Path(directory) / 'private-error.log'
            if error_file.exists():
                # Synthetic fixture only; never run this harness on production.
                print(re.sub(r'SCRAM-SHA-256\$[^\s\x27]+', '[removed]', error_file.read_text(errors='replace'))[-4000:])
            raise
        finally:
            for container in (source, target):
                assert re.fullmatch(r'vampire-upgrade-test(?:17|18)-[a-f0-9]{12}', container)
                subprocess.run(['docker','rm','-f','-v',container],capture_output=True)


if __name__ == '__main__':
    docker = '--docker' in sys.argv
    if docker:
        sys.argv.remove('--docker')
    result = unittest.main(exit=False)
    if not result.result.wasSuccessful():
        sys.exit(1)
    if docker:
        docker_rehearsal()
