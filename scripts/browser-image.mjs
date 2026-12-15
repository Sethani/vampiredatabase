import assert from 'node:assert/strict';

export const postgresImage = 'postgres:18-alpine@sha256:4239b4eefbca93fc6c8acc998198c6fdccfdf74d1c05f4aebf882998bdc01411';
export const frontendImage = 'ci-vampire-frontend';

export function prebuiltImage(value, ci) {
  if (!value) return undefined;
  assert(ci === 'true' && /^sha256:[a-f0-9]{64}$/.test(value), 'Prebuilt backend requires CI and an immutable local image ID');
  return value;
}

export function prebuiltCompose(image) {
  prebuiltImage(image, 'true');
  return `services:
  api:
    image: ${image}
    build: !reset null
  web:
    image: ${frontendImage}
    volumes: !override
      - browser-badges:/var/lib/vampiredatabase/badges:ro
  db:
    image: ${postgresImage}
`;
}

export function validatePrebuilt(model, image) {
  assert.equal(model.services.api.image, image);
  assert(!model.services.api.build, 'Prebuilt frontend tests must never build the backend');
  assert.equal(model.services.web.image, frontendImage);
  assert(!(model.services.web.volumes ?? []).some(mount => mount.type === 'bind'), 'Frontend image must serve its built assets');
  assert.equal(model.services.db.image, postgresImage);
}
