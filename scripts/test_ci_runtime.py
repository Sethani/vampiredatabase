"""Synthetic deployment/recovery state machine, immutable assets and receipt tests."""
import copy
import io
import json
from pathlib import Path
import tarfile
import tempfile
from unittest.mock import patch
import unittest

import deploy_runtime as runtime
import deployment_checks as checks
import deployment_images as images
import deployment_receipt as receipt
import deployment_state as state
import release_assets as assets
from repository_policy import policy_digest
from test_ci_policy import Repository


def identity(digit):
    return {'index': 'sha256:' + digit * 64, 'platform_manifest': 'sha256:' + digit * 64,
            'configuration': 'sha256:' + digit * 64, 'platform': 'linux/amd64'}


class ImageIdentityTest(unittest.TestCase):
    def test_index_platform_and_configuration_are_distinct(self):
        root = {'Id': identity('1')['index']}
        selected = {'Id': identity('2')['index'], 'Descriptor': {'digest': identity('2')['index']}, 'Os': 'linux', 'Architecture': 'amd64'}
        with patch('deployment_images.inspect', side_effect=[root, selected]), \
             patch('deployment_images.configuration_digest', return_value=identity('3')['index']):
            value = images.identity('synthetic')
        self.assertEqual(identity('1')['index'], value['index'])
        self.assertEqual(identity('2')['index'], value['platform_manifest'])
        self.assertEqual(identity('3')['index'], value['configuration'])
        self.assertTrue(images.same_platform(value, dict(value, index=identity('4')['index'])))
        self.assertFalse(images.same_platform(value, dict(value, configuration=identity('4')['index'])))
        self.assertFalse(images.same_platform({}, {}))

    def test_missing_image_refuses_retention_before_mutation(self):
        with patch('deployment_images.identity', side_effect=ValueError('missing')), patch('deployment_images.command') as command:
            with self.assertRaises(ValueError): images.retain('sha256:missing', 'synthetic-recovery')
            command.assert_not_called()

    def test_configuration_hash_is_verified_inside_a_local_stream(self):
        config = b'{"architecture":"amd64","os":"linux"}'
        digest = assets.digest(config)
        def stream(corrupt=False):
            data = io.BytesIO()
            with tarfile.open(fileobj=data, mode='w') as archive:
                for name, body in [('manifest.json', json.dumps([{'Config': 'blobs/sha256/' + digest}]).encode()),
                                   ('blobs/sha256/' + digest, b'wrong' if corrupt else config)]:
                    member = tarfile.TarInfo(name); member.size = len(body); archive.addfile(member, io.BytesIO(body))
            data.seek(0)
            return data
        for corrupt in (False, True):
            with patch('deployment_images.subprocess.Popen') as constructor:
                process = constructor.return_value; process.stdout = stream(corrupt); process.wait.return_value = 0; process.poll.return_value = 0
                if corrupt:
                    with self.assertRaises(ValueError): images.configuration_digest('synthetic')
                else:
                    self.assertEqual('sha256:' + digest, images.configuration_digest('synthetic'))
                self.assertEqual(['docker', 'image', 'save', 'synthetic'], constructor.call_args.args[0])


