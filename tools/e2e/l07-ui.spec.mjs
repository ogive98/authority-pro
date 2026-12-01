import { test, expect } from '@playwright/test';
import { readFileSync } from 'node:fs';

const operatorLogin = process.env.L07_OPERATOR_LOGIN;
const secretFile = process.env.L07_SECRET_FILE;

test.beforeEach(async ({ page }, testInfo) => {
  testInfo.cspViolations = [];
  page.on('console', message => {
    if (/content security policy/i.test(message.text())) testInfo.cspViolations.push(message.text());
  });
});

test.afterEach(({}, testInfo) => {
  expect(testInfo.cspViolations, 'CSP violations observed in the document').toEqual([]);
});

test('anonymous access redirects to the login page', async ({ page }) => {
  const response = await page.goto('/app/overview');
  expect(response.headers()['content-security-policy']).toContain("script-src 'self'");
  expect(response.headers()['content-security-policy']).toContain("object-src 'none'");
  await expect(page).toHaveURL(/\/login/);
  await expect(page.locator('#login-title')).toBeVisible();
});

test('authenticated journey covers scope, navigation and four languages', async ({ page }) => {
  const password = readFileSync(secretFile, 'utf8');

  await page.goto('/login');
  await page.fill('#login', operatorLogin);
  await page.fill('#password', password);
  await page.locator('button[type="submit"]').click();
  await page.waitForURL('**/app/tenants');

  // Roles are seeded at company level; a tenant-only selection intentionally resolves no role.
  await page.locator('.tenant .choices button').nth(1).click();
  await page.waitForURL('**/app/overview');
  await expect(page.locator('#overview-title')).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'TENANT_OWNER' }).first()).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'platform.inventory.read' }).first()).toBeVisible();

  await page.locator('nav a[href="/app/inventory"]').click();
  await page.waitForURL('**/app/inventory');
  await expect(page.locator('#inventory-title')).toBeVisible();
  await expect(page.locator('.state.error')).toHaveCount(0);

  await page.locator('nav a[href="/app/audit"]').click();
  await page.waitForURL('**/app/audit');
  await expect(page.locator('#audit-title')).toBeVisible();
  await expect(page.locator('.state.error')).toHaveCount(0);

  await page.locator('nav a[href="/app/preferences"]').click();
  await page.waitForURL('**/app/preferences');
  await expect(page.locator('#preferences-title')).toBeVisible();

  for (const [code, direction] of [['fr', 'ltr'], ['en', 'ltr'], ['it', 'ltr'], ['ar', 'rtl']]) {
    await page.locator(`input[name="language"][value="${code}"]`).check();
    await expect(page.locator('html')).toHaveAttribute('lang', code);
    await expect(page.locator('html')).toHaveAttribute('dir', direction);
  }
  await page.reload();
  await expect(page.locator('html')).toHaveAttribute('lang', 'ar');
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  await page.locator('input[name="language"][value="fr"]').check();
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr');

  await page.locator('header .account button').click();
  await page.waitForURL('**/login');
});
