import {defineConfig} from '@playwright/test';
import path from 'node:path';
import {state} from './snapshot-browser/state.js';
export default defineConfig({
  testDir:'./snapshot-browser',workers:1,retries:0,timeout:60000,
  reporter:'./snapshot-browser/reporter.js',outputDir:path.join(state.directory,'results'),
  use:{baseURL:state.baseURL,browserName:'chromium',serviceWorkers:'block',trace:'off',screenshot:'off',video:'off'}
});
