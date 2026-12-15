// Temporary synthetic server only; never accepts a Production URL or credentials.
import assert from 'node:assert/strict';
import {chromium} from '@playwright/test';
const origin = new URL(process.argv[2]);
assert.equal(origin.protocol, 'http:');
assert.equal(origin.hostname, '127.0.0.1');
const browser = await chromium.launch();
try {
  const page = await browser.newPage();
  const paths = [];
  await page.context().route('**/*', route => {
    const url = new URL(route.request().url());
    return url.origin === origin.origin ? route.continue() : route.abort();
  });
  page.on('request', request => paths.push(new URL(request.url()).pathname));
  await page.goto(origin.origin + '/login.html');
  await page.locator('#login-form').waitFor({state: 'visible'});
  await page.waitForFunction(() => document.documentElement.dataset.appState === 'ready');
  await page.locator('#show-register').click();
  assert(await page.locator('#register-form').isVisible());
  await page.locator('#show-login').click();
  assert(await page.locator('#login-form').isVisible());
  const theme = await page.locator('#theme-stylesheet').getAttribute('href');
  assert.match(theme, /^\/assets\/[a-f0-9]{40}\/css\/theme-business\.css$/);
  assert(paths.some(path => /^\/assets\/[a-f0-9]{40}\/js\/login-page\.js$/.test(path)));
  assert(!paths.some(path => /^\/(?:js|css)\//.test(path)), 'Shared imports must also be versioned');
  console.log('PASS: compiled login, transitive modules, dynamic theme and form handlers');
} finally {
  await browser.close();
}