class AssetTest(Repository):
    def test_asset_compilation_preserves_non_utf8_legacy_bytes(self):
        path = self.root / 'frontend/js/legacy.js'; path.parent.mkdir(parents=True)
        path.write_bytes(b'// legacy \x97\nimport "/js/helper.js";')
        self.git('add', '.'); self.git('commit', '-qm', 'synthetic legacy text')
        manifest = assets.build(self.root, self.git('rev-parse', 'HEAD'), self.root / 'output')
        result = (self.root / 'output' / manifest['tree'] / 'js/legacy.js').read_bytes()
        self.assertIn(b'\x97', result)
        self.assertIn(b'/assets/' + manifest['tree'].encode() + b'/js/helper.js', result)

    def fixture(self):
        self.change('frontend/login.html', '<script type="module" src="/js/login.js"></script><link href="/css/site.css">')
        self.change('frontend/js/login.js', 'import "/js/helper.js";const css=`/css/theme-${name}.css`;')
        self.change('frontend/js/helper.js', 'fetch("/api/me");const badge="/badges/synthetic.png";')
        self.change('frontend/css/site.css', 'p{background:url(/favicon/original.svg)}')
        self.change('frontend/favicon/original.svg', '<svg>synthetic original favicon</svg>')
        sha = self.change('frontend/badges/excluded.svg', '<svg>synthetic excluded private asset</svg>')
        store = self.root / 'output'
        manifest = assets.build(self.root, sha, store)
        return manifest, store / manifest['tree']

    def test_transitive_imports_css_and_favicon_are_versioned_but_badges_and_api_are_not(self):
        manifest, directory = self.fixture()
        prefix = '/assets/' + manifest['tree']
        self.assertIn(prefix + '/js/login.js', (directory / 'login.html').read_text())
        self.assertIn(prefix + '/js/helper.js', (directory / 'js/login.js').read_text())
        self.assertIn(prefix + '/css/theme-${name}.css', (directory / 'js/login.js').read_text())
        self.assertIn(prefix + '/favicon/original.svg', (directory / 'css/site.css').read_text())
        self.assertIn('"/api/me"', (directory / 'js/helper.js').read_text())
        self.assertIn('"/badges/synthetic.png"', (directory / 'js/helper.js').read_text())
        self.assertEqual('<svg>synthetic original favicon</svg>', (directory / 'favicon/original.svg').read_text())
        self.assertFalse((directory / 'badges').exists())
        self.assertEqual(manifest, assets.build(self.root, self.git('rev-parse', 'HEAD'), directory.parent))

    def test_stale_canonical_js_cannot_poison_versioned_imports_and_stale_versioned_response_fails(self):
        manifest, directory = self.fixture()
        def fetch(path):
            relative = path.split('/assets/' + manifest['tree'] + '/', 1)[-1].lstrip('/')
            return (directory / relative).read_bytes()
        self.assertEqual(len(manifest['files']), assets.verify_public(manifest, 'synthetic', fetch)['verified_files'])
        with self.assertRaises(ValueError): assets.verify_public(manifest, 'synthetic', lambda _: b'stale HTML or JS')
        (directory / 'js/helper.js').write_text('tampered')
        with self.assertRaises(ValueError): assets.verify_local(directory, manifest)
        with self.assertRaises(ValueError): assets.build(self.root, self.git('rev-parse', 'HEAD'), directory.parent)


class ReceiptTest(Repository):
    def setUp(self):
        super().setUp()
        base = self.change('.github/ci-security.json', json.dumps({'gate_app_id': 90001, 'approval_actors': ['Owner']}))
        head = self.change('frontend/login.html', 'synthetic app')
        tree = self.git('rev-parse', head + '^{tree}')
        self.sha = self.git('commit-tree', tree, '-p', base, '-p', head, '-m', 'approved release')
        self.value = {'version': 1, 'repository': receipt.REPOSITORY, 'source_sha': self.sha, 'tree': tree,
                      'policy': policy_digest(self.root, self.sha), 'app_id': 90001, 'deployment_run': 10, 'ci_run': 11,
                      'mode': 'automatic', 'release_pr': 12, 'base_sha': base, 'head_sha': head, 'owner_actor': 'Owner'}

    def test_caller_receipt_binds_source_provider_run_and_merge_association(self):
        self.assertEqual(self.value, receipt.validate(self.root, self.value, self.sha))
        for key, value in [('repository', 'foreign/repo'), ('app_id', 15368), ('tree', 'f' * 40), ('policy', 'e' * 64),
                           ('source_sha', 'a' * 40), ('head_sha', 'a' * 40), ('owner_actor', 'Delegate'),
                           ('ci_run', 0), ('deployment_run', True), ('mode', 'unknown')]:
            with self.subTest(key=key), self.assertRaises(ValueError): receipt.validate(self.root, dict(self.value, **{key: value}), self.sha)


