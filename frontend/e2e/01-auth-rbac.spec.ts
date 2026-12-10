import { test, expect } from '@playwright/test';
import {
  attachErrorTrackers,
  DEMO_TENANT,
  DEMO_USER,
  loginAsDemoOwner,
} from './helpers';

test.describe('1. Auth, Tenant & RBAC (Positive & Negative)', () => {
  test('Negative: Empty login form submission is blocked by validation', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await page.goto('/');

    const signInBtn = page.getByRole('button', { name: /^Sign In$/i });
    await expect(signInBtn).toBeVisible();
    await signInBtn.click();

    // User remains on login screen and Sign Out is not visible
    await expect(page.getByRole('button', { name: /Sign Out/i })).not.toBeVisible();
    expect(errors.pageErrors).toEqual([]);
  });

  test('Negative: Invalid credentials show clear error banner without crashing', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await page.addInitScript((t) => localStorage.setItem('tenant_id', t), DEMO_TENANT);
    await page.goto('/');

    await expect(page.getByText(/Tenant Context Controller/i)).not.toBeVisible();
    await page.locator('input[placeholder*="Enter username or email"]').first().fill(DEMO_USER);
    await page.locator('input[type="password"]').first().fill('WrongPassword!999');
    await page.getByRole('button', { name: /^Sign In$/i }).click();

    // Expect visible auth error message
    await expect(page.locator('text=/Invalid|Bad credentials|Unauthorized|failed/i').first()).toBeVisible({
      timeout: 10_000,
    });
    await expect(page.getByRole('button', { name: /Sign Out/i })).not.toBeVisible();
    expect(errors.pageErrors).toEqual([]);
  });

  test('Positive: Valid demo_owner login succeeds and navigates core tabs', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await expect(page.getByText(DEMO_TENANT).first()).toBeVisible();
    await expect(page.getByRole('button', { name: /Sign Out/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /POS Billing/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /Footwear Catalog/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /Inventory & Stock/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /Purchases & GRN/i })).toBeVisible();

    expect(errors.pageErrors).toEqual([]);
  });

  test('Negative: Shop Owner cannot access Super Admin Dashboard (RBAC enforced)', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    // Super Admin Dashboard tab should be hidden for ROLE_SHOP_OWNER
    await expect(page.getByRole('button', { name: /Super Admin Dashboard/i })).not.toBeVisible();
    expect(errors.pageErrors).toEqual([]);
  });
});
