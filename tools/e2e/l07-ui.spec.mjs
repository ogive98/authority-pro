import { test, expect, request as apiRequest } from '@playwright/test';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';

const baseURL = process.env.L07_BASE_URL ?? 'http://127.0.0.1:4200';
const operatorLogin = process.env.L07_OPERATOR_LOGIN;
const secretFile = process.env.L07_SECRET_FILE;
const companyA = process.env.L08_UI_COMPANY_A ?? 'UI company';
const companyB = process.env.L08_UI_COMPANY_B ?? 'UI company B';
const disabledLogin = process.env.L08_UI_DISABLED_LOGIN;
const noScopeLogin = process.env.L08_UI_NO_SCOPE_LOGIN;
const inactiveLogin = process.env.L08_UI_INACTIVE_LOGIN;

function password() {
  return readFileSync(secretFile, 'utf8');
}

async function login(page, account, secret = password()) {
  await page.goto('/login');
  await page.fill('#login', account);
  await page.fill('#password', secret);
  await page.locator('button[type="submit"]').click();
}

async function chooseCompany(page, name) {
  await page.getByRole('button', { name, exact: true }).click();
  await page.waitForURL('**/app/overview');
  await expect(page.locator('#overview-title')).toBeVisible();
}

async function annotateDom(page, testInfo) {
  const digest = createHash('sha256').update(await page.content()).digest('hex');
  testInfo.annotations.push({ type: 'dom-sha256', description: digest });
}

function xsrf(cookies) {
  const value = cookies.find(cookie => cookie.name === 'XSRF-TOKEN')?.value;
  expect(value, 'XSRF-TOKEN cookie must be issued').toBeTruthy();
  return decodeURIComponent(value);
}

async function apiSession(account, secret) {
  const context = await apiRequest.newContext({ baseURL });
  const bootstrap = await context.get('/api/v1/auth/csrf');
  expect(bootstrap.ok()).toBe(true);
  const loginResponse = await context.post('/api/v1/auth/login', {
    headers: { 'X-XSRF-TOKEN': xsrf(await context.cookies()) },
    data: { login: account, password: secret },
  });
  expect(loginResponse.status()).toBe(204);
  const refreshed = await context.get('/api/v1/auth/csrf');
  expect(refreshed.ok()).toBe(true);
  return { context, token: xsrf(await context.cookies()) };
}

test.beforeEach(async ({ page }, testInfo) => {
  testInfo.cspViolations = [];
  page.on('console', message => {
    if (/content security policy/i.test(message.text())) testInfo.cspViolations.push(message.text());
  });
});

test.afterEach(({}, testInfo) => {
  expect(testInfo.cspViolations, 'CSP violations observed in the document').toEqual([]);
});

test('anonymous access redirects to the login page', async ({ page }, testInfo) => {
  const response = await page.goto('/app/overview');
  expect(response.headers()['content-security-policy']).toContain("script-src 'self'");
  expect(response.headers()['content-security-policy']).toContain("object-src 'none'");
  await expect(page).toHaveURL(/\/login/);
  await expect(page.locator('#login-title')).toBeVisible();
  await annotateDom(page, testInfo);
});

test('authenticated journey covers scope, navigation and four languages', async ({ page }, testInfo) => {
  await login(page, operatorLogin);
  await page.waitForURL('**/app/tenants');

  // Roles are seeded at company level; a tenant-only selection intentionally resolves no role.
  await chooseCompany(page, companyA);
  await expect(page.locator('.chip', { hasText: 'TENANT_OWNER' }).first()).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'platform.inventory.read' }).first()).toBeVisible();
  await annotateDom(page, testInfo);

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
  await annotateDom(page, testInfo);
  await page.reload();
  await expect(page.locator('html')).toHaveAttribute('lang', 'ar');
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  await page.locator('input[name="language"][value="fr"]').check();
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr');

  await page.locator('header .account button').click();
  await page.waitForURL('**/login');
});

test('disabled account login is refused generically', async ({ page }, testInfo) => {
  expect(disabledLogin, 'L08_UI_DISABLED_LOGIN must be provided').toBeTruthy();
  await login(page, disabledLogin);
  await expect(page.locator('.alert')).toBeVisible();
  await expect(page).toHaveURL(/\/login/);
  await expect(page.locator('#login-title')).toBeVisible();
  await annotateDom(page, testInfo);
});

test('account without membership sees no authorized scope', async ({ page }, testInfo) => {
  expect(noScopeLogin, 'L08_UI_NO_SCOPE_LOGIN must be provided').toBeTruthy();
  await login(page, noScopeLogin);
  await page.waitForURL('**/app/tenants');
  await expect(page.locator('.empty')).toBeVisible();
  await expect(page.locator('ul.tenants li.tenant')).toHaveCount(0);
  await annotateDom(page, testInfo);
});

test('inactive membership is invisible to the scope surface', async ({ page }, testInfo) => {
  expect(inactiveLogin, 'L08_UI_INACTIVE_LOGIN must be provided').toBeTruthy();
  await login(page, inactiveLogin);
  await page.waitForURL('**/app/tenants');
  await expect(page.locator('.empty')).toBeVisible();
  await expect(page.locator('ul.tenants li.tenant')).toHaveCount(0);
  await annotateDom(page, testInfo);
});

