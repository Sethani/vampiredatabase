import { defineConfig } from '@playwright/test';
import fs from 'node:fs';

const state = JSON.parse(fs.readFileSync(new URL('./.browser-testing/state.json', import.meta.url), 'utf8'));
const url = new URL(state.baseURL);
if (url.protocol !== 'http:' || url.hostname !== '127.0.0.1') throw new Error('Only the generated loopback browser environment is supported');
export default defineConfig({
  testDir: './browser',
  workers: 1,
  retries: 0,
  timeout: 30000,
  reporter: './browser/reporter.js',
  outputDir: '.browser-results',
  use: { baseURL: state.baseURL, browserName: 'chromium', serviceWorkers: 'block', trace: 'off', screenshot: 'off', video: 'off' }
});
