import { test, expect, login, api } from './fixtures.js';

test('browser fixture blocks requests outside the synthetic origin', async ({ page }) => {
  await page.goto('/css/layout.css');
  const failed = page.waitForEvent('requestfailed', request => request.url() === 'https://example.invalid/');
  expect(await page.evaluate(() => fetch('https://example.invalid/').then(() => false, () => true))).toBe(true);
  expect((await failed).failure().errorText).toContain('ERR_BLOCKED_BY_CLIENT');
});

for (const role of ['reader', 'writer', 'keeper', 'developer', 'admin', 'owner']) {
  test(`${role} can log in and open people search`, async ({ page }) => {
    await login(page, role);
    await expect(page.locator('#search-text')).toBeVisible();
    await expect(page.locator('#result-count')).toContainText('People');
    await page.locator('#toggle-search-advanced').click();
    await page.locator('#toggle-fields').click();
    await page.locator('#add-info-field-select').selectOption({ index: 1 });
    await page.locator('#add-info-field-button').click();
    await page.locator('#search-text').fill('Ada');
    await page.locator('#search-form button[type="submit"]').click();
    const person = page.locator('#search-results tbody tr').first();
    await expect(person).toBeVisible();
    await person.click();
    await expect(page.locator('#person-title')).not.toHaveText('Person');
    await page.getByRole('button', { name: `browser-${role}`, exact: true }).click();
    await page.locator('#top-menu .menu-action').click();
    await expect(page).toHaveURL(/login\.html/);
    await page.goto('/index.html');
    await expect(page).toHaveURL(/login\.html/);
  });
}

test('reader cannot create a person; writer can', async ({ page }) => {
  await login(page, 'reader');
  expect((await api(page, 'POST', '/api/person', { privacyInd: false })).status).toBe(403);
  await login(page, 'writer');
  const types = await api(page, 'GET', '/api/references/info-types');
  const firstName = types.data.find(item => item.displayName === 'First name');
  expect(firstName).toBeTruthy();
  const created = await api(page, 'POST', '/api/person', { privacyInd: false,
    infos: [{ indexId: firstName.id, value: 'Browser writer initial', privacyInd: false }], tags: [] });
  expect(created.status).toBe(201);
  const updated = await api(page, 'PUT', `/api/person/${created.data.id}`, { privacyInd: false,
    infos: [{ id: created.data.infos[0].id, indexId: firstName.id, value: 'Browser writer edited', privacyInd: false }], tags: [] });
  expect(updated.status).toBe(200);
  expect((await api(page, 'GET', `/api/person/${created.data.id}`)).data.infos[0].value).toBe('Browser writer edited');
  await page.goto(`/person.html?id=${created.data.id}`);
  await expect(page.locator('#person-info-list')).toContainText('Browser writer edited');
});

test('creator-private field is readable by Owner but editable only by creator', async ({ page }) => {
  await login(page, 'creator');
  const types = await api(page, 'GET', '/api/references/info-types');
  expect(types.status).toBe(200);
  const firstName = types.data.find(item => item.displayName === 'First name');
  expect(firstName).toBeTruthy();
  const value = 'Browser creator private value';
  const created = await api(page, 'POST', '/api/person', { privacyInd: false,
    infos: [{ indexId: firstName.id, value, privacyInd: true }], tags: [] });
  expect(created.status).toBe(201);
  const id = created.data.id;
  const infoId = created.data.infos[0].id;
  expect(created.data.infos[0].value).toBe(value);
  await login(page, 'writer');
  const hidden = await api(page, 'GET', `/api/person/${id}`);
  expect(hidden.status).toBe(200);
  expect(hidden.data.infos).toHaveLength(0);
  expect([403, 404]).toContain((await api(page, 'DELETE', `/api/info/${infoId}`)).status);
  await login(page, 'owner');
  const visible = await api(page, 'GET', `/api/person/${id}`);
  expect(visible.status).toBe(200);
  expect(visible.data.infos[0].value).toBe(value);
  await page.goto(`/person.html?id=${id}`);
  await expect(page.locator('#person-info-list')).toContainText(value);
  expect([403, 404]).toContain((await api(page, 'DELETE', `/api/info/${infoId}`)).status);
  expect((await api(page, 'GET', `/api/person/${id}`)).data.infos[0].value).toBe(value);
  await login(page, 'creator');
  expect((await api(page, 'DELETE', `/api/info/${infoId}`)).status).toBe(204);
});

test('Keeper security grants restrict data independently of application permissions', async ({ page }) => {
  await login(page, 'owner');
  const security = await api(page, 'GET', '/api/references/data-security');
  expect(security.status).toBe(200);
  const keeper = security.data.find(item => (item.name ?? item.displayName) === 'Keeper');
  expect(keeper).toBeTruthy();
  const created = await api(page, 'POST', '/api/person', { indexDataSecurityId: keeper.id, privacyInd: false, infos: [], tags: [] });
  expect(created.status).toBe(201);
  await login(page, 'writer');
  expect([403, 404]).toContain((await api(page, 'GET', `/api/person/${created.data.id}`)).status);
  await login(page, 'keeper');
  expect((await api(page, 'GET', `/api/person/${created.data.id}`)).status).toBe(200);
});
