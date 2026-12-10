import fs from 'node:fs/promises';
import path from 'node:path';
import { spawn, execFileSync } from 'node:child_process';
import { pipeline } from 'node:stream/promises';
import { createWriteStream } from 'node:fs';
import { syncLatest, writeJson } from './offsite-backup-lib.mjs';
import { backupNotice, noticeDelivered } from './backup-notifications.mjs';
import { fileURLToPath } from 'node:url';
import { copyHeartbeat, recordHeartbeat } from './backup-heartbeat.mjs';

const args = process.argv.slice(2);
if (args.length !== 2 || args[0] !== '--config') throw new Error('Usage: node offsite-backup.mjs --config <local-config.json>');
const config = JSON.parse(await fs.readFile(args[1], 'utf8'));
for (const name of ['destination', 'stateDirectory', 'sshExecutable']) {
  if (!path.isAbsolute(config[name])) throw new Error(`${name} must be absolute`);
}
if (!/^100\.(?:6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.\d{1,3}\.\d{1,3}$/.test(config.tailscaleAddress)
    || config.tailscaleAddress.split('.').some(part => Number(part) > 255)
    || !/^[A-Za-z0-9._-]+$/.test(config.sshAlias) || !/^[A-Za-z0-9._-]+$/.test(config.hostKeyAlias)) {
  throw new Error('Expected a Tailscale IPv4 destination and safe SSH aliases');
}
if (path.resolve(config.destination) === path.resolve(config.stateDirectory)) throw new Error('Keep transfer staging outside the OneDrive destination');
const sshOptions = ['-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=yes', '-o', 'ConnectTimeout=15',
  '-o', 'ServerAliveInterval=15', '-o', 'ServerAliveCountMax=2', '-o', `HostName=${config.tailscaleAddress}`,
  '-o', `HostKeyAlias=${config.hostKeyAlias}`,
  ...(config.sshUser ? ['-l', config.sshUser] : []),
  ...(config.identityFile ? ['-i', config.identityFile, '-o', 'IdentitiesOnly=yes'] : []), config.sshAlias];
if (config.identityFile && !path.isAbsolute(config.identityFile)) throw new Error('Backup identity must be an absolute path');
if (config.sshUser && !/^[a-z][a-z0-9-]*$/.test(config.sshUser)) throw new Error('Invalid backup SSH user');
// Executed in memory through stdin. No scripts, credentials or settings are written on the VPS.
const manifestScript = `import pathlib, re, hashlib, json, datetime, os
root = pathlib.Path('/opt/backups/vampire-database')
files = [p for p in root.iterdir() if p.is_file() and not p.is_symlink() and re.fullmatch(r'vampiredatabase-prod-\\d{8}-\\d{6}-[A-Za-z0-9]{6}\\.dump', p.name)]
if not files: raise RuntimeError('No completed database backup found')
latest = max(files, key=lambda p: (p.stat().st_mtime_ns, p.name))
with latest.open('rb') as handle:
    before = os.fstat(handle.fileno())
    digest = hashlib.file_digest(handle, 'sha256').hexdigest()
    after = os.fstat(handle.fileno())
    if (before.st_size, before.st_mtime_ns) != (after.st_size, after.st_mtime_ns): raise RuntimeError('Backup changed during verification')
print(json.dumps(dict(name=latest.name, size=after.st_size, sha256=digest, createdAt=datetime.datetime.fromtimestamp(after.st_mtime, datetime.timezone.utc).isoformat())))
`;
async function ssh(command, input, output) {
  const child = spawn(config.sshExecutable, [...sshOptions, command], { windowsHide: true, stdio: ['pipe', 'pipe', 'pipe'] });
  let errors = '';
  let text = '';
  child.stderr.on('data', chunk => { if (errors.length < 4096) errors += chunk.toString(); });
  const closed = new Promise((resolve, reject) => {
    child.on('error', reject);
    child.on('close', code => code === 0 ? resolve() : reject(new Error(`SSH backup read failed (${code}): ${errors.trim()}`)));
  });
  const timer = setTimeout(() => child.kill(), 120000);
  child.stdin.on('error', () => { /* exit/error is reported through closed */ });
  child.stdin.end(input ?? '');
  try {
    if (output) {
      await Promise.all([closed, pipeline(child.stdout, createWriteStream(output, { flags: 'wx', mode: 0o600 }))]);
    } else {
      child.stdout.on('data', chunk => { text += chunk.toString(); });
      await closed;
    }
    return text;
  } finally { clearTimeout(timer); if (child.exitCode === null) child.kill(); }
}
const statusFile = path.join(config.stateDirectory, 'status.json');
await fs.mkdir(config.stateDirectory, { recursive: true, mode: 0o700 });
let previous = {};
try { previous = JSON.parse(await fs.readFile(statusFile, 'utf8')); } catch { /* First run. */ }
async function notify(status) {
  if (!config.notifications || process.platform !== 'win32') return;
  const file = path.join(config.stateDirectory, 'notifications.json');
  let prior = {};
  try { prior = JSON.parse(await fs.readFile(file, 'utf8')); } catch { /* First run. */ }
  const decision = backupNotice(prior, status);
  let state = decision.state;
  if (decision.notice) {
    try {
      execFileSync(path.join(process.env.SystemRoot, 'System32/WindowsPowerShell/v1.0/powershell.exe'),
        ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-File', fileURLToPath(new URL('./backup-notify.ps1', import.meta.url))],
        { windowsHide: true, input: JSON.stringify({ kind: decision.notice, statusFile }), stdio: ['pipe', 'ignore', 'ignore'], timeout: 15000 });
      state = noticeDelivered(state, decision.notice);
    } catch { state.deliveryFailed = true; /* Transfers and retry exit codes remain authoritative. */ }
  }
  await writeJson(file, state);
}
try {
  const result = await syncLatest({
    destination: config.destination, stateDirectory: config.stateDirectory,
    getManifest: async () => JSON.parse(await ssh(config.restrictedIdentity ? 'manifest' : 'python3 -', config.restrictedIdentity ? undefined : manifestScript)),
    download: async (manifest, output) => ssh(config.restrictedIdentity ? `download ${manifest.name}` : `cat -- '/opt/backups/vampire-database/${manifest.name}'`, undefined, output)
  });
  if (process.platform === 'win32') {
    // Keep this offsite copy on the laptop, even with OneDrive Files On-Demand.
    for (const file of ['latest.dump', 'latest.json']) {
      execFileSync(path.join(process.env.SystemRoot, 'System32/attrib.exe'), ['+P', '-U', path.join(config.destination, file)], { windowsHide: true });
    }
  }
  const ageHours = (Date.now() - Date.parse(result.createdAt)) / 3600000;
  const status = { lastAttempt: new Date().toISOString(), lastSuccess: new Date().toISOString(),
    source: result.name, sha256: result.sha256, sourceCreatedAt: result.createdAt,
    changed: result.changed, stale: ageHours > 36, destination: path.join(config.destination, 'latest.dump') };
  await writeJson(statusFile, status);
  console.log(`${result.changed ? 'Updated' : 'Already current'}: latest.dump; SHA-256 ${result.sha256}; source age ${ageHours.toFixed(1)} hours.`);
  await notify(status).catch(() => {});
  // Monitoring never changes backup success, freshness policy or retry exit codes.
  try {
    const outcome=await copyHeartbeat({urlFile:config.heartbeatUrlFile,archive:path.join(config.destination,'latest.dump'),manifest:result});
    await recordHeartbeat(config.stateDirectory,outcome);
  } catch { /* Private monitoring status is best-effort, just like transport. */ }
  if (status.stale) { console.error('Latest available VPS dump is older than 36 hours; check the production backup schedule.'); process.exitCode = 2; }
} catch (error) {
  const status = { ...previous, lastAttempt: new Date().toISOString(), error: error.message };
  await writeJson(statusFile, status);
  await notify(status).catch(() => {});
  console.error(error.message);
  process.exitCode = 1;
}
