"""Synthetic pin, journal and real Linux lock tests. Never reads production .env."""
import copy
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from unittest.mock import patch, MagicMock

import cloudflared_pin as pin
import cloudflared_maintenance as maintenance
import deploy_runtime as runtime
import release_assets
import test_ci_policy

ROOT = Path(__file__).resolve().parents[1]
PIN = 'cloudflare/cloudflared@sha256:' + '1' * 64
OTHER = 'cloudflare/cloudflared:2026.12.2@sha256:' + '2' * 64
OP = 'a' * 12 + '-' + 'b' * 12


class PinTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.file = Path(self.temp.name) / '.env'

    def test_digest_only_versioned_absent_and_crlf(self):
        for value in [PIN, OTHER]:
            self.file.write_bytes(('UNRELATED=keep\r\nCLOUDFLARED_IMAGE=' + value + '\r\n').encode())
            before = self.file.read_bytes()
            self.assertEqual(value, pin.read(self.file))
            self.assertEqual(before, self.file.read_bytes())
        self.file.write_text('# CLOUDFLARED_IMAGE=ignored\nUNRELATED=keep\n')
        self.assertEqual('', pin.read(self.file))

    def test_ambiguous_mutable_and_nonofficial_values_fail_without_echo(self):
        invalid = ['', 'latest', 'cloudflare/cloudflared:2026.12.2',
                   'other/cloudflared@sha256:' + '1' * 64, PIN + ' # comment',
                   '"' + PIN + '"', '${PRIVATE_VALUE}', PIN.upper()]
        for value in invalid:
            self.file.write_text('CLOUDFLARED_IMAGE=' + value + '\n')
            with self.assertRaises(ValueError): pin.read(self.file)
            result = subprocess.run([os.sys.executable, str(ROOT / 'scripts/cloudflared_pin.py'), str(self.file)], capture_output=True, text=True)
            self.assertNotEqual(0, result.returncode)
            self.assertEqual('', result.stdout)
            self.assertEqual('Invalid cloudflared maintenance configuration\n', result.stderr)
        for text in ['CLOUDFLARED_IMAGE='+PIN+'\nCLOUDFLARED_IMAGE='+OTHER,
                     'export CLOUDFLARED_IMAGE='+PIN, ' CLOUDFLARED_IMAGE='+PIN,
                     'CLOUDFLARED_IMAGE: '+PIN, 'CLOUDFLARED_IMAGE ='+PIN]:
            self.file.write_text(text)
            with self.assertRaises(ValueError): pin.read(self.file)

    @unittest.skipUnless(os.name == 'posix' and shutil.which('sh'), 'POSIX wrapper fixture')
    def test_real_wrapper_file_beats_shell_and_absence_ignores_shell(self):
        root = Path(self.temp.name)
        scripts = root / 'scripts'; scripts.mkdir()
        for name in ['compose-vps.sh', 'cloudflared_pin.py']:
            shutil.copyfile(ROOT / 'scripts' / name, scripts / name)
        binaries = root / 'bin'; binaries.mkdir()
        docker = binaries / 'docker'
        docker.write_text('#!/bin/sh\nprintf "%s\\n" "${CLOUDFLARED_IMAGE-unset}" "$@"\n')
        docker.chmod(0o755)
        env = dict(os.environ, PATH=str(binaries)+os.pathsep+os.environ['PATH'], CLOUDFLARED_IMAGE=OTHER)
        for text, expected in [('CLOUDFLARED_IMAGE='+PIN+'\n', PIN), ('UNRELATED=keep\n', 'unset')]:
            self.file.write_text(text)
            output = subprocess.check_output(['sh', str(scripts/'compose-vps.sh'), 'config', '--quiet'], env=env, text=True)
            self.assertEqual(expected, output.splitlines()[0])
            self.assertIn('vampiredatabase-prod', output)
            self.assertEqual(text, self.file.read_text())
        self.file.write_text('CLOUDFLARED_IMAGE=synthetic-secret-invalid\n')
        result = subprocess.run(['sh', str(scripts/'compose-vps.sh'), 'config'], env=env, capture_output=True, text=True)
        self.assertNotEqual(0, result.returncode)
        self.assertEqual('', result.stdout)
        self.assertNotIn('synthetic-secret-invalid', result.stderr)


