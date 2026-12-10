import { expect, type Page } from '@playwright/test';

export const DEMO_TENANT = 'demo_footwear';
export const DEMO_USER = 'demo_owner';
export const DEMO_PASS = 'Demo@1234';

export interface RuntimeErrorTracker {
  pageErrors: string[];
  consoleErrors: string[];
}

export function attachErrorTrackers(page: Page): RuntimeErrorTracker {
  const tracker: RuntimeErrorTracker = {
    pageErrors: [],
    consoleErrors: [],
  };

  page.on('pageerror', (err) => {
    tracker.pageErrors.push(err.message);
  });

  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      tracker.consoleErrors.push(msg.text());
    }
  });

  return tracker;
}

export async function switchTenantAndLogin(
  page: Page,
  tenantId: string = DEMO_TENANT,
  username: string = DEMO_USER,
  password: string = DEMO_PASS
) {
  await page.goto('/');

  // Ensure active tenant is set to target tenant
  const tenantInput = page.locator('input[placeholder*="tenant"]').first();
  if (await tenantInput.isVisible().catch(() => false)) {
    await tenantInput.fill(tenantId);
    const applyBtn = page.getByRole('button', { name: /Switch Tenant|Apply|Connect/i }).first();
    if (await applyBtn.isVisible().catch(() => false)) {
      await applyBtn.click();
    }
  } else {
    await page.evaluate((t) => localStorage.setItem('tenant_id', t), tenantId);
    await page.reload();
  }

  // Fill login form
  const userInput = page.locator('input[placeholder*="alpha_owner"], input[placeholder*="john_shop"]').first();
  await expect(userInput).toBeVisible();
  await userInput.fill(username);

  const passInput = page.locator('input[type="password"], input[placeholder*="••"]').first();
  await passInput.fill(password);

  await page.getByRole('button', { name: /^Sign In$/i }).click();
}

let cachedAuthToken: string | null = null;
let cachedRefreshToken: string | null = null;

export async function loginAsDemoOwner(page: Page) {
  await page.addInitScript(
    ({ tenant, token, refresh }) => {
      localStorage.setItem('tenant_id', tenant);
      if (token) localStorage.setItem('auth_token', token);
      if (refresh) localStorage.setItem('refresh_token', refresh);
    },
    { tenant: DEMO_TENANT, token: cachedAuthToken, refresh: cachedRefreshToken }
  );
  await page.goto('/');

  // If already logged in, skip login form
  const hasToken = await page.evaluate(() => Boolean(localStorage.getItem('auth_token')));
  if (hasToken) {
    await expect(page.getByText(/Footwear Store Profile|Point of Sale|Overview & Auth/i).first()).toBeVisible({
      timeout: 15_000,
    });
    return;
  }

  const userInput = page.locator('input[placeholder*="alpha_owner"]').first();
  await expect(userInput).toBeVisible();
  await userInput.fill(DEMO_USER);

  const passInput = page.locator('input[type="password"]').first();
  await passInput.fill(DEMO_PASS);

  await Promise.all([
    page.waitForResponse((res) => res.url().includes('/auth/login') && res.status() === 200, { timeout: 15_000 }),
    page.getByRole('button', { name: /^Sign In$/i }).click(),
  ]);
  await page.waitForFunction(() => Boolean(localStorage.getItem('auth_token')), { timeout: 10_000 });
  const tokens = await page.evaluate(() => ({
    token: localStorage.getItem('auth_token'),
    refresh: localStorage.getItem('refresh_token'),
  }));
  cachedAuthToken = tokens.token;
  cachedRefreshToken = tokens.refresh;
  await expect(page.getByText(/Footwear Store Profile|Point of Sale|Overview & Auth/i).first()).toBeVisible({
    timeout: 15_000,
  });
}