test('revoked session is refused on reload and loses the scope surface', async ({ page }, testInfo) => {
  await login(page, operatorLogin);
  await chooseCompany(page, companyA);

  const api = await apiSession(operatorLogin, password());
  const revoked = await api.context.post('/api/v1/auth/sessions/revoke-others', {
    headers: { 'X-XSRF-TOKEN': api.token },
  });
  expect(revoked.status()).toBe(200);
  expect((await revoked.json()).revoked).toBeGreaterThanOrEqual(1);
  await api.context.dispose();

  await page.reload();
  await page.waitForURL(/\/login(\?|$)/);
  await expect(page.locator('#login-title')).toBeVisible();
  await expect(page.locator('#overview-title')).toHaveCount(0);
  await annotateDom(page, testInfo);
});

test('revoke without CSRF header is rejected and the browser session survives', async ({ page }, testInfo) => {
  await login(page, operatorLogin);
  await chooseCompany(page, companyA);
  await expect(page.locator('.chip', { hasText: 'TENANT_OWNER' }).first()).toBeVisible();

  const api = await apiSession(operatorLogin, password());
  const refused = await api.context.post('/api/v1/auth/sessions/revoke-others');
  expect(refused.status()).toBe(403);
  expect((await refused.json()).code).toBe('CSRF_REJECTED');
  await api.context.dispose();

  await expect(page.locator('#overview-title')).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'TENANT_OWNER' }).first()).toBeVisible();
  await annotateDom(page, testInfo);
});

test('inventory outage is surfaced with a retry that recovers', async ({ page }, testInfo) => {
  await login(page, operatorLogin);
  await chooseCompany(page, companyA);

  await page.route('**/api/v1/platform/inventory', route => route.abort());
  await page.locator('nav a[href="/app/inventory"]').click();
  await page.waitForURL('**/app/inventory');
  await expect(page.locator('#inventory-title')).toBeVisible();
  await expect(page.locator('#main p.state')).toBeVisible();
  await expect(page.locator('#inventory-filter')).toHaveCount(0);
  await annotateDom(page, testInfo);

  await page.unroute('**/api/v1/platform/inventory');
  await page.locator('#main button.ghost').last().click();
  await expect(page.locator('#inventory-filter')).toBeVisible();
  await expect(page.locator('#main .state.error')).toHaveCount(0);
});

test('empty audit page renders the empty state without a table', async ({ page }, testInfo) => {
  await login(page, operatorLogin);
  await chooseCompany(page, companyA);

  await page.route('**/api/v1/audit/tenant-records*', route => route.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ items: [] }),
  }));
  await page.locator('nav a[href="/app/audit"]').click();
  await page.waitForURL('**/app/audit');
  await expect(page.locator('#audit-title')).toBeVisible();
  await expect(page.locator('#main table')).toHaveCount(0);
  await expect(page.locator('#main p.state')).toBeVisible();
  await expect(page.locator('#main .state.error')).toHaveCount(0);
  await annotateDom(page, testInfo);
});

test('role without the inventory permission is denied without any API request', async ({ page }, testInfo) => {
  const inventoryRequests = [];
  page.on('request', request => {
    if (request.url().includes('/api/v1/platform/inventory')) inventoryRequests.push(request.url());
  });

  await login(page, operatorLogin);
  await page.waitForURL('**/app/tenants');
  await page.getByRole('button', { name: companyB, exact: true }).click();
  await page.waitForURL('**/app/overview');
  await expect(page.locator('#overview-title')).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'TENANT_ADMIN' }).first()).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'platform.inventory.read' })).toHaveCount(0);
  await expect(page.locator('section.inventory p.state')).toBeVisible();

  await page.locator('nav a[href="/app/inventory"]').click();
  await page.waitForURL('**/app/inventory');
  await expect(page.locator('#inventory-title')).toBeVisible();
  await expect(page.locator('#main p.state')).toBeVisible();
  await expect(page.locator('#inventory-filter')).toHaveCount(0);
  expect(inventoryRequests, 'denied scope must not reach the inventory API').toEqual([]);
  await annotateDom(page, testInfo);
});

test('delayed bootstrap keeps every choice disabled until the first selection applies', async ({ page }, testInfo) => {
  let delayed = false;
  await page.route('**/api/v1/access/bootstrap', async route => {
    if (!delayed) {
      delayed = true;
      await new Promise(resolve => setTimeout(resolve, 2500));
    }
    await route.continue();
  });

  await login(page, operatorLogin);
  await page.waitForURL('**/app/tenants');
  await page.getByRole('button', { name: companyA, exact: true }).click();
  await expect(page.locator('p.status')).toBeVisible();
  await expect(page.getByRole('button', { name: companyB, exact: true })).toBeDisabled();
  await page.waitForURL('**/app/overview', { timeout: 15000 });
  await expect(page.locator('#overview-title')).toBeVisible();
  await expect(page.locator('.chip', { hasText: 'TENANT_OWNER' }).first()).toBeVisible();
  expect(delayed).toBe(true);
  await annotateDom(page, testInfo);
});
