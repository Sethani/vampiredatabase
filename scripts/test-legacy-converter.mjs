import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const run = args => spawnSync(process.execPath, [path.join(root, 'scripts/generate-legacy-seed.mjs'), ...args], { encoding: 'utf8' });

test('converter requires external inputs, never overwrites migrations and uses synthetic SQL', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'vampire-synthetic-import-'));
  try {
    const input = path.join(dir, 'synthetic.sql');
    const output = fs.mkdirSync(path.join(dir, 'output')) || path.join(dir, 'output');
    // Invented IDs and reserved-domain data, not anonymized production rows.
    fs.writeFileSync(input, "INSERT INTO `ba_customizable_info_types` (`info_type_id`, `name`) VALUES ('10000000-0000-0000-0000-000000000001', 'email');\n" +
      "INSERT INTO `db_persons` (`person_id`, `security_type_id`, `seen_from`, `made_by_id`, `seen_until`, `deleted_by_id`) VALUES ('10000000-0000-0000-0000-000000000002', NULL, '2026-01-01 00:00:00', NULL, NULL, NULL);\n" +
      "INSERT INTO `db_customizable_info` (`info_id`, `info_type_id`, `person_id`, `data`, `security_type_id`, `seen_from`, `made_by_id`, `seen_until`, `deleted_by_id`) VALUES ('10000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002', 'fixture@example.invalid', NULL, '2026-01-01 00:00:00', NULL, NULL, NULL);\n");
    assert.notEqual(run([]).status, 0);
    assert.notEqual(run(['--input', input, '--output-directory', root]).status, 0);
    const result = run(['--input', input, '--output-directory', output]);
    assert.equal(result.status, 0, 'synthetic conversion failed');
    const migration = fs.readFileSync(path.join(output, 'V1__import_legacy_dump.sql'), 'utf8');
    assert(migration.includes('fixture@example.invalid'));
    assert(fs.existsSync(path.join(output, 'V2__convert_legacy_private_security_to_privacy.sql')));
    assert(!result.stdout.includes('fixture@example.invalid'));
    assert.notEqual(run(['--input', input, '--output-directory', output]).status, 0);
    assert.equal(fs.readFileSync(path.join(output, 'V1__import_legacy_dump.sql'), 'utf8'), migration);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});
