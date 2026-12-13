import copy
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import yaml
import release_context as context
import security_operator as operator

ROOT = Path(__file__).resolve().parents[1]


class ReleaseContextTest(unittest.TestCase):
    def setUp(self):
        self.sha, self.base, self.head = 'a' * 40, 'b' * 40, 'c' * 40
        self.event = {'ref': 'refs/heads/production', 'after': self.sha,
                      'repository': {'full_name': 'test/repo'}, 'forced': False, 'deleted': False}
        self.pr = {'number': 12, 'merged': True, 'state': 'closed', 'merge_commit_sha': self.sha,
                   'base': {'sha': self.base, 'ref': 'production', 'repo': {'full_name': 'test/repo'}},
                   'head': {'sha': self.head, 'ref': 'testing', 'repo': {'full_name': 'test/repo'}},
                   'merged_by': {'login': 'Sethani'}}
        self.current = self.sha
        self.associations = [{'number': 12, 'merge_commit_sha': self.sha}]

    def fetch(self, path):
        if path.endswith('git/ref/heads/production'): return {'object': {'sha': self.current}}
        if path.endswith('/pulls?per_page=100'): return self.associations
        if path.endswith('/pulls/12'): return self.pr
        raise AssertionError(path)

    def resolve(self):
        return context.resolve(self.event, 'test/repo', self.sha, [self.base, self.head], self.fetch)

    def test_exact_merge_and_metadata_source_resolve(self):
        self.assertEqual(self.pr, self.resolve()['pull_request'])
        self.pr['head']['ref'] = 'docs/metadata'
        self.assertEqual('docs/metadata', self.resolve()['pull_request']['head']['ref'])

    def test_no_pr_or_ambiguous_associations_fail_closed(self):
        for associations in [[], self.associations * 2, self.associations * 100]:
            self.associations = associations
            with self.assertRaises(ValueError): self.resolve()

    def test_provider_pr_must_be_exact_internal_closed_production_merge(self):
        original = copy.deepcopy(self.pr)
        mutations = [('merged', False), ('state', 'open'), ('merge_commit_sha', 'd' * 40)]
        for key, value in mutations:
            self.pr = copy.deepcopy(original); self.pr[key] = value
            with self.assertRaises(ValueError): self.resolve()
        for side, field, value in [('head', 'sha', 'd' * 40), ('base', 'sha', 'd' * 40),
                                   ('base', 'ref', 'testing')]:
            self.pr = copy.deepcopy(original); self.pr[side][field] = value
            with self.assertRaises(ValueError): self.resolve()
        for side in ['head', 'base']:
            self.pr = copy.deepcopy(original); self.pr[side]['repo']['full_name'] = 'external/repo'
            with self.assertRaises(ValueError): self.resolve()

    def test_stale_forced_deleted_foreign_and_mismatched_push_rejected(self):
        self.current = 'd' * 40
        with self.assertRaises(ValueError): self.resolve()
        self.current = self.sha
        original = copy.deepcopy(self.event)
        for field, value in [('ref', 'refs/pull/12/merge'), ('forced', True), ('deleted', True), ('after', 'd' * 40),
                             ('repository', {'full_name': 'external/repo'})]:
            self.event = copy.deepcopy(original); self.event[field] = value
            with self.assertRaises(ValueError): self.resolve()

    def test_loader_rejects_pr_events_and_checkout_mismatch_manual_preserved(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / 'event.json'; path.write_text(json.dumps(self.event))
            env = dict(GITHUB_EVENT_PATH=str(path), GITHUB_REF='refs/heads/production',
                       GITHUB_EVENT_NAME='pull_request', GITHUB_SHA=self.sha, GITHUB_REPOSITORY='test/repo')
            with patch.dict(os.environ, env), self.assertRaises(ValueError): context.load()
            env['GITHUB_EVENT_NAME'] = 'push'
            with patch.dict(os.environ, env), patch('release_context.git', return_value=b'different'), self.assertRaises(ValueError):
                context.load()
            env['GITHUB_EVENT_NAME'] = 'workflow_dispatch'
            with patch.dict(os.environ, env): self.assertEqual(self.event, context.load())

    def test_bootstrap_requires_owner_actor_and_owner_merger_after_resolution(self):
        env = dict(GITHUB_REF='refs/heads/production', GITHUB_EVENT_NAME='push',
                   GITHUB_ACTOR='Sethani', CI_GATE_ENABLED='false')
        settings = {'approval_actors': ['Sethani']}
        for actor, merger, succeeds in [('Sethani', 'Sethani', True), ('Other', 'Sethani', False), ('Sethani', 'Other', False)]:
            env['GITHUB_ACTOR'] = actor; self.pr['merged_by']['login'] = merger
            with patch.dict(os.environ, env), patch('security_operator.release_context.load', return_value={'pull_request': self.pr}), \
                 patch('security_operator.ci_proof.config', return_value=settings):
                if succeeds: operator.verify_release()
                else:
                    with self.assertRaises(ValueError): operator.verify_release()

    def test_workflow_uses_branch_context_exact_checkout_and_rechecks_before_secrets(self):
        workflow = yaml.load((ROOT / '.github/workflows/deploy-production.yml').read_text(), Loader=yaml.BaseLoader)
        self.assertEqual(['production'], workflow['on']['push']['branches'])
        self.assertNotIn('pull_request', workflow['on'])
        self.assertEqual('read', workflow['permissions']['pull-requests'])
        for job in workflow['jobs'].values():
            checkout = next(s for s in job['steps'] if s.get('uses', '').startswith('actions/checkout@'))
            self.assertEqual('${{ github.sha }}', checkout['with']['ref'])
        job = workflow['jobs']['deploy-vps']
        self.assertEqual('production', job['environment'])
        verify = next(i for i,s in enumerate(job['steps']) if s.get('run') == 'python scripts/security_operator.py verify-release')
        credentials = next(i for i,s in enumerate(job['steps']) if 'secrets.VPS_SSH_PRIVATE_KEY' in json.dumps(s))
        self.assertLess(verify, credentials)


if __name__ == '__main__':
    unittest.main()
