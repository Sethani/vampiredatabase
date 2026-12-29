"""Disposable Docker identity/DNS/CDN fixture. No real data, assets or credentials."""
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time
import urllib.request
import uuid

import deployment_images as images
from deployment_checks import database_api
import release_assets
from ci_policy import git

ROOT = Path(__file__).resolve().parents[1]


def run(args, **kwargs):
    return subprocess.check_output(args, stderr=subprocess.STDOUT, timeout=kwargs.pop('timeout', 180), **kwargs)


def main():
    context = run(['docker', 'context', 'show']).decode().strip()
    host = json.loads(run(['docker', 'context', 'inspect', context]))[0]['Endpoints']['docker']['Host']
    if os.environ.get('DOCKER_HOST') or not host.startswith(('npipe://', 'unix://')):
        raise ValueError('Only a local Docker Engine is permitted')
    token = 'vampire-deployment-test-' + uuid.uuid4().hex[:12]
    containers, tags = [], []
    network = token + '-net'
    ingress = token + '-ingress'
    created_networks = []
    with tempfile.TemporaryDirectory(prefix=token) as temporary:
        directory = Path(temporary)
        try:
            for base in ('python:3.13-alpine', 'nginx:1.31-alpine'):
                try: run(['docker', 'image', 'inspect', base])
                except subprocess.CalledProcessError: run(['docker', 'pull', base])
            (directory / 'api.py').write_text('''from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
import json
class Handler(BaseHTTPRequestHandler):
 def do_GET(self):
  if self.path.startswith('/api/references/site-elements/translations/'):
   down=Path('/tmp/database-down').exists();self.send_response(500 if down else 200)
   body={'message':'Synthetic database unavailable'} if down else [{'translationKey':'synthetic','translation':'Synthetic'}]
  elif self.path=='/api/health':self.send_response(200);body={'status':'UP'}
  else:self.send_response(401);body={'message':'Synthetic unauthenticated'}
  self.send_header('Content-Type','application/json');self.end_headers();self.wfile.write(json.dumps(body).encode())
 def do_POST(self):self.send_response(401);self.end_headers()
 def log_message(self,*a):pass
ThreadingHTTPServer(('0.0.0.0',8080),Handler).serve_forever()
''', encoding='utf-8')
            (directory / 'getent').write_text('''#!/usr/local/bin/python
import socket,sys
try: print(socket.gethostbyname(sys.argv[-1]),sys.argv[-1])
except OSError: sys.exit(2)
''', encoding='utf-8', newline='\n')
            dockerfile = 'FROM python:3.13-alpine\nCOPY api.py /api.py\nCOPY getent /usr/local/bin/getent\nRUN chmod 755 /usr/local/bin/getent\nCMD ["python","/api.py"]\n'
            (directory / 'Dockerfile').write_text(dockerfile, encoding='utf-8')
            first = token + ':original'; twin = token + ':twin'; mutable = token + ':mutable'
            for tag in (first, twin):
                run(['docker', 'build', '--network', 'none', '--pull=false', '--provenance=mode=min', '-t', tag, str(directory)])
                tags.append(tag)
            original, equivalent = images.identity(first), images.identity(twin)
            assert images.same_platform(original, equivalent), 'Cached platform/configuration must be distinguishable from enclosing indexes'
            run(['docker', 'image', 'tag', first, mutable]); tags.append(mutable)
            pinned = token + '-pinned'
            run(['docker', 'run', '-d', '--pull', 'never', '--network', 'none', '--name', pinned,
                 original['index'], 'python', '-c', 'import time;time.sleep(600)']); containers.append(pinned)
            (directory / 'Dockerfile').write_text(dockerfile + '\nLABEL synthetic_variant=changed\n', encoding='utf-8')
            run(['docker', 'build', '--network', 'none', '--pull=false', '-t', mutable, str(directory)])
            assert not images.same_platform(original, images.identity(mutable))
            run(['docker', 'rm', '-f', pinned]); containers.remove(pinned)
            run(['docker', 'run', '-d', '--pull', 'never', '--network', 'none', '--name', pinned,
                 original['index'], 'python', '-c', 'import time;time.sleep(600)']); containers.append(pinned)
            actual = json.loads(run(['docker', 'inspect', pinned]))[0]['Image']
            assert actual == original['index'], 'Recovery must ignore a changed mutable tag'

            sha = git(ROOT, 'rev-parse', 'HEAD').decode().strip()
            manifest = release_assets.build(ROOT, sha, directory / 'releases')
            run(['docker', 'network', 'create', '--internal', network]); created_networks.append(network)
            run(['docker', 'network', 'create', ingress]); created_networks.append(ingress)
            names = {role: token + '-' + role for role in ('api', 'db', 'backup', 'web')}
            storage = directory / 'synthetic-db-storage'; storage.mkdir()
            (storage / 'unchanged.txt').write_text('Synthetic persistent database bytes')
            for role in ('api', 'db', 'backup'):
                cmd = ['docker', 'run', '-d', '--pull', 'never', '--network', network, '--network-alias', role,
                       '--name', names[role]]
                if role == 'db': cmd += ['--mount', f'type=bind,source={storage},target=/var/lib/synthetic-data']
                cmd += [original['index']]
                if role != 'api': cmd += ['python', '-c', 'import time;time.sleep(600)']
                run(cmd); containers.append(names[role])
            def serve_assets(selected):
                if names['web'] in containers:
                    run(['docker', 'rm', '-f', names['web']]); containers.remove(names['web'])
                run(['docker', 'create', '--pull', 'never', '--network', network, '--name', names['web'],
                     '-p', '127.0.0.1::80',
                     '--mount', f'type=bind,source={directory / "releases" / selected["tree"]},target=/usr/share/nginx/html,readonly',
                     '--mount', f'type=bind,source={directory / "releases"},target=/var/lib/vampiredatabase/frontend-releases,readonly',
                     '--mount', f'type=bind,source={ROOT / "docker/nginx/tunnel.conf"},target=/etc/nginx/conf.d/default.conf,readonly',
                     'nginx:1.31-alpine']); containers.append(names['web'])
                run(['docker', 'network', 'connect', ingress, names['web']])
                run(['docker', 'start', names['web']])
                data = json.loads(run(['docker', 'inspect', names['web']]))[0]
                port = data['NetworkSettings']['Ports']['80/tcp'][0]
                assert port['HostIp'] == '127.0.0.1'
                result = 'http://127.0.0.1:' + port['HostPort']
                for _ in range(60):
                    try:
                        with urllib.request.urlopen(result + '/index.html', timeout=2) as response:
                            if response.status == 200: return result
                    except OSError: time.sleep(.2)
                raise ValueError('Synthetic website did not become ready')
            origin = serve_assets(manifest)
            def fetch(path):
                with urllib.request.urlopen(origin + path, timeout=5) as response: return response.read()
            for _ in range(60):
                try: fetch('/login.html'); break
                except OSError: time.sleep(.2)
            def compose(args, timeout=8):
                try: return run(['docker', 'exec', names[args[2]], *args[3:]], timeout=timeout)
                except subprocess.CalledProcessError: raise ValueError('Synthetic DNS/database failure') from None
            assert database_api(compose, attempts=2, pause=lambda _: time.sleep(.2))
            release_assets.verify_public(manifest, origin, fetch)
            run(['node', str(ROOT / 'scripts/test-release-assets-browser.mjs'), origin], cwd=ROOT)
            # #82: real web recreation/rollback must leave all backend identities
            # and persistent synthetic storage unchanged, without another build.
            def preserved():
                result = {}
                for role in ('api', 'db', 'backup'):
                    value = json.loads(run(['docker', 'inspect', names[role]]))[0]
                    result[role] = {k: value[k] for k in ('Id', 'Image', 'Mounts')}
                return result
            before = preserved()
            source = directory / 'website-source'; source.mkdir()
            for args in (['init', '-q'], ['config', 'user.name', 'Synthetic'], ['config', 'user.email', 'synthetic@example.invalid'],
                         ['config', 'core.autocrlf', 'false']):
                run(['git', *args], cwd=source)
            (source / 'frontend/js').mkdir(parents=True)
            variants = []
            for version in ('A', 'B'):
                (source / 'frontend/index.html').write_text('<script type="module" src="/js/version.js"></script>' + version)
                (source / 'frontend/js/version.js').write_text('export const version="' + version + '";')
                run(['git', 'add', '.'], cwd=source); run(['git', 'commit', '-qm', 'Synthetic website ' + version], cwd=source)
                variants.append(release_assets.build(source, git(source, 'rev-parse', 'HEAD').decode().strip(), directory / 'releases'))
            for selected in (variants[0], variants[1], variants[0]):
                origin = serve_assets(selected)
                release_assets.verify_public(selected, origin, fetch)
                assert preserved() == before, 'Frontend activation/rollback recreated backend or storage'
                assert (storage / 'unchanged.txt').read_text() == 'Synthetic persistent database bytes'
                assert database_api(compose, attempts=2, pause=lambda _: time.sleep(.2))
            # A static UP must not hide an unavailable application database.
            run(['docker', 'exec', names['api'], 'python', '-c', "from pathlib import Path;Path('/tmp/database-down').touch()"])
            try: database_api(compose, attempts=1, pause=lambda _: None)
            except ValueError: pass
            else: raise AssertionError('Database failure was hidden by static health')
            run(['docker', 'exec', names['api'], 'rm', '/tmp/database-down'])
            run(['docker', 'network', 'disconnect', network, names['db']])
            try: database_api(compose, attempts=1, pause=lambda _: None)
            except ValueError: pass
            else: raise AssertionError('API DNS failure was ignored')
            print('PASS: local image descriptors, same-platform indexes, pinned recovery after tag drift, versioned browser assets, API database/DNS failure')
        finally:
            for name in reversed(containers):
                assert name.startswith(token)
                subprocess.run(['docker', 'rm', '-f', name], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            for created in reversed(created_networks):
                subprocess.run(['docker', 'network', 'rm', created], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            for tag in tags:
                subprocess.run(['docker', 'image', 'rm', tag], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


if __name__ == '__main__':
    main()
