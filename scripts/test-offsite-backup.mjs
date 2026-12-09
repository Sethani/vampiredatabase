import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { checksum, syncLatest, withLock } from './offsite-backup-lib.mjs';

const payload = text => Buffer.from(`PGDMP${text}`);
function manifest(data, suffix = 'ABC123') {
  return { name: `vampiredatabase-prod-20261209-031500-${suffix}.dump`, size: data.length,
    sha256: createHash('sha256').update(data).digest('hex'), createdAt: '2026-12-09T03:15:00Z' };
}
async function fixture(work) {
  const root = await fs.mkdtemp(path.join(os.tmpdir(), 'vampire-offsite-test-'));
  const destination = path.join(root, 'onedrive');
  const stateDirectory = path.join(root, 'state');
  const sync = (data, options = {}) => syncLatest({ destination, stateDirectory,
    getManifest: async () => manifest(data), download: async (_manifest, file) => fs.writeFile(file, data), ...options });
  try { await work({ root, destination, stateDirectory, sync }); } finally {
    const resolved = await fs.realpath(root);
    assert(resolved.startsWith(path.join(await fs.realpath(os.tmpdir()), 'vampire-offsite-test-')));
    await fs.rm(resolved, { recursive: true });
  }
}

test('stores one completed dump and checksum metadata', () => fixture(async ({ destination, sync }) => {
  const data = payload('first');
  assert.equal((await sync(data)).changed, true);
  assert.equal(await checksum(path.join(destination, 'latest.dump')), manifest(data).sha256);
  assert.deepEqual((await fs.readdir(destination)).sort(), ['latest.dump', 'latest.json']);
}));

test('replaces the previous dump only after complete verification', () => fixture(async ({ destination, sync }) => {
  await sync(payload('old'));
  const data = payload('new');
  await sync(data);
  assert.equal(await checksum(path.join(destination, 'latest.dump')), manifest(data).sha256);
  assert.equal((await fs.readdir(destination)).filter(file => file.endsWith('.dump')).length, 1);
}));

test('interrupted transfer preserves the last verified backup and removes partial files', () => fixture(async ({ destination, stateDirectory, sync }) => {
  const old = payload('old');
  await sync(old);
  await assert.rejects(sync(payload('new'), { download: async (_manifest, file) => {
    await fs.writeFile(file, payload('partial')); throw new Error('offline');
  } }), /offline/);
  assert.equal(await checksum(path.join(destination, 'latest.dump')), manifest(old).sha256);
  assert.deepEqual((await fs.readdir(destination)).sort(), ['latest.dump', 'latest.json']);
  assert.deepEqual(await fs.readdir(stateDirectory), []);
}));

test('checksum mismatch preserves the previous backup', () => fixture(async ({ destination, sync }) => {
  const old = payload('old');
  await sync(old);
  await assert.rejects(sync(payload('new'), { download: async (_manifest, file) => fs.writeFile(file, payload('bad')) }), /mismatch/);
  assert.equal(await checksum(path.join(destination, 'latest.dump')), manifest(old).sha256);
}));

test('rejects a matching hash that is not a PostgreSQL archive', () => fixture(async ({ destination, sync }) => {
  await assert.rejects(sync(Buffer.from('not a dump')), /custom-format/);
  assert.deepEqual(await fs.readdir(destination), []);
}));

test('unchanged current backup skips transfer and repairs missing metadata', () => fixture(async ({ destination, sync }) => {
  const data = payload('current');
  await sync(data);
  await fs.unlink(path.join(destination, 'latest.json'));
  assert.equal((await sync(data, { download: async () => { throw new Error('should not download'); } })).changed, false);
  assert.equal(JSON.parse(await fs.readFile(path.join(destination, 'latest.json'))).sha256, manifest(data).sha256);
}));

test('rejects unsafe remote filenames before downloading', () => fixture(async ({ sync }) => {
  const data = payload('new');
  await assert.rejects(sync(data, { getManifest: async () => ({ ...manifest(data), name: '../other.dump' }),
    download: async () => { throw new Error('must not download'); } }), /Invalid completed/);
}));

test('serializes overlapping manual and scheduled copies', () => fixture(async ({ stateDirectory }) => {
  await withLock(stateDirectory, async () => {
    await assert.rejects(withLock(stateDirectory, async () => {}), /already|running/);
  });
  await withLock(stateDirectory, async () => {});
}));

test('cleans interrupted staging files without pruning unrelated archives', () => fixture(async ({ destination, stateDirectory, sync }) => {
  await sync(payload('old'));
  await fs.writeFile(path.join(destination, '.latest-12345678-1234-1234-1234-123456789012.tmp'), 'partial');
  await fs.writeFile(path.join(stateDirectory, 'incoming-12345678-1234-1234-1234-123456789012.dump'), 'partial');
  await fs.writeFile(path.join(destination, 'historical-archive.dump'), 'unmanaged');
  await sync(payload('new'));
  assert.deepEqual((await fs.readdir(destination)).sort(), ['historical-archive.dump', 'latest.dump', 'latest.json']);
  assert.deepEqual(await fs.readdir(stateDirectory), []);
}));