class ReadinessTest(unittest.TestCase):
    def test_static_health_cannot_hide_dns_or_api_database_failures(self):
        calls = []
        def compose(args, **kw):
            calls.append(args)
            return b'127.0.0.2 db' if 'getent' in args else b'[{"translationKey":"synthetic"}]'
        self.assertTrue(checks.database_api(compose, attempts=1, pause=lambda _: None))
        self.assertTrue(any('getent' in c for c in calls))
        self.assertTrue(all('/api/health' not in ' '.join(c) for c in calls))
        for output in (b'{"message":"database unavailable"}', b'[]', b'not JSON'):
            with self.assertRaises(ValueError): checks.database_api(lambda *a, **k: output, attempts=1, pause=lambda _: None)
        with self.assertRaises(ValueError): checks.database_api(lambda *a, **k: (_ for _ in ()).throw(ValueError('DNS')), attempts=2, pause=lambda _: None)


class FakeBackend:
    def __init__(self, root):
        self.root = root; self.events = []; self.steps = 0
        self.old = {r: {'id': r + '-old', 'index': identity(str(i + 1))['index'], 'running': True, 'mounts': []}
                    for i, r in enumerate((*state.ROLES, 'cloudflared'))}
        self.roles = {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}
        self.roles['api'] = identity('6'); self.roles['backup'] = identity('7')
        self.new = copy.deepcopy(self.old)
        for r in ('api', 'backup', 'web'): self.new[r].update(id=r + '-new', index=self.roles[r]['index'])

    def preflight(self, sha): self.events.append('preflight')
    def containers(self): return copy.deepcopy(self.new if self.steps else self.old)
    def run(self, args, **kw): self.events.append('run:' + args[0]); return b''
    def model(self): return {'services': {r: {'image': r} for r in state.ROLES}}
    def build(self, role, *args): self.events.append('build:' + role); return self.roles[role]
    def compose(self, args, **kw):
        self.events.append('compose:' + ' '.join(args))
        if args[0] == 'up': self.steps += 1
        return b''


class DeploymentFlowTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.environment = b'UNRELATED=keep\r\nCLOUDFLARED_IMAGE=cloudflare/cloudflared@sha256:' + b'1' * 64 + b'\r\n'
        (self.root / '.env').write_bytes(self.environment)
        self.backend = FakeBackend(self.root)
        self.original = json.dumps({'version': 1, 'sha': 'f' * 40, 'images': {r: self.backend.old[r]['index'] for r in state.ROLES}})
        (self.root / state.MARKER).write_text(self.original)
        self.sha = 'a' * 40; self.manifest = {'version': 1, 'tree': 'b' * 40, 'files': {}}
        patches = [patch('deploy_runtime.validate'), patch('deploy_runtime.state.attested'),
                   patch('deploy_runtime.retain_current', side_effect=self.retain),
                   patch('deploy_runtime.image.identity', side_effect=lambda r: self.backend.roles[r]),
                   patch('deploy_runtime.image.retain', side_effect=lambda r, tag: {**self.backend.roles[r], 'retained_tag': tag}),
                   patch('deploy_runtime.release_assets.build', return_value=self.manifest),
                   patch('deploy_runtime.database_api', side_effect=lambda _: self.backend.events.append('deep-ready')),
                   patch('deploy_runtime.release_assets.verify_public', side_effect=lambda _: self.backend.events.append('public-ready')),
                   patch('deploy_runtime.state.write', side_effect=lambda *a: self.backend.events.append('marker'))]
        for p in patches: p.start(); self.addCleanup(p.stop)

    def tearDown(self):
        self.assertEqual(self.environment, (self.root / '.env').read_bytes())

    def retain(self, *args): self.backend.events.append('retain-before-build'); return {}
    def deploy(self): return runtime.deploy(self.backend, self.sha, {'tree': self.manifest['tree']})

    def test_success_orders_retention_pins_and_deep_acceptance_before_marker(self):
        self.assertTrue(self.deploy()['attested'])
        events = self.backend.events
        self.assertLess(events.index('retain-before-build'), events.index('build:api'))
        self.assertLess(events.index('deep-ready'), events.index('marker'))
        self.assertLess(events.index('public-ready'), events.index('marker'))
        active = json.loads((self.root / runtime.ACTIVE).read_text())
        self.assertEqual(self.backend.roles['api']['index'], active['services']['api']['image'])
        self.assertEqual('never', active['services']['api']['pull_policy'])
        self.assertNotIn('db', active['services'])

    def test_dns_database_or_stale_public_response_never_rewrites_attestation(self):
        for target in ('database_api', 'release_assets.verify_public'):
            # Each scenario starts from a known previous runtime.
            self.backend.steps = 0
            if (self.root / runtime.ACTIVE).exists(): (self.root / runtime.ACTIVE).unlink()
            with self.subTest(target=target), patch('deploy_runtime.' + target, side_effect=ValueError('synthetic failure')):
                with self.assertRaises(ValueError): self.deploy()
                self.assertNotIn('marker', self.backend.events)
                self.assertEqual(self.original, (self.root / state.MARKER).read_text())

    def test_failed_public_acceptance_resumes_verified_pins_without_rebuilding_or_adopting_unknown_images(self):
        with patch('deploy_runtime.release_assets.verify_public', side_effect=ValueError('temporary delivery failure')):
            with self.assertRaises(ValueError): self.deploy()
        builds = self.backend.events.count('build:api')
        result = self.deploy()
        self.assertTrue(result['attested'])
        self.assertEqual(builds, self.backend.events.count('build:api'))
        self.assertEqual(1, self.backend.events.count('marker'))

    def test_out_of_band_running_image_is_not_silently_adopted(self):
        self.backend.old['api']['index'] = identity('9')['index']
        with self.assertRaises(ValueError): self.deploy()
        self.assertNotIn('retain-before-build', self.backend.events)
        self.assertNotIn('marker', self.backend.events)

    def test_actual_image_mismatch_or_database_recreation_refuses_success(self):
        self.backend.new['api']['index'] = identity('9')['index']
        with self.assertRaises(ValueError): self.deploy()
        self.assertNotIn('marker', self.backend.events)
        (self.root / runtime.ACTIVE).unlink()
        self.backend.new = copy.deepcopy(self.backend.old); self.backend.new['db']['id'] = 'changed-db'
        with self.assertRaises(ValueError): self.deploy()
        self.assertNotIn('marker', self.backend.events)


