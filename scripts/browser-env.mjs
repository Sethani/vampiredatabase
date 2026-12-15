import { spawnSync } from 'node:child_process';
import { generateKeyPairSync, randomBytes } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import assert from 'node:assert/strict';
import { prebuiltImage, prebuiltCompose, validatePrebuilt } from './browser-image.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const directory = path.join(root, '.browser-testing');
const stateFile = path.join(directory, 'state.json');
const command = process.argv[2];
const backendImage = prebuiltImage(process.env.CI_BACKEND_IMAGE, process.env.CI);
const valid = ['up', 'down', 'test', 'status', 'logs'];
if (!valid.includes(command)) throw new Error(`Use: node scripts/browser-env.mjs ${valid.join('|')}`);

// Compose must never inherit production selectors or automatically read the real .env.
const env = { ...process.env };
for (const name of Object.keys(env)) {
  if (/^(COMPOSE_|APP_|DB_|JWT_|PROD_|TEST_|DEV_|TUNNEL_|BADGE_|BACKUP_|CLOUDFLARED_)/.test(name)) delete env[name];
}
function run(program, args, capture = false) {
  const result = spawnSync(program, args, { cwd: root, env, encoding: 'utf8', stdio: capture ? 'pipe' : 'inherit' });
  if (result.error || result.status !== 0) throw new Error(`${program} failed (${result.status}): ${result.error?.message ?? (capture ? result.stderr : 'see output')}`);
  return result.stdout?.trim();
}
const context = run('docker', ['context', 'show'], true);
const endpoint = JSON.parse(run('docker', ['context', 'inspect', context], true))[0].Endpoints.docker.Host;
if (process.env.DOCKER_HOST || !/^(npipe:\/\/|unix:\/\/)/.test(endpoint)) {
  throw new Error('Browser runner requires a local Docker context and no DOCKER_HOST override.');
}
run('docker', ['info', '--format', '{{.ServerVersion}}'], true);
function readState() {
  const state = JSON.parse(fs.readFileSync(stateFile, 'utf8'));
  if (state.root !== root || !/^vampire-browser-[a-f0-9]{12}$/.test(state.project)) throw new Error('Invalid browser environment ownership marker');
  return state;
}
function compose(state, args, capture = false) {
  return run('docker', ['compose', '--project-directory', root, '--env-file', path.join(directory, 'empty.env'),
    '-p', state.project, '-f', 'docker-compose.test.yml', '-f', 'docker-compose.browser.yml',
    ...(state.backendImage ? ['-f', path.join(directory, 'prebuilt.yml')] : []), ...args], capture);
}
function initialize() {
  fs.mkdirSync(directory, { recursive: true, mode: 0o700 });
  for (const child of ['users', 'keys']) fs.mkdirSync(path.join(directory, child), { recursive: true, mode: 0o700 });
  fs.writeFileSync(path.join(directory, 'empty.env'), '', { mode: 0o600 });
  const accounts = {};
  const roles = JSON.parse(fs.readFileSync(path.join(root, 'browser/roles.json'), 'utf8'));
  for (const [role, grants] of Object.entries(roles)) {
    accounts[role] = { username: `browser-${role}`, password: `${randomBytes(24).toString('base64url')}!9a` };
    fs.writeFileSync(path.join(directory, 'users', `${role}.json`), JSON.stringify({ ...accounts[role], ...grants }), { mode: 0o600 });
  }
  fs.writeFileSync(path.join(directory, 'accounts.json'), JSON.stringify(accounts), { mode: 0o600 });
  const keys = generateKeyPairSync('rsa', { modulusLength: 2048,
    publicKeyEncoding: { type: 'spki', format: 'pem' }, privateKeyEncoding: { type: 'pkcs8', format: 'pem' } });
  fs.writeFileSync(path.join(directory, 'keys/publicKey.pem'), keys.publicKey, { mode: 0o600 });
  fs.writeFileSync(path.join(directory, 'keys/privateKey.pem'), keys.privateKey, { mode: 0o600 });
  const state = { root, project: `vampire-browser-${randomBytes(6).toString('hex')}`, backendImage };
  if (backendImage) fs.writeFileSync(path.join(directory, 'prebuilt.yml'), prebuiltCompose(backendImage), { mode: 0o600 });
  fs.writeFileSync(stateFile, JSON.stringify(state), { mode: 0o600 });
  return state;
}
function validate(state) {
  compose(state, ['config', '--quiet']);
  // Validate the effective model, including future edits to the shared Test base.
  const model = JSON.parse(compose(state, ['config', '--format', 'json'], true));
  if (state.backendImage) validatePrebuilt(model, prebuiltImage(state.backendImage, process.env.CI));
  assert.deepEqual(Object.keys(model.services).sort(), ['api', 'db', 'web']);
  assert.equal(model.services.db.ports?.length ?? 0, 0, 'Browser DB must not publish host ports');
  assert.equal(model.services.api.ports?.length ?? 0, 0, 'Browser API must not publish host ports');
  assert.equal(model.services.web.ports.length, 1);
  assert.equal(model.services.web.ports[0].host_ip, '127.0.0.1');
  assert.equal(model.services.api.environment.DB_URL, 'jdbc:postgresql://db:5432/vampiredatabase');
  assert.equal(model.services.api.environment.APP_DIAGNOSTICS_SQL_ENABLED, 'false');
  assert.equal(model.services.api.environment.APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START, 'false');
  for (const [service, config] of Object.entries(model.services)) {
    for (const mount of config.volumes ?? []) {
      if (mount.type === 'bind') {
        const allowed = [path.join(root, 'frontend'), path.join(root, 'docker/nginx/dev.conf'),
          path.join(directory, 'users'), path.join(directory, 'keys')].map(value => value.replaceAll('\\', '/'));
        assert(allowed.includes(mount.source.replaceAll('\\', '/')), `Unexpected ${service} bind mount`);
        assert.equal(mount.read_only, true, 'Host sources must be read-only');
      } else {
        assert.equal(mount.type, 'volume');
        assert.equal(mount.source, 'browser-badges', 'Only isolated badge storage may be mounted');
        assert.equal(mount.target, service === 'web' ? '/var/lib/vampiredatabase/badges' : '/app/frontend/badges');
        assert.equal(Boolean(mount.read_only), service === 'web', 'Only API may write shared badges');
      }
    }
  }
  assert.equal(model.volumes['browser-badges'].name, `${state.project}_browser-badges`);
  assert.deepEqual(Object.keys(model.volumes), ['browser-badges']);
  assert.deepEqual(Object.keys(model.networks), ['default']);
  assert.equal(model.networks.default.name, `${state.project}_default`);
  assert(!model.networks.default.external, 'Browser network must be project-owned');
  for (const config of Object.values(model.services)) {
    assert.deepEqual(Object.keys(config.networks), ['default']);
    assert(!config.privileged && !config.network_mode, 'Host/privileged access is forbidden');
  }
}
async function start(state) {
  validate(state);
  compose(state, ['up', '-d', ...(state.backendImage ? ['--no-build', '--pull', 'never'] : ['--build'])]);
  // An API image rebuild can change its container IP while web is reused.
  compose(state, ['exec', '-T', 'web', 'nginx', '-t']);
  compose(state, ['exec', '-T', 'web', 'nginx', '-s', 'reload']);
  const binding = compose(state, ['port', 'web', '80'], true);
  if (!/^127\.0\.0\.1:\d+$/.test(binding)) throw new Error('Expected only a loopback web binding');
  state.baseURL = `http://${binding}`;
  fs.writeFileSync(stateFile, JSON.stringify(state), { mode: 0o600 });
  for (let attempt = 0; attempt < 120; attempt++) {
    try {
      const response = await fetch(`${state.baseURL}/api/health`, { signal: AbortSignal.timeout(2000) });
      if (response.ok) {
        console.log(`Synthetic browser environment: ${state.baseURL}\nProject: ${state.project}\nPrivate accounts: .browser-testing/accounts.json`);
        return;
      }
    } catch { /* API migrations may still be starting. */ }
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  throw new Error('API did not become ready; run npm run browser:logs');
}
function stop(state) {
  // Recheck names before deletion too: edited Compose files must not redirect cleanup.
  validate(state);
  compose(state, ['down', '--volumes', '--remove-orphans']);
  // This directory is owned by this runner and contains only generated credentials/state.
  const resolved = fs.realpathSync(directory);
  if (resolved !== directory) throw new Error('Refusing to delete redirected browser state directory');
  fs.rmSync(directory, { recursive: true });
}
let state;
try {
  if (command === 'test' && fs.existsSync(stateFile)) {
    throw new Error('Interactive browser environment already exists. Stop it with browser:down before a fresh suite; use npx playwright test to test it without resetting.');
  }
  if (command === 'up' || command === 'test') {
    state = fs.existsSync(stateFile) ? readState() : initialize();
    await start(state);
    if (command === 'test') {
      try {
        run(process.execPath, [path.join(root, 'node_modules/@playwright/test/cli.js'), 'test', ...process.argv.slice(3)]);
        if (process.env.CI === 'true' && process.env.RUNNER_TEMP && !state.backendImage) {
          const container = compose(state, ['ps', '-q', 'api'], true);
          const image = run('docker', ['inspect', '--format', '{{.Image}}', container], true);
          assert(/^sha256:[a-f0-9]{64}$/.test(image), 'Invalid tested backend image identity');
          fs.writeFileSync(path.join(process.env.RUNNER_TEMP, 'ci-tested-backend-id'), image, { mode: 0o600 });
        }
      } catch (error) {
        compose(state, ['logs', '--no-color', '--tail', '60', 'api', 'web']);
        throw error;
      } finally { stop(state); state = undefined; }
    }
  } else {
    if (!fs.existsSync(stateFile)) {
      if (command === 'down' || command === 'status') { console.log('No browser environment exists.'); process.exit(0); }
      throw new Error('Start browser:up first');
    }
    state = readState();
    if (command === 'down') stop(state);
    if (command === 'logs') compose(state, ['logs', '--no-color', '--tail', '200']);
    if (command === 'status') { compose(state, ['ps']); console.log(state.baseURL ?? 'Startup incomplete'); }
  }
} catch (error) {
  console.error(error.message);
  if (state && command === 'test') {
    try { compose(state, ['logs', '--no-color', '--tail', '60', 'api', 'web']); } catch { /* preserve original error */ }
    try { stop(state); } catch { console.error('Cleanup incomplete; run npm run browser:down.'); }
  }
  process.exitCode = 1;
}
