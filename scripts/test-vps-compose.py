"""Render synthetic Compose models only; never start containers or read the real .env."""
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
from deploy_runtime import selectors

ROOT = Path(__file__).resolve().parents[1]
BASE_FILES = ["docker-compose.tunnel.yml", "docker-compose.tunnel-container.yml"]


def render(files, env_file, overrides=None):
    env = {key: value for key, value in os.environ.items() if not key.startswith("COMPOSE_")}
    for filename in files:
        for key in re.findall(r"\$\{([A-Za-z_][A-Za-z0-9_]*)", (ROOT / filename).read_text()):
            env.pop(key, None)
    env.update(
        PROD_DB_PASSWORD="synthetic-ci-only",
        JWT_KEY_DIRECTORY="./target/ci-placeholder-keys",
        TUNNEL_TOKEN="synthetic-ci-only",
    )
    env.update(overrides or {})
    command = ["docker", "compose", "--env-file", str(env_file), "-p", "ci-vps-port-check"]
    for filename in files:
        command.extend(["-f", filename])
    return json.loads(subprocess.check_output(
        command + ["config", "--format", "json"], cwd=ROOT, env=env, text=True
    ))


class VpsComposeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with tempfile.TemporaryDirectory(prefix="vampire-compose-check-") as directory:
            env_file = Path(directory) / "empty.env"
            env_file.write_text("")
            cls.base = render(BASE_FILES, env_file)
            cls.vps = render(BASE_FILES + ["docker-compose.vps.yml"], env_file)
            cls.pg18 = render(BASE_FILES + ["docker-compose.vps.yml"], env_file, {
                'POSTGRES_IMAGE': 'postgres:18-alpine',
                'POSTGRES_DATA_VOLUME_NAME': 'ci-vps-port-check_postgres18-data',
                'POSTGRES_DATA_MOUNT': '/var/lib/postgresql',
                'POSTGRES_BACKUP_IMAGE': 'vampiredatabase-prod-backup:pg18',
            })

    def test_only_host_binding_is_ipv4_loopback_postgres(self):
        bindings = [
            (service, port.get("host_ip"), str(port.get("published")),
             port["target"], port.get("protocol", "tcp"))
            for service, config in self.vps["services"].items()
            for port in config.get("ports", [])
        ]
        # Rejects wildcard, Tailscale, IPv6, extra ports and accidentally published web/API.
        self.assertEqual(bindings, [("db", "127.0.0.1", "15432", 5432, "tcp")])

    def test_external_badges_shared_without_using_source_tree(self):
        for service, target in [('api', '/app/frontend/badges'), ('web', '/var/lib/vampiredatabase/badges')]:
            mount = next(v for v in self.vps['services'][service]['volumes'] if v['target'] == target)
            self.assertEqual(Path(mount['source']).resolve(), (ROOT / 'data/badges').resolve())
            self.assertEqual(mount['type'], 'bind')
            self.assertEqual(mount.get('read_only', False), service == 'web')
        self.assertFalse(any(v['target'].startswith('/usr/share/nginx/html/')
                             for v in self.vps['services']['web']['volumes']))

    def test_container_tunnel_environment_remains_unpublished(self):
        for service, config in self.base["services"].items():
            with self.subTest(service=service):
                self.assertFalse(config.get("ports"))

    def test_database_storage_credentials_and_healthcheck_are_preserved(self):
        for key in ("volumes", "environment", "healthcheck", "networks"):
            with self.subTest(key=key):
                self.assertEqual(self.vps["services"]["db"][key], self.base["services"]["db"][key])
        self.assertEqual(self.vps["volumes"], self.base["volumes"])

    def test_network_isolation_backups_and_cloudflare_are_preserved(self):
        self.assertEqual(self.vps["networks"], self.base["networks"])
        for service in self.base["services"]:
            with self.subTest(service=service):
                self.assertEqual(self.vps["services"][service]["networks"],
                                 self.base["services"][service]["networks"])
        for service, key in (("backup", "volumes"), ("api", "volumes"),
                             ("web", "volumes"), ("cloudflared", "environment"),
                             ("cloudflared", "command")):
            with self.subTest(service=service, key=key):
                self.assertEqual(self.vps["services"][service][key], self.base["services"][service][key])

    def test_major_upgrade_requires_explicit_runtime_selectors(self):
        self.assertTrue(self.vps['services']['db']['image'].startswith('postgres:17-'))
        self.assertEqual(self.pg18['services']['db']['image'], 'postgres:18-alpine')
        self.assertEqual(self.pg18['volumes']['postgres-data']['name'], 'ci-vps-port-check_postgres18-data')
        self.assertEqual(self.pg18['services']['db']['volumes'][0]['target'], '/var/lib/postgresql')
        self.assertEqual(self.pg18['services']['db']['ports'], self.vps['services']['db']['ports'])
        self.assertEqual(self.pg18['services']['backup']['build']['args']['POSTGRES_IMAGE'], 'postgres:18-alpine')
        self.assertEqual(self.pg18['services']['backup']['image'], 'vampiredatabase-prod-backup:pg18')
        for service in ('api', 'web', 'cloudflared'):
            self.assertEqual(self.pg18['services'][service], self.vps['services'][service])

    def test_runtime_identity_does_not_change_bootstrap_or_database_storage(self):
        with tempfile.TemporaryDirectory(prefix='synthetic-runtime-compose-') as directory:
            file=Path(directory)/'empty.env'
            file.write_text('')
            model=render(BASE_FILES+['docker-compose.vps.yml'],file,{'PROD_DB_USER':'vd_runtime'})
        self.assertEqual(model['services']['api']['environment']['DB_USERNAME'],'vd_runtime')
        self.assertEqual(model['services']['backup']['environment']['DB_USER'],'vd_runtime')
        self.assertEqual(model['services']['db'],self.vps['services']['db'])
        self.assertEqual(model['volumes'],self.vps['volumes'])

    def test_monitoring_only_adds_a_backup_secret_and_environment_pointer(self):
        with tempfile.TemporaryDirectory(prefix='synthetic-monitoring-compose-') as directory:
            file=Path(directory)/'empty.env';file.write_text('')
            model=render(BASE_FILES+['docker-compose.vps.yml','docker-compose.monitoring.yml'],file)
        for service in ('db','api','web','cloudflared'):
            self.assertEqual(model['services'][service],self.vps['services'][service])
        self.assertEqual(model['volumes'],self.vps['volumes'])
        self.assertEqual(model['networks'],self.vps['networks'])
        backup=model['services']['backup']
        self.assertEqual(backup['environment'].pop('BACKUP_HEARTBEAT_URL_FILE'),'/run/secrets/vps-backup-heartbeat')
        secret=backup.pop('secrets')
        self.assertEqual(len(secret),1)
        self.assertEqual(secret[0]['source'],'vps-backup-heartbeat')
        self.assertIn(secret[0]['target'],['vps-backup-heartbeat','/run/secrets/vps-backup-heartbeat'])
        self.assertEqual(backup,self.vps['services']['backup'])

    def test_pinned_runtime_preserves_database_tunnel_credentials_and_external_badges(self):
        plan = {'sha': 'b' * 40, 'operation': 'b' * 12 + '-' + 'c' * 12,
                'roles': {role: {'index': 'sha256:' + str(i + 1) * 64} for i, role in enumerate(('api', 'backup', 'web'))},
                'assets': {'tree': 'a' * 40}}
        with tempfile.TemporaryDirectory(prefix='synthetic-pinned-compose-') as directory:
            env = Path(directory) / 'empty.env'; env.write_text('')
            active = Path(directory) / 'active.json'; active.write_text(json.dumps(selectors(ROOT, plan)))
            model = render(BASE_FILES + ['docker-compose.vps.yml', str(active)], env)
        for role in ('db', 'cloudflared'):
            self.assertEqual(model['services'][role], self.vps['services'][role])
        for role in ('api', 'backup'):
            self.assertEqual(model['services'][role]['environment'], self.vps['services'][role]['environment'])
            self.assertEqual(model['services'][role]['volumes'], self.vps['services'][role]['volumes'])
            self.assertEqual(plan['roles'][role]['index'], model['services'][role]['image'])
            self.assertEqual('never', model['services'][role]['pull_policy'])
        before = next(m for m in self.vps['services']['web']['volumes'] if m['target'] == '/var/lib/vampiredatabase/badges')
        after = next(m for m in model['services']['web']['volumes'] if m['target'] == '/var/lib/vampiredatabase/badges')
        self.assertEqual(before, after)
        self.assertTrue(all(m['read_only'] for m in model['services']['web']['volumes']))
        self.assertEqual(model['volumes'], self.vps['volumes'])
        self.assertEqual(model['networks'], self.vps['networks'])

    def test_maintenance_pin_changes_only_connector_image(self):
        pin = 'cloudflare/cloudflared:2026.12.2@sha256:' + 'a' * 64
        with tempfile.TemporaryDirectory(prefix='synthetic-tunnel-maintenance-') as directory:
            file = Path(directory) / 'synthetic.env'
            file.write_text('CLOUDFLARED_IMAGE=' + pin + '\n')
            model = render(BASE_FILES + ['docker-compose.vps.yml'], file)
        self.assertEqual(pin, model['services']['cloudflared']['image'])
        model['services']['cloudflared']['image'] = self.vps['services']['cloudflared']['image']
        self.assertEqual(model, self.vps)


if __name__ == "__main__":
    unittest.main(verbosity=2)
