"""Synthetic #82 routing, split evidence, isolated activation and rollback cases."""
import copy
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import deployment_components as components
import deployment_state as state
import deploy_runtime as runtime
import frontend_deployment as frontend
import release_assets
from ci_policy import release_decision
from ci_frontend import backend_key
from repository_policy import policy_digest
from test_ci_policy import Repository
from test_ci_runtime import FakeBackend, identity


class ComponentEvidenceTest(Repository):
    def setUp(self):
        super().setUp()
        self.change('.gitignore', 'data/\n' + state.MARKER + '\n.deployment-*\n')
        self.change('.github/ci-security.json', json.dumps({'gate_app_id': 90001, 'approval_actors': ['Owner']}))
        self.change('src/main/App.java', 'synthetic backend')
        self.base = self.change('frontend/index.html', 'first compatible website')
        self.manifest = release_assets.build(self.root, self.base, self.root / 'data/frontend-releases')
        self.roles = {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}
        for r in ('api', 'backup'): self.roles[r]['build_sha'] = self.base
        self.marker = {'version': 2, 'sha': self.base, 'release': self.receipt(self.base), 'roles': self.roles,
                       'assets': self.manifest, 'db_mounts': [], 'operation': 'a' * 12 + '-' + 'b' * 12}

    def receipt(self, sha):
        return {'version': 1, 'source_sha': sha, 'tree': self.git('rev-parse', sha + '^{tree}'),
                'policy': policy_digest(self.root, sha), 'repository': 'Sethani/vampiredatabase',
                'app_id': 90001, 'owner_actor': 'Owner', 'mode': 'manual-owner', 'deployment_run': 10, 'ci_run': 11}

    def test_frontend_and_metadata_interleaving_preserve_exact_backend_key(self):
        self.change('docs/change.md', 'metadata between releases')
        target = self.change('frontend/index.html', 'second compatible website')
        self.assertEqual('frontend', frontend.route(self.root, self.marker, target, {'mode': 'automatic'})['mode'])
        self.assertEqual('full', frontend.route(self.root, self.marker, target, {'mode': 'manual-owner'})['mode'])
        self.assertEqual(backend_key(self.root, self.base), backend_key(self.root, target))

    def test_pending_backend_contract_dependency_or_policy_changes_never_skip_full_deployment(self):
        for name in ('src/main/App.java', 'src/main/openapi.yaml', 'pom.xml', 'scripts/operator.py'):
            self.git('reset', '--hard', self.base)
            self.change(name, 'mixed backend change')
            target = self.change('frontend/index.html', 'website with pending backend change')
            self.assertEqual('full', frontend.route(self.root, self.marker, target, {'mode': 'automatic'})['mode'])

    def test_legacy_or_forged_component_compatibility_cannot_select_web_only(self):
        target = self.change('frontend/index.html', 'new website')
        old = dict(self.marker, version=1)
        self.assertEqual('full', frontend.route(self.root, old, target, {'mode': 'automatic'})['mode'])
        forged = dict(self.marker, version=3, components=components.full(self.root, self.base, self.marker['release']))
        forged['components']['backend']['compatibility'] = 'f' * 64
        self.assertEqual('full', frontend.route(self.root, forged, target, {'mode': 'automatic'})['mode'])

    def test_split_marker_and_rollback_report_actual_frontend_not_branch_tip(self):
        target = self.change('frontend/index.html', 'new website')
        current = components.full(self.root, self.base, self.marker['release'])
        manifest = release_assets.build(self.root, target, self.root / 'data/frontend-releases')
        current['frontend'] = {'sha': target, 'release': self.receipt(target)}
        active = self.root / runtime.ACTIVE; active.write_text('{}')
        plan = dict(self.marker, version=3, sha=target, tree=manifest['tree'], release=self.receipt(target),
                    components=current, assets=manifest, active_digest=release_assets.digest(active.read_bytes()),
                    acceptance=dict.fromkeys(('identity', 'database_api', 'public_assets', 'tunnel'), True))
        actual = {r: v['index'] for r, v in self.roles.items()}
        with patch('deployment_state.images', return_value=actual), patch('deployment_state.storage', return_value=[]):
            state.write(self.root, plan)
            self.assertEqual(target, state.read(self.root))
            saved = json.loads((self.root / state.MARKER).read_text())
            self.assertEqual(self.base, saved['components']['backend']['sha'])
            # Owner-selected prior frontend; release/backend/current checkout stay put.
            plan['components']['frontend'] = {'sha': self.base, 'release': self.receipt(self.base)}
            plan['assets'] = self.manifest; plan['mode'] = 'frontend-rollback'
            state.write(self.root, plan)
            self.assertEqual(self.base, state.read(self.root))
            self.assertEqual(target, self.git('rev-parse', 'HEAD'))
            self.assertTrue(release_decision(self.root, target, target, self.base, testing=True)['runtime_required'])
            # A changed API image invalidates evidence rather than becoming a new baseline.
            with patch('deployment_state.images', return_value=dict(actual, api=identity('9')['index'])):
                with self.assertRaises(ValueError): state.read(self.root)


class WebOnlyFlowTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name); (self.root / 'data').mkdir()
        self.environment = b'UNRELATED=keep\r\nCLOUDFLARED_IMAGE=cloudflare/cloudflared@sha256:' + b'1' * 64 + b'\r\n'
        (self.root / '.env').write_bytes(self.environment)
        self.backend = FakeBackend(self.root)
        self.backend.new = copy.deepcopy(self.backend.old)
        self.backend.new['web']['id'] = 'web-recreated'
        self.sha, self.old_sha = 'a' * 40, 'b' * 40
        self.roles = {r: identity(str(i + 1)) for i, r in enumerate(state.ROLES)}
        self.manifest = {'version': 1, 'tree': 'c' * 40, 'files': {}}
        self.release = {'tree': self.manifest['tree']}
        self.record = {'backend': {'sha': self.old_sha, 'compatibility': 'd' * 64}, 'frontend': {'sha': self.old_sha}}
        self.marker = {'version': 2, 'sha': self.old_sha, 'roles': self.roles, 'db_mounts': [],
                       'release': self.release, 'assets': self.manifest}
        (self.root / state.MARKER).write_text(json.dumps(self.marker))
        (self.root / runtime.ACTIVE).write_text('{}')
        self.old_marker = (self.root / state.MARKER).read_bytes()
        patches = [patch('frontend_deployment.validate'), patch('frontend_deployment.components.resolve', return_value=self.record),
                   patch('frontend_deployment.images.retain', return_value=self.roles['web']),
                   patch('frontend_deployment.release_assets.build', return_value=self.manifest),
                   patch('frontend_deployment.release_assets.verify_local'), patch('frontend_deployment.release_assets.verify_public'),
                   patch('frontend_deployment.runtime.database_api'), patch('frontend_deployment.state.attested'),
                   patch('frontend_deployment.state.write', side_effect=lambda *a: self.backend.events.append('attested')),
                   patch('frontend_deployment.git', return_value=self.old_sha.encode())]
        for p in patches: p.start(); self.addCleanup(p.stop)

    def tearDown(self):
        self.assertEqual(self.environment, (self.root / '.env').read_bytes())

    def deploy(self):
        return frontend.deploy(self.backend, self.marker, self.backend.containers(), self.sha,
                               self.release, {'components': self.record})

    def test_only_web_recreated_with_no_backend_build_or_backup_execution(self):
        result = self.deploy()
        self.assertEqual('frontend', result['mode'])
        self.assertEqual(self.old_sha, result['backend_sha'])
        commands = [e for e in self.backend.events if e.startswith('compose:up')]
        self.assertEqual(1, len(commands)); self.assertTrue(commands[0].endswith(' web'))
        self.assertIn('--no-deps --no-build --pull never', commands[0])
        self.assertFalse(any('build:' in e or 'run-backup.sh' in e for e in self.backend.events))
        plan = json.loads((self.root / 'data/deployment-operations' / result['operation'] / 'plan.json').read_text())
        self.assertEqual(plan['preserved']['before'], plan['preserved']['after'])

    def test_failed_public_acceptance_restores_only_previous_web_and_evidence(self):
        with patch('frontend_deployment.release_assets.verify_public', side_effect=[ValueError('stale'), {}]):
            with self.assertRaisesRegex(ValueError, 'previous compatible website restored'): self.deploy()
        self.assertEqual(self.old_marker, (self.root / state.MARKER).read_bytes())
        self.assertEqual(b'{}', (self.root / runtime.ACTIVE).read_bytes())
        self.assertNotIn('attested', self.backend.events)
        self.assertTrue(all(e.endswith(' web') for e in self.backend.events if e.startswith('compose:up')))

    def test_unexpected_api_recreation_fails_without_new_attestation(self):
        self.backend.new['api']['id'] = 'unexpected-api'
        with self.assertRaises(ValueError): self.deploy()
        self.assertNotIn('attested', self.backend.events)
        self.assertEqual(self.old_marker, (self.root / state.MARKER).read_bytes())

    def test_owner_rollback_preview_is_read_only_and_requires_successful_compatible_record(self):
        op = 'e' * 12 + '-' + 'f' * 12
        target = self.root / 'data/deployment-operations' / op; target.mkdir(parents=True)
        previous = dict(self.marker, phase='complete', operation=op)
        (target / 'plan.json').write_text(json.dumps(previous))
        preview = frontend.rollback(self.backend, self.old_sha, op)
        self.assertFalse(preview['apply'])
        self.assertEqual([], self.backend.events)
        with self.assertRaises(ValueError): frontend.rollback(self.backend, self.sha, op, True)
        previous['phase'] = 'failed'; (target / 'plan.json').write_text(json.dumps(previous))
        with self.assertRaises(ValueError): frontend.rollback(self.backend, self.old_sha, op, True)

    def test_owner_rollback_is_not_resumed_as_an_automatic_full_deploy(self):
        with self.assertRaises(ValueError): frontend.resume(self.backend, {'mode': 'frontend-rollback'}, self.root, {}, {})

    def test_owner_rollback_apply_preserves_environment_and_other_services(self):
        op = 'e' * 12 + '-' + 'f' * 12
        target = self.root / 'data/deployment-operations' / op; target.mkdir(parents=True)
        previous = dict(self.marker, phase='complete', operation=op)
        (target / 'plan.json').write_text(json.dumps(previous))
        result = frontend.rollback(self.backend, self.old_sha, op, True)
        self.assertEqual('frontend-rollback', result['mode'])
        self.assertTrue(all(e.endswith(' web') for e in self.backend.events if e.startswith('compose:up')))


if __name__ == '__main__':
    unittest.main()
