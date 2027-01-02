import {test, expect, login, api} from './fixtures.js';

for (const kind of ['info', 'tag']) {
  test(`issue 164: save unrelated fields around creator-private ${kind} without granting write access`, async ({page}) => {
    test.setTimeout(90000);
    let tag;
    if (kind === 'tag') {
      await login(page, 'admin');
      const category = await api(page, 'POST', '/api/admin/index/categories', {name: `Issue164 ${Date.now()}`, menu: true});
      expect(category.status).toBe(201);
      const createdTag = await api(page, 'POST', '/api/admin/index/tags', {name: 'Protected synthetic tag', categoryId: category.data.id, rankPoints: 0});
      expect(createdTag.status).toBe(201);
      tag = createdTag.data;
    }
    await login(page, 'creator');
    const types = await api(page, 'GET', '/api/references/info-types');
    const first = types.data.find(item => item.displayName === 'First name');
    const last = types.data.find(item => item.displayName === 'Last name');
    expect(first).toBeTruthy();
    expect(last).toBeTruthy();
    const created = await api(page, 'POST', '/api/person', {privacyInd: false,
      infos: [{indexId: first.id, value: 'Issue164 synthetic person', privacyInd: kind === 'info'}],
      tags: tag ? [{indexId: tag.id, currentInd: true, privacyInd: true}] : []});
    expect(created.status).toBe(201);
    const id = created.data.id;
    const collection = kind === 'info' ? 'infos' : 'tags';
    const protectedField = created.data[collection][0];

    await login(page, 'owner');
    await page.goto(`/person-editor.html?id=${id}`);
    const protectedRow = page.locator(kind === 'info' ? '#editor-info-list .editor-card-row' : '#editor-tag-list .editor-card-row').first();
    await expect(protectedRow.locator('select').first()).toBeDisabled();
    await page.locator('#add-info-button').click();
    const surname = page.locator('#editor-info-list .editor-card-row').last();
    await surname.locator('.editor-form-grid select').selectOption(last.id);
    await surname.locator('.editor-form-grid input[type="text"]').fill('Saved surname');
    const [saved] = await Promise.all([
      page.waitForResponse(response => response.request().method() === 'PUT' && new URL(response.url()).pathname === `/api/person/${id}`),
      page.locator('#save-person-button').click()
    ]);
    expect(saved.status()).toBe(200);
    expect(saved.request().postDataJSON()[collection].some(item => item.id === protectedField.id)).toBe(false);
    await expect(page).toHaveURL(new RegExp(`/person.html\\?id=${id}`));
    const after = await api(page, 'GET', `/api/person/${id}`);
    expect(after.data.infos.some(item => item.indexId === last.id && item.value === 'Saved surname')).toBe(true);
    expect(after.data[collection].find(item => item.id === protectedField.id)).toEqual(protectedField);

    // Forged aggregate writes still cannot modify the protected field, and a
    // rejected request must not delete the unrelated surname or other fields.
    const forged = {privacyInd: false, infos: [], tags: [], [collection]: [{id: protectedField.id, indexId: protectedField.indexId,
      ...(kind === 'info' ? {value: 'Forged change'} : {}), currentInd: true, privacyInd: false}]};
    expect([403, 404]).toContain((await api(page, 'PUT', `/api/person/${id}`, forged)).status);
    expect((await api(page, 'GET', `/api/person/${id}`)).data).toEqual(after.data);
    expect([403, 404]).toContain((await api(page, 'DELETE', `/api/${kind}/${protectedField.id}`)).status);

    // Ownership still grants the original creator the existing delete right.
    await login(page, 'creator');
    expect((await api(page, 'DELETE', `/api/${kind}/${protectedField.id}`)).status).toBe(204);
  });
}
