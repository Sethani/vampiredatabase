import { chromium } from '@playwright/test';
import fs from 'node:fs';
import { redact } from '../browser/private-output.js';

const root = new URL('../', import.meta.url);
const state = JSON.parse(fs.readFileSync(new URL('.browser-testing/state.json', root), 'utf8'));
const accounts = JSON.parse(fs.readFileSync(new URL('.browser-testing/accounts.json', root), 'utf8'));
const role = process.argv[2] ?? 'reader';
if (!accounts[role]) throw new Error('Choose a role from browser/roles.json');
const origin = new URL(state.baseURL);
if (origin.protocol !== 'http:' || origin.hostname !== '127.0.0.1') throw new Error('Expected generated loopback environment');
const check = process.argv.includes('--check');
const browser = await chromium.launch({ headless: check });
const page = await browser.newPage({ serviceWorkers: 'block' });
const outputDirectory = new URL('.browser-results/', root);
fs.mkdirSync(outputDirectory, { recursive: true, mode: 0o700 });
const output = new URL('interactive.jsonl', outputDirectory);
fs.writeFileSync(output, '', { mode: 0o600 });
function record(kind, message) {
  const entry = JSON.stringify({ time: new Date().toISOString(), kind, message: redact(message, accounts) });
  fs.appendFileSync(output, `${entry}\n`);
  console.log(entry);
}
await page.context().route('**/*', route => {
  const url = new URL(route.request().url());
  return url.origin === origin.origin || ['data:', 'blob:'].includes(url.protocol) ? route.continue() : route.abort('blockedbyclient');
});
page.on('console', message => { if (message.type() === 'error') record('console-error', message.text()); });
page.on('pageerror', error => record('page-error', error.message));
page.on('requestfailed', request => record('request-failed', `${request.method()} ${request.url()} ${request.failure()?.errorText}`));
page.on('response', response => { if (response.status() >= 400) record('http-error', `${response.status()} ${response.url()}`); });
try {
  await page.goto(`${origin.origin}/login.html`);
  await page.waitForFunction(() => document.activeElement?.getAttribute('name') === 'username');
  await page.locator('#login-form input[name="username"]').fill(accounts[role].username);
  await page.locator('#login-form input[name="password"]').fill(accounts[role].password);
  await page.locator('#login-submit').click();
  await page.waitForURL(url => !url.pathname.includes('login.html'));
  await page.locator('#search-text').waitFor();
  console.log(`Logged in as synthetic ${role}. Diagnostics: .browser-results/interactive.jsonl`);
  if (!check) {
    console.log('Close this browser or press Ctrl+C when finished; the environment remains available.');
    await new Promise(resolve => {
      browser.on('disconnected', resolve);
      page.on('close', resolve);
      process.once('SIGINT', resolve);
      process.once('SIGTERM', resolve);
    });
  }
} finally { await browser.close(); }