class RecoveryTest(unittest.TestCase):
    def test_failed_api_recovery_leaves_pending_maintenance_intent_without_touching_pin_or_marker(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); backend = FakeBackend(root)
            plan = {'version': 2, 'sha': 'a' * 40, 'roles': {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}}
            backend.new = copy.deepcopy(backend.old); backend.new['api']['id'] = 'api-recovered'
            (root / state.MARKER).write_text(json.dumps(plan)); original = (root / state.MARKER).read_bytes()
            environment = b'CLOUDFLARED_IMAGE=cloudflare/cloudflared@sha256:' + b'1' * 64 + b'\n'
            (root / '.env').write_bytes(environment)
            with patch('deploy_runtime.state.attested'), patch('deploy_runtime.state.read'), \
                 patch('deploy_runtime.database_api', side_effect=ValueError('not ready')), \
                 patch('deploy_runtime.image.identity', return_value=plan['roles']['api']):
                with self.assertRaises(ValueError): runtime.recover_api(backend, plan['sha'], True)
            self.assertEqual('pending', json.loads((root / runtime.MAINTENANCE_ACTIVITY).read_text())['phase'])
            self.assertEqual(environment, (root / '.env').read_bytes())
            self.assertEqual(original, (root / state.MARKER).read_bytes())

    def test_missing_exact_image_stops_before_api_recreation(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); backend = FakeBackend(root)
            plan = {'version': 2, 'sha': 'a' * 40, 'roles': {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}}
            (root / state.MARKER).write_text(json.dumps(plan))
            with patch('deploy_runtime.state.attested'), patch('deploy_runtime.image.identity', side_effect=ValueError('missing')):
                with self.assertRaises(ValueError): runtime.recover_api(backend, plan['sha'], True)
            self.assertFalse(any(c.startswith('compose:up') for c in backend.events))

    def test_same_index_recovery_ignores_mutable_tags_and_preserves_marker(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); backend = FakeBackend(root)
            plan = {'version': 2, 'sha': 'a' * 40, 'roles': {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}}
            backend.new = copy.deepcopy(backend.old); backend.new['api']['id'] = 'api-recovered'
            (root / state.MARKER).write_text(json.dumps(plan)); original = (root / state.MARKER).read_bytes()
            with patch('deploy_runtime.state.attested'), patch('deploy_runtime.state.read'), \
                 patch('deploy_runtime.database_api'), patch('deploy_runtime.image.identity', return_value=plan['roles']['api']) as inspect:
                result = runtime.recover_api(backend, plan['sha'], True)
                inspect.assert_called_once_with(plan['roles']['api']['index'])
            self.assertTrue(result['attestation_unchanged'])
            self.assertEqual(original, (root / state.MARKER).read_bytes())
            self.assertTrue(any('--pull never' in e and '--no-build' in e for e in backend.events))


class BootstrapTest(Repository):
    def setUp(self):
        super().setUp()
        self.change('.gitignore', 'data/\n' + state.MARKER + '\n')
        self.old = self.change('frontend/login.html', 'existing frontend')
        self.target = self.change('scripts/controller.py', 'reviewed controller')
        self.git('reset', '--hard', self.old)
        self.backend = FakeBackend(self.root)
        original_run = self.backend.run
        def run(args, **kw):
            if args[:2] == ['git', 'reset']: self.git(*args[1:])
            return original_run(args, **kw)
        self.backend.run = run
        self.marker = json.dumps({'version': 1, 'sha': self.old, 'images': {r: self.backend.old[r]['index'] for r in state.ROLES}}).encode()
        (self.root / state.MARKER).write_bytes(self.marker)

    def test_preview_reports_missing_exact_image_without_retaining_or_changing_source(self):
        with patch('deploy_runtime.image.inspect', side_effect=ValueError('missing')), patch('deploy_runtime.retain_current') as retain:
            result = runtime.bootstrap(self.backend, self.target)
            self.assertEqual(list(state.ROLES), result['unavailable_exact_images'])
            retain.assert_not_called()
        self.assertEqual(self.old, self.git('rev-parse', 'HEAD'))
        self.assertFalse((self.root / 'data').exists())
        self.assertEqual(self.marker, (self.root / state.MARKER).read_bytes())

    def test_apply_retains_before_checkout_change_and_never_touches_containers_or_marker(self):
        with patch('deploy_runtime.retain_current', return_value={r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}) as retain:
            result = runtime.bootstrap(self.backend, self.target, True)
            retain.assert_called_once()
        self.assertEqual(self.target, self.git('rev-parse', 'HEAD'))
        self.assertEqual(self.marker, (self.root / state.MARKER).read_bytes())
        self.assertFalse(result['containers_changed'])
        self.assertFalse(any(e.startswith('compose:') for e in self.backend.events))
        self.assertTrue((self.root / runtime.BOOTSTRAP).exists())

    def test_frontend_changes_or_unavailable_recovery_image_refuse_before_checkout(self):
        with patch('deploy_runtime.image.inspect', side_effect=ValueError('missing')):
            with self.assertRaises(ValueError): runtime.bootstrap(self.backend, self.target, True)
        self.assertEqual(self.old, self.git('rev-parse', 'HEAD'))
        changed = self.change('frontend/login.html', 'must not expose this during bootstrap')
        self.git('reset', '--hard', self.old)
        with patch('deploy_runtime.retain_current') as retain:
            with self.assertRaises(ValueError): runtime.bootstrap(self.backend, changed, True)
            retain.assert_not_called()

    def test_legacy_equivalence_requires_exact_observed_and_reviewed_alternative_identity(self):
        alternative = identity('6')
        self.backend.old['api']['platform_hint'] = alternative['platform_manifest']
        old = self.backend.old['api']['index']
        exception = {'api': {**alternative, 'observed_index': old, 'retained_tag': 'synthetic-reviewed-alternative'}}
        def inspect(ref):
            if ref == old: raise ValueError('missing exact index')
            return {'Id': ref}
        with patch('deploy_runtime.image.inspect', side_effect=inspect), \
             patch('deploy_runtime.image.identity', return_value=alternative), \
             patch('deploy_runtime.image.retain', side_effect=lambda ref, tag: {**alternative, 'retained_tag': tag}):
            result = runtime.retain_current(self.backend, self.root, self.backend.old, exception)
            self.assertEqual(old, result['api']['observed_index'])
            self.assertEqual(alternative['index'], result['api']['index'])
            exception['api']['index'] = identity('9')['index']
            with self.assertRaises(ValueError): runtime.retain_current(self.backend, self.root, self.backend.old, exception)


