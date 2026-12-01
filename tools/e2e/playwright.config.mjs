import { defineConfig, devices } from '@playwright/test';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';

const here = dirname(fileURLToPath(import.meta.url));

export default defineConfig({
  testDir: here,
  testMatch: 'l07-ui.spec.mjs',
  timeout: 60000,
  expect: { timeout: 10000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['json', { outputFile: process.env.L07_REPORT ?? resolve(here, '../../tmp/l07-ui/playwright.json') }]],
  use: {
    baseURL: process.env.L07_BASE_URL ?? 'http://127.0.0.1:4200',
    locale: 'fr-FR',
    trace: 'off',
    screenshot: 'off',
    video: 'off',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
