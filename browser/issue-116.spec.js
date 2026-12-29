import {test, expect, login, api} from './fixtures.js';
import {randomUUID} from 'node:crypto';

// Every image is drawn here; no production artwork is a test or build input.
async function upload(page, method, url, fields, size, colour) {
  return page.evaluate(async ({method, url, fields, size, colour}) => {
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = size;
    const context = canvas.getContext('2d');
    context.fillStyle = colour;
    context.fillRect(0, 0, size, size);
    const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/png'));
    const body = new FormData();
    for (const [key, value] of Object.entries(fields)) body.append(key, String(value));
    body.append('badgeFile', blob, 'synthetic-badge.png');
    const response = await fetch(url, {method, body,
      headers: {Authorization: `Bearer ${sessionStorage.getItem('vd.accessToken')}`}});
    return {status: response.status, data: await response.json().catch(() => null)};
  }, {method, url, fields, size, colour});
}

async function imageResult(page, filename) {
  return page.evaluate(async filename => {
    const response = await fetch(`/badges/${encodeURIComponent(filename)}`);
    const data = await response.arrayBuffer();
    const digest = await crypto.subtle.digest('SHA-256', data);
    return {status: response.status, type: response.headers.get('Content-Type'),
      digest: Array.from(new Uint8Array(digest), b => b.toString(16).padStart(2, '0')).join('')};
  }, filename);
}

async function uploadInEditor(page, fields, size, colour, id = null) {
  await page.goto('/admin-indexes.html');
  // Navigation appears before the initial reference-data load finishes. Wait for
  // its first table render so that completion cannot replace partially filled fields.
  await expect(page.locator('#index-table .admin-index-row').first()).toBeVisible();
  await page.locator('[data-index-type="tags"]').click();
  if (id) {
    await page.locator('#index-table tbody tr').filter({hasText: fields.name})
      .getByRole('button', {name: 'Edit', exact: true}).click();
  }
  await page.locator('#index-editor-fields [name="name"]').fill(fields.name);
  await page.locator('#index-editor-fields [name="categoryId"]').selectOption(fields.categoryId);
  await page.locator('#index-editor-fields [name="rankPoints"]').fill(String(fields.rankPoints));
  const png = await page.evaluate(({size, colour}) => {
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = size;
    const context = canvas.getContext('2d');
    context.fillStyle = colour;
    context.fillRect(0, 0, size, size);
    return canvas.toDataURL('image/png').split(',')[1];
  }, {size, colour});
  await page.locator('[name="badgeUpload"]').setInputFiles({
    name: 'synthetic-badge.png', mimeType: 'image/png', buffer: Buffer.from(png, 'base64')
  });
  const url = `/api/admin/index/tags${id ? `/${id}` : ''}`;
  const response = page.waitForResponse(r => new URL(r.url()).pathname === url
    && r.request().method() === (id ? 'PUT' : 'POST'));
  await page.locator('#index-editor-form button[type="submit"]').click();
  const saved = await response;
  expect(saved.request().headers()['content-type']).toMatch(/^multipart\/form-data; boundary=/);
  return {status: saved.status(), data: await saved.json()};
}

async function expectBadge(page, personId, filename, size) {
  await page.goto(`/person.html?id=${personId}`);
  const image = page.locator('#person-badge-list img.badge-image');
  await expect(image).toHaveCount(1);
  await expect(image).toHaveAttribute('src', `/badges/${encodeURIComponent(filename)}`);
  await image.scrollIntoViewIfNeeded();
  await expect.poll(() => image.evaluate(img => img.complete && img.naturalWidth)).toBe(size);
  const result = await imageResult(page, filename);
  expect(result.status).toBe(200);
  expect(result.type).toContain('image/png');
  return result;
}

test('issue 116: assigned external badges render, upload and replace without changing permissions', async ({page}) => {
  test.setTimeout(60000);
  await login(page, 'admin');
  const categories = await api(page, 'GET', '/api/admin/index/categories');
  expect(categories.status).toBe(200);
  const category = categories.data.find(item => !item.indexDataSecurityId);
  expect(category).toBeTruthy();
  const fields = {name: `Synthetic badge regression ${randomUUID()}`, categoryId: category.id, rankPoints: 0};
  const created = await uploadInEditor(page, fields, 2, '#c02030');
  expect(created.status).toBe(201);
  const tag = created.data;
  const originalFilename = tag.badgeFilename;
  const person = await api(page, 'POST', '/api/person', {privacyInd: false, infos: [],
    tags: [{indexId: tag.id, privacyInd: false, currentInd: true}]});
  expect(person.status).toBe(201);

  // The file already exists when assigned: a reader needs no upload/admin permission to render it.
  await login(page, 'reader');
  const original = await expectBadge(page, person.data.id, originalFilename, 2);
  await page.locator('#person-badge-list a.badge-link').click();
  await expect(page.locator('#result-count')).toContainText('People');
  if (await page.locator('#toggle-search-advanced').getAttribute('aria-expanded') !== 'true') {
    await page.locator('#toggle-search-advanced').click();
  }
  await page.locator('#toggle-fields').click();
  await page.locator('#add-tag-field-select').selectOption(category.id);
  await page.locator('#add-tag-field-button').click();
  if (await page.locator('#toggle-badges').getAttribute('aria-pressed') !== 'true') {
    await page.locator('#toggle-badges').click();
  }
  const searchImage = page.locator('#search-results img.badge-image');
  await expect(searchImage).toHaveCount(1);
  await searchImage.scrollIntoViewIfNeeded();
  await expect.poll(() => searchImage.evaluate(img => img.complete && img.naturalWidth)).toBe(2);
  expect((await upload(page, 'PUT', `/api/admin/index/tags/${tag.id}`, fields, 3, '#2040c0')).status).toBe(403);
  expect((await imageResult(page, originalFilename)).digest).toBe(original.digest);

  await login(page, 'admin');
  const replaced = await uploadInEditor(page, fields, 3, '#2040c0', tag.id);
  expect(replaced.status).toBe(200);
  expect(replaced.data.badgeFilename).not.toBe(originalFilename);
  await login(page, 'reader');
  const replacement = await expectBadge(page, person.data.id, replaced.data.badgeFilename, 3);
  expect(replacement.digest).not.toBe(original.digest);
  expect((await imageResult(page, originalFilename)).digest).toBe(original.digest);
  const missing = await imageResult(page, 'missing-synthetic-badge.png');
  expect(missing.status).toBe(404);
});