class JournalTest(test_ci_policy.Repository):
    def setUp(self):
        super().setUp()
        self.sha = self.base
        self.marker = {'sha': self.sha, 'operation': OP, 'active_digest': 'digest'}
        self.data = self.root / 'data'; self.data.mkdir()
        self.operations = self.data / 'deployment-operations'; self.operations.mkdir()
        self.directory = self.operations / OP; self.directory.mkdir()
        self.put(self.directory/'plan.json', dict(self.marker, phase='complete'))
        self.put(self.root/runtime.ACTIVE, {'x-vampire-deployment': {'operation': OP, 'sha': self.sha}, 'services': {'web': {}}})

    def put(self, path, value):
        path.write_text(json.dumps(value))

    def test_settled_success_is_read_only(self):
        before = {p: p.read_bytes() for p in self.data.rglob('*') if p.is_file()}
        maintenance.settled(self.root, self.marker)
        self.assertEqual(before, {p: p.read_bytes() for p in self.data.rglob('*') if p.is_file()})

    def test_failed_or_interrupted_operations_block_even_when_not_active(self):
        extra = self.operations / ('c'*12+'-'+'d'*12); extra.mkdir()
        for phase in [None, 'activating', 'attesting', 'frontend-restored-after-failure', 'frontend-activating']:
            p = extra/'plan.json'
            if phase: self.put(p, {'operation': extra.name, 'phase': phase})
            elif p.exists(): p.unlink()
            with self.assertRaises(ValueError): maintenance.settled(self.root, self.marker)

    def test_bad_selectors_missing_plan_and_corrupt_evidence_block(self):
        p = self.root/runtime.ACTIVE
        original = p.read_bytes()
        self.put(p, {'x-vampire-deployment': {'operation': OP, 'sha': self.sha}, 'services': {'cloudflared': {}}})
        with self.assertRaises(ValueError): maintenance.settled(self.root, self.marker)
        p.write_bytes(original)
        (self.directory/'plan.json').write_text('not json')
        with self.assertRaises(ValueError): maintenance.settled(self.root, self.marker)

    def test_pending_recovery_and_different_retry_stay_blocked(self):
        with self.assertRaises(RuntimeError):
            with runtime.maintenance_activity(self.root, 'recover-api', self.sha):
                raise RuntimeError('interrupted')
        with self.assertRaises(ValueError): maintenance.settled(self.root, self.marker)
        with self.assertRaises(ValueError):
            with runtime.maintenance_activity(self.root, 'deploy', self.sha): pass
        with runtime.maintenance_activity(self.root, 'recover-api', self.sha): pass
        maintenance.settled(self.root, self.marker)

    def test_unconsumed_bootstrap_blocks_but_verified_historical_bootstrap_does_not(self):
        op = 'c'*12+'-'+'d'*12; directory = self.operations/op; directory.mkdir()
        previous = directory/'previous-marker.json'; previous.write_bytes(b'old attestation')
        bootstrap = {'operation': op, 'target': self.sha, 'previous_marker_digest': release_assets.digest(previous.read_bytes())}
        self.put(self.root/runtime.BOOTSTRAP, bootstrap)
        maintenance.settled(self.root, self.marker)
        with self.assertRaises(ValueError): maintenance.settled(self.root, dict(self.marker, operation=op))
        previous.write_bytes(b'changed')
        with self.assertRaises(ValueError): maintenance.settled(self.root, self.marker)

    def test_preflight_validates_attestation_health_pin_and_database_without_mutation(self):
        self.git('checkout', '-qb', 'production')
        (self.root/'.vps-active').touch()
        (self.root/'.env').write_text('CLOUDFLARED_IMAGE='+PIN+'\n')
        self.put(self.root/runtime.state.MARKER, self.marker)
        backend = MagicMock(root=self.root)
        containers = {r: {'id': r, 'index': r+'-index', 'running': True} for r in (*runtime.state.ROLES, 'cloudflared')}
        backend.containers.return_value = containers
        backend.run.return_value = json.dumps([{'State': {'Health': {'Status': 'healthy'}}}]).encode()
        backend.compose.return_value = json.dumps({'services': {'cloudflared': {'image': PIN}}}).encode()
        with patch('cloudflared_maintenance.state.attested') as attested, \
             patch('cloudflared_maintenance.images.inspect', return_value={'Id': 'cloudflared-index'}), \
             patch('cloudflared_maintenance.runtime.database_api') as database:
            self.assertTrue(maintenance.check(backend)['eligible'])
            attested.assert_called_once()
            database.assert_called_once_with(backend.compose)
            containers['api']['running'] = False
            with self.assertRaises(ValueError): maintenance.check(backend)
            containers['api']['running'] = True
            backend.run.return_value = json.dumps([{'State': {'Health': {'Status': 'unhealthy'}}}]).encode()
            with self.assertRaises(ValueError): maintenance.check(backend)
            backend.run.return_value = json.dumps([{'State': {}}]).encode()
            backend.compose.return_value = json.dumps({'services': {'cloudflared': {'image': OTHER}}}).encode()
            with self.assertRaises(ValueError): maintenance.check(backend)
        self.assertTrue(all(call.args[0][0] != 'up' for call in backend.compose.call_args_list))

    @unittest.skipUnless(os.name == 'posix', 'real Linux flock required')
    def test_maintenance_lock_blocks_deployment_and_survives_helper_exit(self):
        import fcntl
        with (self.root/'.deploy.lock').open('a') as lock:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            script = 'import sys;sys.path.insert(0,sys.argv[1]);import deploy_runtime as r;\nwith r.locked(sys.argv[2]): pass'
            args = [os.sys.executable, '-c', script, str(ROOT/'scripts'), str(self.root)]
            self.assertNotEqual(0, subprocess.run(args, capture_output=True).returncode)
            script = 'import sys;sys.path.insert(0,sys.argv[1]);import cloudflared_maintenance as m;\nwith m.inherited_lock(sys.argv[2],int(sys.argv[3])): pass'
            result = subprocess.run([os.sys.executable, '-c', script, str(ROOT/'scripts'), str(self.root), str(lock.fileno())], pass_fds=(lock.fileno(),), capture_output=True)
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertNotEqual(0, subprocess.run(args, capture_output=True).returncode)
        self.assertEqual(0, subprocess.run(args, capture_output=True).returncode)


if __name__ == '__main__':
    unittest.main()
