import fs from 'node:fs/promises';
import { createReadStream } from 'node:fs';
import { createHash, randomUUID } from 'node:crypto';
import path from 'node:path';

export const dumpName = /^vampiredatabase-prod-\d{8}-\d{6}-[A-Za-z0-9]{6}\.dump$/;
export async function checksum(file) {
  const hash = createHash('sha256');
  for await (const chunk of createReadStream(file)) hash.update(chunk);
  return hash.digest('hex');
}
async function exists(file) {
  try { await fs.access(file); return true; } catch (error) { if (error.code === 'ENOENT') return false; throw error; }
}
export async function writeJson(file, value) {
  const temporary = `${file}.${randomUUID()}.tmp`;
  try {
    await fs.writeFile(temporary, JSON.stringify(value, null, 2) + '\n', { flag: 'wx', mode: 0o600 });
    await fs.rename(temporary, file);
  } finally { await fs.rm(temporary, { force: true }); }
}
export function validateManifest(manifest) {
  if (!dumpName.test(manifest.name) || !/^[a-f0-9]{64}$/.test(manifest.sha256)
      || !Number.isSafeInteger(manifest.size) || manifest.size < 5
      || !Number.isFinite(Date.parse(manifest.createdAt))) throw new Error('Invalid completed-backup manifest');
}

export async function withLock(directory, work) {
  await fs.mkdir(directory, { recursive: true, mode: 0o700 });
  const file = path.join(directory, 'sync.lock');
  try {
    const handle = await fs.open(file, 'wx', 0o600);
    await handle.writeFile(JSON.stringify({ pid: process.pid }));
    await handle.close();
  } catch (error) {
    if (error.code !== 'EEXIST') throw error;
    const lock = JSON.parse(await fs.readFile(file, 'utf8'));
    if (!Number.isSafeInteger(lock.pid) || lock.pid < 1) throw new Error('Invalid backup lock; inspect the local state directory');
    try { process.kill(lock.pid, 0); } catch (failure) {
      if (failure.code !== 'ESRCH') throw failure;
      await fs.unlink(file);
      return withLock(directory, work);
    }
    throw new Error('Another offsite backup sync is running');
  }
  try { return await work(); } finally { await fs.unlink(file); }
}

// Copy only completed dumps. Never delete or rename the previous verified backup
// until a replacement has the expected size, format header and full SHA-256.
export async function syncLatest({ destination, stateDirectory, getManifest, download, now = () => new Date() }) {
  return withLock(stateDirectory, async () => {
    await fs.mkdir(destination, { recursive: true, mode: 0o700 });
    // Remove only this tool's interrupted transfer files, never historical backups.
    const uuid = '[a-f0-9-]{36}';
    for (const [directory, pattern] of [[stateDirectory, new RegExp(`^incoming-${uuid}\\.dump$`)],
      [destination, new RegExp(`^(?:\\.latest-${uuid}|latest\\.json\\.${uuid})\\.tmp$`)]]) {
      for (const entry of await fs.readdir(directory, { withFileTypes: true })) {
        if (entry.isFile() && pattern.test(entry.name)) await fs.unlink(path.join(directory, entry.name));
      }
    }
    const latest = path.join(destination, 'latest.dump');
    const manifestFile = path.join(destination, 'latest.json');
    const manifest = await getManifest();
    validateManifest(manifest);
    const copiedAt = now().toISOString();
    if (await exists(latest) && await checksum(latest) === manifest.sha256) {
      let previous = {};
      try { previous = JSON.parse(await fs.readFile(manifestFile, 'utf8')); } catch { /* Repair absent/interrupted metadata. */ }
      const metadata = { ...manifest, copiedAt: previous.sha256 === manifest.sha256 ? previous.copiedAt ?? copiedAt : copiedAt };
      await writeJson(manifestFile, metadata);
      return { changed: false, ...metadata };
    }
    const incoming = path.join(stateDirectory, `incoming-${randomUUID()}.dump`);
    const promotion = path.join(destination, `.latest-${randomUUID()}.tmp`);
    try {
      await download(manifest, incoming);
      if ((await fs.stat(incoming)).size !== manifest.size || await checksum(incoming) !== manifest.sha256) {
        throw new Error('Downloaded backup size or SHA-256 mismatch; previous backup preserved');
      }
      const handle = await fs.open(incoming, 'r');
      try {
        const header = Buffer.alloc(5);
        await handle.read(header, 0, 5, 0);
        if (header.toString() !== 'PGDMP') throw new Error('Backup is not a PostgreSQL custom-format dump');
      } finally { await handle.close(); }
      await fs.copyFile(incoming, promotion, fs.constants.COPYFILE_EXCL);
      const target = await fs.open(promotion, 'r+');
      try { await target.sync(); } finally { await target.close(); }
      if (await checksum(promotion) !== manifest.sha256) throw new Error('OneDrive staging verification failed; previous backup preserved');
      // Same-directory rename replaces the one managed dump, without an empty-file window.
      await fs.rename(promotion, latest);
      const metadata = { ...manifest, copiedAt };
      await writeJson(manifestFile, metadata);
      return { changed: true, ...metadata };
    } finally {
      await fs.rm(incoming, { force: true });
      await fs.rm(promotion, { force: true });
    }
  });
}
