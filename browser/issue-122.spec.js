import {test, expect, accounts} from './fixtures.js';

const translations = '**/api/references/site-elements/translations/**';

async function expectReady(page) {
  await expect(page.locator('#login-form')).toBeVisible();
  await expect(page.locator('#app-boot')).toBeHidden();
  await expect(page.locator('#login-form input[name="username"]')).toBeFocused();
}

test('issue 122: translation 500 and stale session still allow a real sign-in', async ({page, context, baseURL}) => {
  await context.addCookies([{name: 'vd_refresh_token', value: 'synthetic-invalid-refresh', url: baseURL}]);
  await page.addInitScript(() => {
    if (location.pathname.endsWith('/login.html')) sessionStorage.setItem('vd.accessToken', 'synthetic-expired-access');
  });
  const anonymousRequests = [];
  await page.route(translations, route => {
    if (!new URL(page.url()).pathname.endsWith('/login.html')) return route.fallback();
    anonymousRequests.push(!route.request().headers().authorization);
    return route.fulfill({status: 500, json: {message: 'Synthetic translation failure'}});
  });
  await page.goto('/login.html?language=NL');
  await expectReady(page);
  await expect(page.locator('#login-translation-status')).toContainText('You can still sign in.');
  expect(anonymousRequests).toEqual([true, true]);
  await page.locator('#login-form input[name="username"]').fill(accounts.reader.username);
  await page.locator('#login-form input[name="password"]').fill(accounts.reader.password);
  await page.locator('#login-submit').click();
  await expect(page).not.toHaveURL(/login\.html/);
  await expect(page.locator('#search-text')).toBeVisible();
});

test('issue 122: a translation network error leaves working form validation', async ({page}) => {
  await page.route(translations, route => route.abort('failed'));
  await page.goto('/login.html');
  await expectReady(page);
  await expect(page.locator('#login-translation-status')).toBeVisible();
  await page.locator('#login-submit').click();
  await expect(page.locator('#login-status')).toHaveText('Username and password are required.');
  await page.locator('#show-register').click();
  await expect(page.locator('#register-form')).toBeVisible();
});

test('issue 122: pending translations and session lookup never block interaction', async ({page}) => {
  const held = [];
  await page.route(translations, route => { held.push(route); });
  await page.route('**/api/me', route => { held.push(route); });
  await page.goto('/login.html');
  await expectReady(page);
  await page.locator('#show-register').click();
  await expect(page.locator('#register-form')).toBeVisible();
  await page.locator('#show-login').click();
  await page.locator('#login-submit').click();
  await expect(page.locator('#login-status')).toHaveText('Username and password are required.');
  // Exercise the real abort deadline, including an API response that never arrives.
  await expect(page.locator('#login-translation-status')).toBeVisible({timeout: 15000});
  await Promise.all(held.map(route => route.abort().catch(() => {})));
});

test('issue 122: login API errors are visible when translations also fail', async ({page}) => {
  await page.route(translations, route => route.fulfill({status: 500, json: {message: 'Unavailable'}}));
  await page.route('**/api/auth/login', route => route.fulfill({status: 503, json: {message: 'Sign-in is temporarily unavailable.'}}));
  await page.goto('/login.html');
  await expectReady(page);
  await page.locator('#login-form input[name="username"]').fill('synthetic-user');
  await page.locator('#login-form input[name="password"]').fill('synthetic-not-a-credential');
  await page.locator('#login-submit').click();
  await expect(page.locator('#login-status')).toHaveText('Sign-in is temporarily unavailable.');
  await expect(page.locator('#login-submit')).toBeEnabled();
});

test('issue 122: healthy translations still apply after the form is ready', async ({page}) => {
  await page.route(translations, route => route.fulfill({json: [
    {translationKey: 'sign-in', translation: 'Synthetic translated sign-in'},
    {translationKey: 'login', translation: 'Synthetic translated login'}
  ]}));
  await page.goto('/login.html?language=NL');
  await expectReady(page);
  await expect(page.locator('#login-submit')).toHaveText('Synthetic translated sign-in');
  await expect(page).toHaveTitle('Fionanet - Synthetic translated login');
  await expect(page.locator('#login-translation-status')).toBeHidden();
});