class VersionTwoStateTest(Repository):
    def test_legacy_write_refused_and_verified_plan_rejects_mismatched_images_or_assets(self):
        self.change('.gitignore', 'data/\n' + state.MARKER + '\n.deployment-*\n')
        self.change('.github/ci-security.json', json.dumps({'gate_app_id': 90001, 'approval_actors': ['Owner']}))
        sha = self.change('frontend/login.html', 'synthetic')
        manifest = assets.build(self.root, sha, self.root / 'data/frontend-releases')
        roles = {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}
        current = {r: v['index'] for r, v in roles.items()}
        active = self.root / runtime.ACTIVE; active.parent.mkdir(exist_ok=True); active.write_text('{}')
        release = {'version': 1, 'source_sha': sha, 'tree': manifest['tree'], 'policy': policy_digest(self.root, sha),
                   'repository': receipt.REPOSITORY, 'app_id': 90001, 'owner_actor': 'Owner', 'mode': 'manual-owner',
                   'deployment_run': 10, 'ci_run': 11}
        plan = {'version': 2, 'sha': sha, 'tree': manifest['tree'], 'assets': manifest, 'roles': roles, 'release': release,
                'active_digest': assets.digest(active.read_bytes()), 'operation': 'synthetic',
                'db_mounts': [],
                'acceptance': dict.fromkeys(('identity', 'database_api', 'public_assets', 'tunnel'), True)}
        with patch('deployment_state.images', return_value=current), patch('deployment_state.storage', return_value=[]):
            with self.assertRaises(ValueError): state.write(self.root)
            state.write(self.root, plan)
            self.assertEqual(sha, state.read(self.root))
            old = (self.root / state.MARKER).read_bytes()
            with patch('deployment_state.images', return_value=dict(current, api=identity('9')['index'])):
                with self.assertRaises(ValueError): state.write(self.root, plan)
            self.assertEqual(old, (self.root / state.MARKER).read_bytes())
            with patch('deployment_state.storage', return_value=[{'Destination': '/var/lib/postgresql', 'Name': 'wrong-data'}]):
                with self.assertRaises(ValueError): state.read(self.root)
            active.write_text('{"changed":true}')
            with self.assertRaises(ValueError): state.read(self.root)


if __name__ == '__main__':
    unittest.main()
