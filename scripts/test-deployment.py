"""Exercise workflow PowerShell with mocked Git and Docker; never deploys."""
import os
from pathlib import Path
import subprocess
import yaml

root = Path(__file__).resolve().parents[1]
workflow = yaml.safe_load((root / ".github/workflows/deploy-production.yml").read_text())
steps = workflow["jobs"]["deploy-runner"]["steps"]
mock = r'''
$ErrorActionPreference = 'Stop'
$env:PROD_REPO_PATH = (Get-Location).Path
$env:DEPLOY_SHA = 'expected-sha'
$env:GITHUB_REPOSITORY = 'Sethani/vampiredatabase'
$env:GITHUB_TOKEN = 'synthetic-mock-token'
$env:PROD_WEB_MODE = $env:TEST_MODE
$env:DEPLOY_TRANSPORT = 'runner'
function git {
  $global:LASTEXITCODE = 0
  $command = $args -join ' '
  if ($env:TEST_CASE -eq 'fetch-failure' -and $command -like 'fetch*') { $global:LASTEXITCODE = 1 }
  if ($command -eq 'remote get-url origin') { 'https://github.com/Sethani/vampiredatabase.git' }
  if ($command -eq 'branch --show-current') { 'production' }
  if ($command -like 'status*' -and $env:TEST_CASE -eq 'dirty') { ' M tracked-file' }
  if ($command -eq 'rev-parse origin/production') {
    if ($env:TEST_CASE -eq 'stale') { 'newer-sha' } else { 'expected-sha' }
  }
  if ($command -like 'reset*') { Write-Output "RESET: $command" }
}
function docker {
  $global:LASTEXITCODE = 0
  $command = $args -join ' '
  Write-Output "DOCKER: $command"
  if ($env:TEST_CASE -eq 'missing-volume' -and $command -like 'volume inspect*') { $global:LASTEXITCODE = 1 }
  if ($env:TEST_CASE -eq 'backup-failure' -and $command -like '*exec -T backup*') { $global:LASTEXITCODE = 1 }
  if ($env:TEST_CASE -eq 'compose-failure' -and $command -like '*config --quiet*') { $global:LASTEXITCODE = 1 }
  if ($env:TEST_CASE -eq 'nginx-failure' -and $command -like '*exec -T web nginx -s reload') { $global:LASTEXITCODE = 1 }
  if ($env:TEST_CASE -eq 'up-failure' -and $command -like '*up -d*') { $global:LASTEXITCODE = 1 }
}
'''
for case in ('success', 'fetch-failure', 'dirty', 'stale', 'missing-volume', 'backup-failure', 'compose-failure', 'up-failure', 'nginx-failure'):
    for mode in ('certbot', 'tunnel', 'tunnel-container'):
        env = dict(os.environ, TEST_CASE=case, TEST_MODE=mode)
        result = subprocess.run(['powershell', '-NoProfile', '-Command', mock + steps[1]['run']], cwd=root, env=env, text=True, capture_output=True)
        assert (result.returncode == 0) == (case == 'success'), (case, mode, result.stdout, result.stderr)
        if case in ('fetch-failure', 'dirty', 'stale', 'missing-volume', 'backup-failure'):
            assert 'RESET:' not in result.stdout and 'up -d' not in result.stdout, result.stdout
        if case == 'success':
            selected = 'docker-compose.tunnel.yml' if mode in ('tunnel', 'tunnel-container') else 'docker-compose.prod.yml'
            if mode == 'tunnel-container':
                selected += ' -f docker-compose.tunnel-container.yml'
            assert selected + ' up -d --build --remove-orphans --wait' in result.stdout
            assert 'reset --hard expected-sha' in result.stdout
# The read-only check must never fetch, reset, back up or run containers.
result = subprocess.run(['powershell', '-NoProfile', '-Command', mock + steps[0]['run']], cwd=root, env=dict(os.environ, TEST_CASE='success', TEST_MODE='certbot'), text=True, capture_output=True)
assert result.returncode == 0, result.stderr
assert 'RESET:' not in result.stdout and 'up -d' not in result.stdout and 'exec -T backup' not in result.stdout
print('PASS: 27 deployment scenarios plus read-only runner check, with mocked Git and Docker')
