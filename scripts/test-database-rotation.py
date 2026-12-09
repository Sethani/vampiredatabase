"""Synthetic rollback checks; never imports production credentials or connects anywhere."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('rotation', Path(__file__).with_name('database-access-operator.py'))
rotation = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rotation)


class RotationTest(unittest.TestCase):
    def exercise(self, failure=None):
        with tempfile.TemporaryDirectory(prefix='vampire-password-rotation-test-') as directory:
            environment = Path(directory) / '.env'
            original = b'JWT_KEY_DIRECTORY=unchanged\nPROD_DB_PASSWORD=old-fixture\nTUNNEL_TOKEN=unchanged\n'
            environment.write_bytes(original)
            state = {'password': 'old-verifier', 'running': True, 'failed': False}

            def invoke(stage):
                if stage == failure and not state['failed']:
                    state['failed'] = True
                    raise RuntimeError('synthetic failure')

            def stop():
                state['running'] = False
                invoke('stop')

            def change(verifier):
                state['password'] = verifier
                invoke('password')

            def start():
                invoke('start')
                state['running'] = True

            def health():
                invoke('health')
                self.assertTrue(state['running'])

            def backup():
                invoke('backup')

            if failure:
                with self.assertRaisesRegex(RuntimeError, 'original credential and services restored'):
                    rotation.rotate(environment, 'old-verifier', 'new-fixture', 'new-verifier', stop, change, start, health, backup)
                self.assertEqual(environment.read_bytes(), original)
                self.assertEqual(state['password'], 'old-verifier')
            else:
                rotation.rotate(environment, 'old-verifier', 'new-fixture', 'new-verifier', stop, change, start, health, backup)
                self.assertEqual(state['password'], 'new-verifier')
                self.assertEqual(environment.read_bytes(), original.replace(b'old-fixture', b'new-fixture'))
            self.assertTrue(state['running'])

    def test_success_preserves_other_runtime_values(self):
        self.exercise()

    def test_failure_at_each_stage_restores_credentials_config_and_services(self):
        for stage in ['stop', 'password', 'start', 'health', 'backup']:
            with self.subTest(stage=stage):
                self.exercise(stage)

    def test_interrupted_retry_uses_the_original_matching_environment(self):
        with tempfile.TemporaryDirectory(prefix='vampire-password-rotation-test-') as directory:
            environment = Path(directory) / '.env'
            original = b'PROD_DB_PASSWORD=old-fixture\n'
            environment.write_bytes(b'PROD_DB_PASSWORD=partially-updated-fixture\n')
            changes = []
            def failing_backup():
                raise RuntimeError('synthetic failure')
            with self.assertRaisesRegex(RuntimeError, 'original credential and services restored'):
                rotation.rotate(environment, 'old-verifier', 'new-fixture', 'new-verifier', lambda: None,
                                changes.append, lambda: None, lambda: None, failing_backup,
                                original_environment=original)
            self.assertEqual(environment.read_bytes(), original)
            self.assertEqual(changes[-1], 'old-verifier')


if __name__ == '__main__':
    unittest.main(verbosity=2)
