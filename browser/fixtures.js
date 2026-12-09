import { test as base, expect } from '@playwright/test';
import fs from 'node:fs';

export const accounts = JSON.parse(fs.readFileSync(new URL('../.browser-testing/accounts.json', import.meta.url), 'utf8'));
export const test = base.extend({
  page: async ({ page, baseURL }, use, testInfo) => {
    const diagnostics = [];
    // Keep diagnostics local and omit headers, bodies, query strings and console text:
    // those may contain credentials, tokens or user-entered values.
    const safePath = url => { try { return new URL(url).pathname; } catch { return '(unknown path)'; } };
    await page.context().route('**/*', route => {
      const url = new URL(route.request().url());
      return url.origin === baseURL || ['data:', 'blob:'].includes(url.protocol) ? route.continue() : route.abort('blockedbyclient');
    });
    page.on('console', message => { if (message.type() === 'error') diagnostics.push({ kind: 'console-error', location: safePath(message.location().url) }); });
    page.on('pageerror', () => diagnostics.push({ kind: 'uncaught-page-error' }));
    page.on('requestfailed', request => diagnostics.push({ kind: 'request-failed', method: request.method(), path: safePath(request.url()) }));
    page.on('response', response => { if (response.status() >= 400) diagnostics.push({ kind: 'http-error', status: response.status(), path: safePath(response.url()) }); });
    await use(page);
    fs.writeFileSync(testInfo.outputPath('diagnostics.json'), JSON.stringify(diagnostics, null, 2));
  }
});
export { expect };

export async function login(page, role) {
  // Switching roles must not let the login page reuse the previous refresh cookie.
  // Stop application scripts before clearing auth, so an in-flight refresh cannot
  // repopulate the previous user's token while the next login is starting.
  await page.goto('/css/layout.css');
  await page.evaluate(() => sessionStorage.clear());
  await page.context().clearCookies();
  await page.goto('/login.html');
  // Chromium applies HTML autofocus asynchronously. Wait for it before filling
  // the password so autofocus cannot redirect text into the username field.
  await expect(page.locator('#login-form input[name="username"]')).toBeFocused();
  await page.locator('#login-form input[name="username"]').fill(accounts[role].username);
  await page.locator('#login-form input[name="password"]').fill(accounts[role].password);
  await page.locator('#login-submit').click();
  await expect(page).not.toHaveURL(/login\.html/);
  await expect.poll(() => page.evaluate(() => Boolean(sessionStorage.getItem('vd.accessToken')))).toBe(true);
}

// Real browser session and backend authorization; never return token values to assertions/artifacts.
export async function api(page, method, url, body) {
  return page.evaluate(async ({ method, url, body }) => {
    const response = await fetch(url, { method, headers: { 'Content-Type': 'application/json',
      Authorization: `Bearer ${sessionStorage.getItem('vd.accessToken')}` }, ...(body === undefined ? {} : { body: JSON.stringify(body) }) });
    return { status: response.status, data: response.status === 204 ? null : await response.json().catch(() => null) };
  }, { method, url, body });
}
