import { test } from 'node:test';
import assert from 'node:assert/strict';
import { prebuiltImage, prebuiltCompose, validatePrebuilt, frontendImage, postgresImage } from './browser-image.mjs';

const image = 'sha256:' + 'a'.repeat(64);
test('prebuilt backend cannot select a tag, remote reference or local interactive environment', () => {
  for (const invalid of ['latest', 'app:latest', 'registry.invalid/app@' + image, image + '\nprivileged: true']) {
    assert.throws(() => prebuiltImage(invalid, 'true'));
  }
  assert.throws(() => prebuiltImage(image, undefined));
  assert.equal(prebuiltImage(image, 'true'), image);
  assert.equal(prebuiltImage(undefined, undefined), undefined);
});

test('backend build is removed and exact local identities are required', () => {
  assert.match(prebuiltCompose(image), /build: !reset null/);
  const model = { services: { api: { image }, web: { image: frontendImage }, db: { image: postgresImage } } };
  validatePrebuilt(model, image);
  for (const change of [m => m.services.api.build = { context: '.' }, m => m.services.api.image = 'app:latest',
    m => m.services.web.image = 'nginx:latest', m => m.services.web.volumes = [{type: 'bind', source: './frontend'}],
    m => m.services.db.image = 'postgres:latest']) {
    const changed = structuredClone(model);
    change(changed);
    assert.throws(() => validatePrebuilt(changed, image));
  }
});
